package com.keesedip.cartsmart

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.keesedip.cartsmart.data.notifications.SharedListNotificationHelper
import com.keesedip.cartsmart.ui.screens.SettingsScreen
import com.keesedip.cartsmart.ui.screens.ShoppingListScreen
import com.keesedip.cartsmart.ui.screens.StoreRouteScreen
import com.keesedip.cartsmart.ui.state.AppDestination
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.theme.CartSmartTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: CartSmartViewModel by viewModels {
        val app = application as CartSmartApp
        CartSmartViewModel.Factory(app.repository, app.settingsRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingInviteIntent(intent)

        setContent {
            CartSmartRoot(
                viewModel = viewModel,
                onWriteUri = ::writeTextToUri,
                onReadUri = ::readTextFromUri,
                onShareJson = ::shareBackupJson,
                onShareText = ::sharePlainText,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingInviteIntent(intent)
    }

    private fun handleIncomingInviteIntent(intent: Intent?) {
        val openListId = intent?.getStringExtra(SharedListNotificationHelper.EXTRA_OPEN_LIST_ID)
        if (!openListId.isNullOrBlank()) {
            viewModel.selectList(openListId)
            viewModel.navigateTo(AppDestination.LIST)
            intent.removeExtra(SharedListNotificationHelper.EXTRA_OPEN_LIST_ID)
        }

        val data = intent?.data ?: return
        val isCustomScheme = data.scheme.equals("cartsmart", ignoreCase = true) &&
            data.host.equals("join", ignoreCase = true)
        val isShortCloudRun = data.scheme.equals("https", ignoreCase = true) &&
            data.host.equals("cartsmart.cloud.run", ignoreCase = true) &&
            (data.path?.startsWith("/j/") == true || data.path?.startsWith("/join") == true)
        val isLegacyGithub = data.scheme.equals("https", ignoreCase = true) &&
            data.host.equals("keesedip.github.io", ignoreCase = true) &&
            (data.path?.startsWith("/CartSmart-Android/join") == true)
        if (isCustomScheme || isShortCloudRun || isLegacyGithub) {
            viewModel.joinSharedListFromInput(data.toString())
        }
    }

    private suspend fun writeTextToUri(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        }
    }

    private suspend fun readTextFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw IllegalStateException("Datei konnte nicht gelesen werden")
    }

    private suspend fun shareBackupJson(json: String) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "cartsmart-backup.json")
            file.writeText(json, Charsets.UTF_8)
            FileProvider.getUriForFile(this@MainActivity, "${packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "CartSmart Einkaufslisten & Ladenweg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "CartSmart Backup teilen"))
    }

    private fun sharePlainText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Einkaufsliste teilen"))
    }
}

