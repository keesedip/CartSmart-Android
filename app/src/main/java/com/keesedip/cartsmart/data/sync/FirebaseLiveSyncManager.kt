package com.keesedip.cartsmart.data.sync

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.keesedip.cartsmart.data.local.CartSmartDao
import com.keesedip.cartsmart.data.local.CategoryEditEntity
import com.keesedip.cartsmart.data.local.CategoryOrderEntity
import com.keesedip.cartsmart.data.local.CustomCategoryEntity
import com.keesedip.cartsmart.data.local.LearnedCategoryEntity
import com.keesedip.cartsmart.data.local.ShoppingItemEntity
import com.keesedip.cartsmart.data.local.ShoppingListEntity
import com.keesedip.cartsmart.data.notifications.SharedListNotificationHelper
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList
import com.keesedip.cartsmart.domain.sync.LiveSyncCategoryCodec
import com.keesedip.cartsmart.domain.sync.LiveSyncInvite
import com.keesedip.cartsmart.domain.sync.LiveSyncInviteCodec
import com.keesedip.cartsmart.domain.sync.SharedListChangeDetector
import com.keesedip.cartsmart.domain.sync.SharedListChangeEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class RoomSyncStatus(
    val roomId: String,
    val memberCount: Int = 1,
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val errorMessage: String? = null,
)

data class ShareRoomResult(
    val invite: LiveSyncInvite,
    val shareMessage: String,
    val newlyCreated: Boolean,
)

data class JoinRoomResult(
    val listId: String,
    val listName: String,
    val alreadyJoined: Boolean,
)

/**
 * Offline-first real-time live sync engine backed by Firebase Auth (Anonymous) and
 * Cloud Firestore Enterprise (`cartsmart-db`) with persistent local disk cache.
 *
 * Lists remain 100% local by default; only lists explicitly shared or joined touch Firestore.
 * Syncs list metadata, items (including checked/completed status, per-item category, and product order),
 * and per-list category configuration (categorization mode, custom categories, edits, store-route order,
 * and learned mappings).
 */