@Composable
private fun CartSmartRoot(
    viewModel: CartSmartViewModel,
    onWriteUri: suspend (Uri, String) -> Unit,
    onReadUri: suspend (Uri) -> String,
    onShareJson: suspend (String) -> Unit,
    onShareText: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var importMergeMode by remember { mutableStateOf(true) }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            viewModel.showSnackbar("Benachrichtigungen im System deaktiviert – jederzeit in den Android-Einstellungen aktivierbar")
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!alreadyGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val hasAnySharedList = remember(state.lists) { state.lists.any { it.list.isShared } }
    LaunchedEffect(hasAnySharedList, state.settings.sharedListNotificationsEnabled) {
        if (hasAnySharedList && state.settings.sharedListNotificationsEnabled && !askedNotificationPermission) {
            askedNotificationPermission = true
            requestNotificationPermissionIfNeeded()
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.submitSpokenText(spoken)
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    onWriteUri(uri, json)
                }.onSuccess {
                    viewModel.showSnackbar("Backup gespeichert")
                }.onFailure { err ->
                    viewModel.showSnackbar("Speichern fehlgeschlagen: ${err.message}")
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { onReadUri(uri) }
                    .onSuccess { raw -> viewModel.importBackupJson(raw, merge = importMergeMode) }
                    .onFailure { err ->
                        viewModel.showSnackbar("Lesen fehlgeschlagen: ${err.message}")
                    }
            }
        }
    }

    // Clear stale input focus & keyboard whenever switching screens
    LaunchedEffect(state.destination) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    LaunchedEffect(state.snackbarEvent?.id) {
        val event = state.snackbarEvent ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = event.message,
            actionLabel = event.actionLabel,
            duration = if (event.undoCheckoutIds != null) {
                SnackbarDuration.Long
            } else {
                SnackbarDuration.Short
            },
        )
        if (result == SnackbarResult.ActionPerformed && event.undoCheckoutIds != null) {
            viewModel.undoCheckout(event.undoCheckoutIds)
        }
        viewModel.consumeSnackbar(event.id)
    }

    BackHandler(enabled = state.destination != AppDestination.LIST) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        viewModel.navigateTo(AppDestination.LIST)
    }

    CartSmartTheme(
        themeMode = state.settings.themeMode,
        dynamicColor = state.settings.dynamicColor,
    ) {
        val isDark = com.keesedip.cartsmart.ui.theme.LocalIsDarkTheme.current
        val activity = androidx.compose.ui.platform.LocalContext.current as? ComponentActivity
        LaunchedEffect(isDark) {
            activity?.enableEdgeToEdge(
                statusBarStyle = if (isDark) {
                    androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    androidx.activity.SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                },
                navigationBarStyle = if (isDark) {
                    androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    androidx.activity.SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                },
            )
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = if (state.destination == AppDestination.LIST) 88.dp else 12.dp,
                        ),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = if (isDark) Color(0xFF1D2E38) else Color(0xFF152921),
                        contentColor = Color(0xFFF3F8F5),
                        actionColor = Color(0xFF4ADE99),
                    )
                }
            },
        ) { _ ->
            AnimatedContent(
                targetState = state.destination,
                transitionSpec = {
                    val enteringSubscreen = initialState == AppDestination.LIST && targetState != AppDestination.LIST
                    val returningToList = initialState != AppDestination.LIST && targetState == AppDestination.LIST
                    when {
                        enteringSubscreen -> {
                            (slideInHorizontally(animationSpec = tween(230)) { it / 4 } +
                                fadeIn(animationSpec = tween(200))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(200)) { -it / 8 } +
                                    fadeOut(animationSpec = tween(160)))
                        }
                        returningToList -> {
                            (slideInHorizontally(animationSpec = tween(230)) { -it / 4 } +
                                fadeIn(animationSpec = tween(200))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(200)) { it / 5 } +
                                    fadeOut(animationSpec = tween(160)))
                        }
                        else -> {
                            fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(160))
                        }
                    }
                },
                label = "destination_transition",
            ) { destination ->
                when (destination) {
                    AppDestination.LIST -> ShoppingListScreen(
                        state = state,
                        viewModel = viewModel,
                        onShareText = onShareText,
                        onStartVoiceInput = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Artikel sprechen, z. B. 2 Liter Milch")
                            }
                            try {
                                voiceInputLauncher.launch(intent)
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showSnackbar("Spracheingabe auf diesem Gerät nicht verfügbar")
                            }
                        },
                    )
                    AppDestination.STORE_ROUTE -> StoreRouteScreen(
                        state = state,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateTo(AppDestination.LIST) },
                    )
                    AppDestination.SETTINGS -> SettingsScreen(
                        state = state,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateTo(AppDestination.LIST) },
                        onSharePlainText = {
                            onShareText(viewModel.formatActiveListAsPlainText())
                        },
                        onShareBackup = {
                            scope.launch {
                                runCatching { onShareJson(viewModel.exportBackupJson()) }
                                    .onFailure { err ->
                                        viewModel.showSnackbar("Teilen fehlgeschlagen: ${err.message}")
                                    }
                            }
                        },
                        onSaveBackupFile = {
                            createBackupLauncher.launch("cartsmart-backup.json")
                        },
                        onImportMerge = {
                            importMergeMode = true
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onImportReplace = {
                            importMergeMode = false
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
                    )
                }
            }
        }
    }
}