class FirebaseLiveSyncManager(
    context: Context,
    private val dao: CartSmartDao,
    private val notificationHelper: SharedListNotificationHelper? = null,
    private val notificationsEnabledProvider: suspend () -> Boolean = { true },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val authMutex = Mutex()
    private val roomApplyMutex = Mutex()
    private val listenerLock = Any()

    // Strict FIFO write submission queue: preserves exact operation order (e.g. toggleCart -> checkoutInCart)
    // without blocking on network round-trips so offline writes enter Firestore's persistent queue immediately.
    private val writeQueue = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private val activeListeners = mutableMapOf<String, Pair<ListenerRegistration, ListenerRegistration>>()
    private val hydratedRoomListeners = mutableSetOf<String>()
    private val hydratedItemListeners = mutableSetOf<String>()
    private val _roomStatuses = MutableStateFlow<Map<String, RoomSyncStatus>>(emptyMap())
    val roomStatuses: StateFlow<Map<String, RoomSyncStatus>> = _roomStatuses.asStateFlow()

    @Volatile
    private var cachedUid: String? = null

    init {
        scope.launch {
            for (task in writeQueue) {
                runCatching { task() }.onFailure { err ->
                    Log.w(TAG, "Serialized sync write failed", err)
                }
            }
        }
    }

    private suspend fun dispatchNotifications(
        listId: String,
        listName: String,
        listIcon: String,
        events: List<SharedListChangeEvent>,
    ) {
        val helper = notificationHelper ?: return
        if (events.isEmpty()) return
        val enabled = runCatching { notificationsEnabledProvider() }.getOrDefault(true)
        if (!enabled) return
        events.forEach { event ->
            helper.notifyChange(
                listId = listId,
                listName = listName,
                listIcon = listIcon,
                event = event,
            )
        }
    }

    private fun recordRoomWriteError(roomId: String, contextLabel: String, err: Throwable) {
        Log.w(TAG, "$contextLabel failed for $roomId", err)
        _roomStatuses.update { statuses ->
            statuses.mapValues { (_, status) ->
                if (status.roomId == roomId) status.copy(errorMessage = err.message) else status
            }
        }
    }

    private fun documentToItemEntity(
        doc: DocumentSnapshot,
        listId: String,
        fallbackUpdatedAt: Long = 1L,
    ): ShoppingItemEntity? {
        val summary = doc.getString("summary")?.trim().orEmpty()
        if (summary.isEmpty()) return null
        val remoteId = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val status = doc.getString("status")
            ?.takeIf { it == ItemStatus.NEEDS_ACTION.name || it == ItemStatus.COMPLETED.name }
            ?: ItemStatus.NEEDS_ACTION.name
        val categoryId = doc.getString("categoryId")?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        return ShoppingItemEntity(
            id = remoteId,
            listId = listId,
            summary = summary,
            note = doc.getString("note").orEmpty(),
            status = status,
            inCart = doc.getBoolean("inCart") ?: false,
            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
            updatedAt = doc.getLong("updatedAt") ?: fallbackUpdatedAt,
            categoryId = categoryId,
        )
    }

    private val firebaseApp: FirebaseApp by lazy {
        FirebaseApp.getApps(appContext).firstOrNull { it.name == FIREBASE_APP_NAME }
            ?: FirebaseApp.initializeApp(
                appContext,
                FirebaseOptions.Builder()
                    .setProjectId(PROJECT_ID)
                    .setApplicationId(ANDROID_APP_ID)
                    .setApiKey(ANDROID_API_KEY)
                    .build(),
                FIREBASE_APP_NAME,
            )
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance(firebaseApp) }

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(firebaseApp, FIRESTORE_DATABASE_ID).apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
        }
    }

    fun startObservingSharedLists() {
        scope.launch {
            dao.observeLists().collect { listEntities ->
                val sharedLists = listEntities.map { it.toDomain() }.filter { it.isShared }
                reconcileListeners(sharedLists)
            }
        }
    }

    private suspend fun ensureSignedInUid(): String {
        cachedUid?.let { return it }
        return authMutex.withLock {
            cachedUid?.let { return@withLock it }
            val existing = auth.currentUser?.uid
            if (!existing.isNullOrBlank()) {
                cachedUid = existing
                return@withLock existing
            }
            val result = auth.signInAnonymously().await()
            val uid = result.user?.uid
                ?: throw IllegalStateException("Anonyme Anmeldung fehlgeschlagen")
            cachedUid = uid
            uid
        }
    }

    fun currentUidOrNull(): String? = cachedUid ?: auth.currentUser?.uid

    private suspend fun loadLocalCategoryConfig(listId: String): ListCategoryConfig =
        LiveSyncCategoryCodec.sanitize(
            ListCategoryConfig(
                customCategories = dao.getCustomCategoriesForList(listId).map { it.toDomain() },
                categoryEdits = dao.getCategoryEditsForList(listId).map { it.toDomain() },
                learned = dao.getLearnedCategoriesForList(listId).associate { it.itemKey to it.categoryId },
                order = dao.getCategoryOrderForList(listId).sortedBy { it.position }.map { it.categoryId },
            )
        )

    private suspend fun applyRemoteCategoryConfig(listId: String, config: ListCategoryConfig) {
        val clean = LiveSyncCategoryCodec.sanitize(config)
        val local = loadLocalCategoryConfig(listId)
        if (clean == local) return

        dao.replaceListCategories(
            listId = listId,
            customCategories = clean.customCategories.map { CustomCategoryEntity.fromDomain(listId, it) },
            categoryEdits = clean.categoryEdits.map { CategoryEditEntity.fromDomain(listId, it) },
            learned = clean.learned.entries.map { LearnedCategoryEntity(listId, it.key, it.value) },
            order = clean.order.mapIndexed { idx, catId ->
                CategoryOrderEntity(listId = listId, categoryId = catId, position = idx)
            },
        )
    }

    private fun reconcileListeners(sharedLists: List<ShoppingList>) {
        val desiredByListId = sharedLists.associateBy { it.id }

        val toRemove = synchronized(listenerLock) {
            val staleKeys = activeListeners.keys.filter { it !in desiredByListId }
            staleKeys.forEach { key ->
                hydratedRoomListeners.remove(key)
                hydratedItemListeners.remove(key)
            }
            staleKeys.mapNotNull { key -> activeListeners.remove(key) }
        }
        toRemove.forEach { (roomReg, itemsReg) ->
            roomReg.remove()
            itemsReg.remove()
        }
        if (toRemove.isNotEmpty()) {
            _roomStatuses.update { map -> map.filterKeys { it in desiredByListId } }
        }

        SharedListSyncWorker.scheduleOrCancel(appContext, sharedLists.isNotEmpty())

        sharedLists.forEach { list ->
            val roomId = list.syncRoomId ?: return@forEach
            val alreadyAttached = synchronized(listenerLock) { activeListeners.containsKey(list.id) }
            if (!alreadyAttached) {
                scope.launch {
                    attachListenersForList(list.id, roomId)
                }
            }
        }
    }

    /**
     * One-shot background sync invoked by [SharedListSyncWorker] to fetch remote updates from
     * Firestore while the app is closed, persist them locally, and notify about external changes.
     */
    suspend fun syncSharedListsInBackground() {
        val sharedLists = dao.getAllLists().map { it.toDomain() }.filter { it.isShared }
        if (sharedLists.isEmpty()) return

        val uid = runCatching { ensureSignedInUid() }.getOrNull() ?: return

        for (list in sharedLists) {
            val roomId = list.syncRoomId ?: continue
            val roomRef = firestore.collection(COLLECTION_ROOMS).document(roomId)

            val roomSnap = runCatching { roomRef.get(Source.SERVER).await() }.getOrNull()
            val itemsSnap = runCatching { roomRef.collection(SUBCOLLECTION_ITEMS).get(Source.SERVER).await() }.getOrNull()

            roomApplyMutex.withLock {
                var effectiveName = list.name
                var effectiveIcon = list.icon
                val pendingEvents = mutableListOf<SharedListChangeEvent>()

                if (roomSnap != null && roomSnap.exists()) {
                    val local = dao.getAllLists().firstOrNull { it.id == list.id }
                    if (local != null) {
                        val remoteName = roomSnap.getString("listName")?.trim().orEmpty()
                        val remoteIcon = roomSnap.getString("listIcon")?.trim().orEmpty()
                        val remoteCatEnabled = roomSnap.getBoolean("categorizationEnabled")
                        val remoteUseDefaults = roomSnap.getBoolean("useDefaultCategories")
                        val remoteCatJson = roomSnap.getString("categoryConfigJson")
                        val remoteCatUpdatedBy = roomSnap.getString("categoryUpdatedBy").orEmpty()

                        val isExternalCategoryUpdate = remoteCatUpdatedBy.isEmpty() || remoteCatUpdatedBy != uid
                        val nextName = remoteName.ifEmpty { local.name }.take(40)
                        val nextIcon = remoteIcon.ifEmpty { local.icon }.take(8)
                        val nextCatEnabled = if (isExternalCategoryUpdate && remoteCatEnabled != null) {
                            remoteCatEnabled
                        } else {
                            local.categorizationEnabled
                        }
                        val nextUseDefaults = if (isExternalCategoryUpdate && remoteUseDefaults != null) {
                            remoteUseDefaults
                        } else {
                            local.useDefaultCategories
                        }
                        effectiveName = nextName
                        effectiveIcon = nextIcon

                        val decodedCatConfig = if (isExternalCategoryUpdate && remoteCatJson != null) {
                            LiveSyncCategoryCodec.decode(remoteCatJson)
                        } else {
                            null
                        }
                        val localCatConfig = loadLocalCategoryConfig(list.id)
                        val catEvent = if (isExternalCategoryUpdate && remoteCatUpdatedBy.isNotBlank() && remoteCatUpdatedBy != uid) {
                            SharedListChangeDetector.detectCategoryChange(
                                localCategorizationEnabled = local.categorizationEnabled,
                                localUseDefaultCategories = local.useDefaultCategories,
                                localConfig = localCatConfig,
                                remoteCategorizationEnabled = nextCatEnabled,
                                remoteUseDefaultCategories = nextUseDefaults,
                                remoteConfig = decodedCatConfig ?: localCatConfig,
                            )
                        } else {
                            null
                        }

                        if (
                            local.name != nextName ||
                            local.icon != nextIcon ||
                            local.categorizationEnabled != nextCatEnabled ||
                            local.useDefaultCategories != nextUseDefaults
                        ) {
                            dao.upsertList(
                                local.copy(
                                    name = nextName,
                                    icon = nextIcon,
                                    categorizationEnabled = nextCatEnabled,
                                    useDefaultCategories = nextUseDefaults,
                                )
                            )
                        }
                        if (decodedCatConfig != null) {
                            applyRemoteCategoryConfig(list.id, decodedCatConfig)
                        }
                        if (catEvent != null) {
                            pendingEvents += catEvent
                        }
                    }
                }

                if (itemsSnap != null) {
                    val localById = dao.getItemsForList(list.id).associateBy { it.id }
                    val toUpsert = mutableListOf<ShoppingItemEntity>()
                    val appliedRemote = mutableListOf<Pair<ShoppingItem, String>>()

                    for (doc in itemsSnap.documents) {
                        val remoteEntity = documentToItemEntity(doc, list.id) ?: continue
                        val remoteUpdatedBy = doc.getString("updatedBy").orEmpty()
                        val local = localById[remoteEntity.id]
                        val shouldApply = LiveSyncCategoryCodec.shouldApplyRemoteItem(
                            local = local?.toDomain(),
                            remote = remoteEntity.toDomain(),
                            remoteUpdatedBy = remoteUpdatedBy,
                            localUid = uid,
                            snapshotFromServer = true,
                            docHasPendingWrites = false,
                        )
                        if (shouldApply) {
                            toUpsert += remoteEntity
                            appliedRemote += remoteEntity.toDomain() to remoteUpdatedBy
                        }
                    }

                    if (toUpsert.isNotEmpty()) {
                        dao.upsertItems(toUpsert)
                    }
                    if (appliedRemote.isNotEmpty()) {
                        pendingEvents += SharedListChangeDetector.detectItemChanges(
                            localById = localById.mapValues { it.value.toDomain() },
                            remoteApplied = appliedRemote,
                            localUid = uid,
                        )
                    }
                }

                if (pendingEvents.isNotEmpty()) {
                    dispatchNotifications(list.id, effectiveName, effectiveIcon, pendingEvents)
                }
            }
        }
    }

    private suspend fun attachListenersForList(listId: String, roomId: String) {
        val uid = runCatching { ensureSignedInUid() }.getOrElse { err ->
            Log.w(TAG, "Auth failed while attaching listener for $roomId", err)
            _roomStatuses.update {
                it + (listId to RoomSyncStatus(roomId = roomId, errorMessage = err.message))
            }
            return
        }

        synchronized(listenerLock) {
            if (activeListeners.containsKey(listId)) return
        }

        val roomRef = firestore.collection(COLLECTION_ROOMS).document(roomId)

        val roomReg = roomRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Room listener error for $roomId: ${error.code}", error)
                _roomStatuses.update {
                    it + (listId to RoomSyncStatus(roomId = roomId, errorMessage = error.message))
                }
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) return@addSnapshotListener

            val fromServer = !snapshot.metadata.hasPendingWrites()
            val members = (snapshot.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val remoteOwnerId = snapshot.getString("ownerId").orEmpty()
            val remoteName = snapshot.getString("listName")?.trim().orEmpty()
            val remoteIcon = snapshot.getString("listIcon")?.trim().orEmpty()
            val remoteCatEnabled = snapshot.getBoolean("categorizationEnabled")
            val remoteUseDefaults = snapshot.getBoolean("useDefaultCategories")
            val remoteCatJson = snapshot.getString("categoryConfigJson")
            val remoteCatUpdatedBy = snapshot.getString("categoryUpdatedBy").orEmpty()

            _roomStatuses.update {
                it + (
                    listId to RoomSyncStatus(
                        roomId = roomId,
                        memberCount = members.size.coerceAtLeast(1),
                        isFromCache = snapshot.metadata.isFromCache,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        errorMessage = null,
                    )
                    )
            }

            scope.launch {
                roomApplyMutex.withLock {
                    val local = dao.getAllLists().firstOrNull { it.id == listId } ?: return@withLock

                    val wasHydrated = synchronized(listenerLock) {
                        val prev = listId in hydratedRoomListeners
                        if (fromServer && !snapshot.metadata.isFromCache) {
                            hydratedRoomListeners.add(listId)
                        }
                        prev
                    }

                    // Auto-upgrade legacy rooms created before v1.6.0 once when owner opens them
                    if (fromServer && remoteCatJson == null && remoteOwnerId == uid) {
                        pushListCategoriesAsync(local.toDomain(), loadLocalCategoryConfig(listId))
                        return@withLock
                    }

                    val isExternalCategoryUpdate = fromServer && (remoteCatUpdatedBy.isEmpty() || remoteCatUpdatedBy != uid)
                    val nextName = remoteName.ifEmpty { local.name }.take(40)
                    val nextIcon = remoteIcon.ifEmpty { local.icon }.take(8)
                    val nextCatEnabled = if (isExternalCategoryUpdate && remoteCatEnabled != null) {
                        remoteCatEnabled
                    } else {
                        local.categorizationEnabled
                    }
                    val nextUseDefaults = if (isExternalCategoryUpdate && remoteUseDefaults != null) {
                        remoteUseDefaults
                    } else {
                        local.useDefaultCategories
                    }

                    val decodedCatConfig = if (isExternalCategoryUpdate && remoteCatJson != null) {
                        LiveSyncCategoryCodec.decode(remoteCatJson)
                    } else {
                        null
                    }
                    val localCatConfig = loadLocalCategoryConfig(listId)
                    val catEvent = if (
                        wasHydrated &&
                        !snapshot.metadata.isFromCache &&
                        isExternalCategoryUpdate &&
                        remoteCatUpdatedBy.isNotBlank() &&
                        remoteCatUpdatedBy != uid
                    ) {
                        SharedListChangeDetector.detectCategoryChange(
                            localCategorizationEnabled = local.categorizationEnabled,
                            localUseDefaultCategories = local.useDefaultCategories,
                            localConfig = localCatConfig,
                            remoteCategorizationEnabled = nextCatEnabled,
                            remoteUseDefaultCategories = nextUseDefaults,
                            remoteConfig = decodedCatConfig ?: localCatConfig,
                        )
                    } else {
                        null
                    }

                    if (
                        local.name != nextName ||
                        local.icon != nextIcon ||
                        local.categorizationEnabled != nextCatEnabled ||
                        local.useDefaultCategories != nextUseDefaults
                    ) {
                        dao.upsertList(
                            local.copy(
                                name = nextName,
                                icon = nextIcon,
                                categorizationEnabled = nextCatEnabled,
                                useDefaultCategories = nextUseDefaults,
                            )
                        )
                    }

                    if (decodedCatConfig != null) {
                        applyRemoteCategoryConfig(listId, decodedCatConfig)
                    }

                    if (catEvent != null) {
                        dispatchNotifications(listId, nextName, nextIcon, listOf(catEvent))
                    }
                }
            }
        }

        val itemsReg = roomRef.collection(SUBCOLLECTION_ITEMS)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    recordRoomWriteError(roomId, "Items listener", error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val snapshotFromServer = !snapshot.metadata.isFromCache
                _roomStatuses.update { map ->
                    val prev = map[listId] ?: RoomSyncStatus(roomId = roomId)
                    map + (
                        listId to prev.copy(
                            isFromCache = snapshot.metadata.isFromCache,
                            hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                            errorMessage = null,
                        )
                    )
                }

                val changes = snapshot.documentChanges
                if (!snapshotFromServer && changes.isEmpty()) return@addSnapshotListener

                scope.launch {
                    roomApplyMutex.withLock {
                        val wasHydrated = synchronized(listenerLock) {
                            val prev = listId in hydratedItemListeners
                            if (snapshotFromServer) {
                                hydratedItemListeners.add(listId)
                            }
                            prev
                        }

                        val localById = dao.getItemsForList(listId).associateBy { it.id }
                        val toUpsert = mutableListOf<ShoppingItemEntity>()
                        val appliedRemote = mutableListOf<Pair<ShoppingItem, String>>()
                        val toDelete = mutableListOf<String>()

                        val docsToInspect = if (snapshotFromServer) {
                            // Full server snapshot reconciliation guarantees checked/completed states,
                            // categories, and item order always converge even after offline/clock-skew/pending-write races.
                            snapshot.documents
                        } else {
                            changes
                                .filter { it.type == DocumentChange.Type.ADDED || it.type == DocumentChange.Type.MODIFIED }
                                .map { it.document }
                        }

                        for (doc in docsToInspect) {
                            val remoteEntity = documentToItemEntity(doc, listId) ?: continue
                            val remoteUpdatedBy = doc.getString("updatedBy").orEmpty()
                            val local = localById[remoteEntity.id]
                            val shouldApply = LiveSyncCategoryCodec.shouldApplyRemoteItem(
                                local = local?.toDomain(),
                                remote = remoteEntity.toDomain(),
                                remoteUpdatedBy = remoteUpdatedBy,
                                localUid = uid,
                                snapshotFromServer = snapshotFromServer,
                                docHasPendingWrites = doc.metadata.hasPendingWrites(),
                            )
                            if (shouldApply) {
                                toUpsert += remoteEntity
                                appliedRemote += remoteEntity.toDomain() to remoteUpdatedBy
                            }
                        }

                        if (snapshotFromServer) {
                            for (change in changes) {
                                if (
                                    change.type == DocumentChange.Type.REMOVED &&
                                    !change.document.metadata.hasPendingWrites() &&
                                    localById.containsKey(change.document.id)
                                ) {
                                    toDelete += change.document.id
                                }
                            }
                        }

                        if (toUpsert.isNotEmpty()) {
                            dao.upsertItems(toUpsert)
                        }
                        toDelete.forEach { dao.deleteItem(it) }

                        if (wasHydrated && snapshotFromServer && appliedRemote.isNotEmpty()) {
                            val events = SharedListChangeDetector.detectItemChanges(
                                localById = localById.mapValues { it.value.toDomain() },
                                remoteApplied = appliedRemote,
                                localUid = uid,
                            )
                            if (events.isNotEmpty()) {
                                val listMeta = dao.getAllLists().firstOrNull { it.id == listId }
                                if (listMeta != null) {
                                    dispatchNotifications(listId, listMeta.name, listMeta.icon, events)
                                }
                            }
                        }
                    }
                }
            }

        synchronized(listenerLock) {
            if (activeListeners.containsKey(listId)) {
                roomReg.remove()
                itemsReg.remove()
            } else {
                activeListeners[listId] = roomReg to itemsReg
            }
        }
    }

    suspend fun shareList(list: ShoppingList): ShareRoomResult {
        val uid = ensureSignedInUid()
        if (list.isShared) {
            val existingInvite = LiveSyncInvite(list.syncRoomId!!, list.syncSecret!!)
            return ShareRoomResult(
                invite = existingInvite,
                shareMessage = LiveSyncInviteCodec.buildMessengerShareText(list.name, list.icon, existingInvite),
                newlyCreated = false,
            )
        }

        val invite = LiveSyncInviteCodec.generate()
        val now = System.currentTimeMillis().coerceAtLeast(1L)
        val cleanName = list.name.trim().take(40).ifEmpty { "Einkaufsliste" }
        val cleanIcon = list.icon.trim().take(16).ifEmpty { DEFAULT_LIST_ICON }
        val categoryConfigJson = LiveSyncCategoryCodec.encode(loadLocalCategoryConfig(list.id))

        val roomRef = firestore.collection(COLLECTION_ROOMS).document(invite.roomId)
        val roomPayload = mapOf(
            "ownerId" to uid,
            "inviteSecret" to invite.inviteSecret,
            "joinProof" to "",
            "memberIds" to listOf(uid),
            "listName" to cleanName,
            "listIcon" to cleanIcon,
            "categorizationEnabled" to list.categorizationEnabled,
            "useDefaultCategories" to list.useDefaultCategories,
            "categoryConfigJson" to categoryConfigJson,
            "categoryUpdatedAt" to now,
            "categoryUpdatedBy" to uid,
            "createdAt" to now,
            "updatedAt" to now,
        )
        roomRef.set(roomPayload).await()

        val existingItems = dao.getItemsForList(list.id).map { it.toDomain() }
        if (existingItems.isNotEmpty()) {
            existingItems.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { item ->
                    val docRef = roomRef.collection(SUBCOLLECTION_ITEMS).document(item.id)
                    batch.set(docRef, itemToFirestoreMap(item, uid))
                }
                batch.commit().await()
            }
        }

        val updatedList = ShoppingListEntity.fromDomain(
            list.copy(
                syncRoomId = invite.roomId,
                syncSecret = invite.inviteSecret,
                syncOwnerUid = uid,
            )
        )
        dao.upsertList(updatedList)

        return ShareRoomResult(
            invite = invite,
            shareMessage = LiveSyncInviteCodec.buildMessengerShareText(cleanName, cleanIcon, invite),
            newlyCreated = true,
        )
    }

    suspend fun joinRoom(invite: LiveSyncInvite): JoinRoomResult {
        val uid = ensureSignedInUid()

        val existingLocal = dao.getAllLists().firstOrNull { it.syncRoomId == invite.roomId }
        if (existingLocal != null) {
            return JoinRoomResult(
                listId = existingLocal.id,
                listName = existingLocal.name,
                alreadyJoined = true,
            )
        }

        val roomRef = firestore.collection(COLLECTION_ROOMS).document(invite.roomId)
        val now = System.currentTimeMillis().coerceAtLeast(1L)

        // Check if caller is already a member before issuing a join update
        val roomSnap = try {
            roomRef.get().await()
        } catch (err: FirebaseFirestoreException) {
            if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                roomRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayUnion(uid),
                        "joinProof" to "$uid:${invite.inviteSecret}",
                        "updatedAt" to now,
                    )
                ).await()
                roomRef.get().await()
            } else {
                throw err
            }
        }

        if (!roomSnap.exists()) {
            throw IllegalStateException("Diese geteilte Liste existiert nicht mehr.")
        }

        val listName = roomSnap.getString("listName")?.trim()?.take(40).orEmpty().ifEmpty { "Geteilte Liste" }
        val listIcon = roomSnap.getString("listIcon")?.trim()?.take(8).orEmpty().ifEmpty { DEFAULT_LIST_ICON }
        val ownerUid = roomSnap.getString("ownerId")
        val categorizationEnabled = roomSnap.getBoolean("categorizationEnabled") ?: true
        val useDefaultCategories = roomSnap.getBoolean("useDefaultCategories") ?: true
        val remoteCatConfig = LiveSyncCategoryCodec.decode(roomSnap.getString("categoryConfigJson"))

        val newListId = "s_${invite.roomId.lowercase()}"
        val remoteItems = roomRef.collection(SUBCOLLECTION_ITEMS).get().await()
        val entities = remoteItems.documents.mapNotNull { doc ->
            documentToItemEntity(doc, newListId, fallbackUpdatedAt = now)
        }

        roomApplyMutex.withLock {
            val nextSort = dao.getMaxListSortOrder() + 1
            dao.upsertList(
                ShoppingListEntity(
                    id = newListId,
                    name = listName,
                    icon = listIcon,
                    sortOrder = nextSort,
                    createdAt = now,
                    categorizationEnabled = categorizationEnabled,
                    useDefaultCategories = useDefaultCategories,
                    syncRoomId = invite.roomId,
                    syncSecret = invite.inviteSecret,
                    syncOwnerUid = ownerUid,
                )
            )
            if (remoteCatConfig != null) {
                applyRemoteCategoryConfig(newListId, remoteCatConfig)
            }
            if (entities.isNotEmpty()) {
                dao.upsertItems(entities)
            }
        }

        return JoinRoomResult(
            listId = newListId,
            listName = listName,
            alreadyJoined = false,
        )
    }

    suspend fun stopOrLeaveSync(list: ShoppingList, deleteRoomIfOwner: Boolean) {
        val roomId = list.syncRoomId ?: return
        val uid = runCatching { ensureSignedInUid() }.getOrNull()

        // Always keep all items and categories locally and unlink the local list immediately
        val currentEntity = dao.getAllLists().firstOrNull { it.id == list.id }
        if (currentEntity != null) {
            dao.upsertList(
                currentEntity.copy(
                    syncRoomId = null,
                    syncSecret = null,
                    syncOwnerUid = null,
                )
            )
        }

        if (uid == null) return
        val roomRef = firestore.collection(COLLECTION_ROOMS).document(roomId)
        val isOwner = list.syncOwnerUid == uid

        runCatching {
            if (isOwner && deleteRoomIfOwner) {
                // Batch-delete all items FIRST to avoid leaving orphaned subcollection docs
                val itemDocs = roomRef.collection(SUBCOLLECTION_ITEMS).get().await().documents
                itemDocs.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
                roomRef.delete().await()
            } else if (!isOwner) {
                roomRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "joinProof" to "",
                        "updatedAt" to System.currentTimeMillis().coerceAtLeast(1L),
                    )
                ).await()
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to update remote room on leave/stop for $roomId", err)
        }
    }

    fun pushListMetadataAsync(list: ShoppingList) {
        val roomId = list.syncRoomId ?: return
        writeQueue.trySend {
            runCatching {
                ensureSignedInUid()
                firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .update(
                        mapOf(
                            "listName" to list.name.trim().take(40).ifEmpty { "Einkaufsliste" },
                            "listIcon" to list.icon.trim().take(16).ifEmpty { DEFAULT_LIST_ICON },
                            "updatedAt" to System.currentTimeMillis().coerceAtLeast(1L),
                        )
                    )
                    .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushListMetadataAsync", err) }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushListMetadataAsync", err)
            }
        }
    }

    fun pushListCategoriesAsync(list: ShoppingList, config: ListCategoryConfig) {
        val roomId = list.syncRoomId ?: return
        writeQueue.trySend {
            runCatching {
                val uid = ensureSignedInUid()
                val now = System.currentTimeMillis().coerceAtLeast(1L)
                val encoded = LiveSyncCategoryCodec.encode(config)
                firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .update(
                        mapOf(
                            "listName" to list.name.trim().take(40).ifEmpty { "Einkaufsliste" },
                            "listIcon" to list.icon.trim().take(16).ifEmpty { DEFAULT_LIST_ICON },
                            "categorizationEnabled" to list.categorizationEnabled,
                            "useDefaultCategories" to list.useDefaultCategories,
                            "categoryConfigJson" to encoded,
                            "categoryUpdatedAt" to now,
                            "categoryUpdatedBy" to uid,
                            "updatedAt" to now,
                        )
                    )
                    .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushListCategoriesAsync", err) }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushListCategoriesAsync", err)
            }
        }
    }

    fun pushItemUpsertAsync(roomId: String, item: ShoppingItem) {
        writeQueue.trySend {
            runCatching {
                val uid = ensureSignedInUid()
                firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .collection(SUBCOLLECTION_ITEMS)
                    .document(item.id)
                    .set(itemToFirestoreMap(item, uid))
                    .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushItemUpsertAsync/${item.id}", err) }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushItemUpsertAsync/${item.id}", err)
            }
        }
    }

    fun pushItemsUpsertAsync(roomId: String, items: List<ShoppingItem>) {
        if (items.isEmpty()) return
        val snapshotItems = items.toList()
        writeQueue.trySend {
            runCatching {
                val uid = ensureSignedInUid()
                val itemsCol = firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .collection(SUBCOLLECTION_ITEMS)
                snapshotItems.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { item ->
                        batch.set(itemsCol.document(item.id), itemToFirestoreMap(item, uid))
                    }
                    batch.commit()
                        .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushItemsUpsertAsync", err) }
                }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushItemsUpsertAsync", err)
            }
        }
    }

    fun pushItemDeleteAsync(roomId: String, itemId: String) {
        writeQueue.trySend {
            runCatching {
                ensureSignedInUid()
                firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .collection(SUBCOLLECTION_ITEMS)
                    .document(itemId)
                    .delete()
                    .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushItemDeleteAsync/$itemId", err) }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushItemDeleteAsync/$itemId", err)
            }
        }
    }

    fun pushItemsDeleteAsync(roomId: String, itemIds: List<String>) {
        if (itemIds.isEmpty()) return
        val snapshotIds = itemIds.toList()
        writeQueue.trySend {
            runCatching {
                ensureSignedInUid()
                val itemsCol = firestore.collection(COLLECTION_ROOMS)
                    .document(roomId)
                    .collection(SUBCOLLECTION_ITEMS)
                snapshotIds.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { id -> batch.delete(itemsCol.document(id)) }
                    batch.commit()
                        .addOnFailureListener { err -> recordRoomWriteError(roomId, "pushItemsDeleteAsync", err) }
                }
            }.onFailure { err ->
                recordRoomWriteError(roomId, "pushItemsDeleteAsync", err)
            }
        }
    }

    private fun itemToFirestoreMap(item: ShoppingItem, uid: String): Map<String, Any> = mapOf(
        "id" to item.id.take(128),
        "summary" to item.summary.trim().take(200).ifEmpty { "Artikel" },
        "note" to item.note.trim().take(500),
        "status" to item.status.name,
        "inCart" to item.inCart,
        "sortOrder" to item.sortOrder.coerceIn(-100_000, 1_000_000),
        "updatedAt" to item.updatedAt.coerceAtLeast(1L),
        "updatedBy" to uid,
        "categoryId" to item.categoryId?.trim()?.take(64).orEmpty(),
    )

    companion object {
        private const val TAG = "CartSmartLiveSync"
        private const val FIREBASE_APP_NAME = "cartsmart-live-sync"
        private const val PROJECT_ID = "mineral-eye-rf6vf"
        private const val ANDROID_APP_ID = "1:192065467287:android:f55dfcc5b7b9228da50ad2"
        private const val ANDROID_API_KEY = "AIzaSyDxK29CREvRIAkH9sO01H5zNuiKgllafVA"
        private const val FIRESTORE_DATABASE_ID = "cartsmart-db"
        private const val COLLECTION_ROOMS = "rooms"
        private const val SUBCOLLECTION_ITEMS = "items"
    }
}
