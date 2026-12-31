package com.keesedip.cartsmart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.keesedip.cartsmart.domain.classifier.DefaultCategories
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.ui.state.CartSmartUiState
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.theme.BrandEmerald
import com.keesedip.cartsmart.ui.theme.InstantDragGrip
import com.keesedip.cartsmart.ui.theme.LiquidGlassBackground
import com.keesedip.cartsmart.ui.theme.LiquidGlassCard
import com.keesedip.cartsmart.ui.theme.LiquidGlassPill
import com.keesedip.cartsmart.ui.theme.ProductIconTile
import com.keesedip.cartsmart.ui.theme.instantReorderColumn
import com.keesedip.cartsmart.ui.theme.parseHexColor
import com.keesedip.cartsmart.ui.theme.rememberInstantReorderState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreRouteScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val nameFocusRequester = remember { FocusRequester() }
    val activeList = state.activeList
    var isFormExpanded by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryInfo?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var iconInput by remember { mutableStateOf("🏷️") }
    var selectedColor by remember { mutableStateOf(DefaultCategories.COLOR_PALETTE.first()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CategoryInfo?>(null) }
    var showListSwitcherMenu by remember { mutableStateOf(false) }
    var showCopyFromDialog by remember { mutableStateOf(false) }

    var localCategories by remember(activeList.id) { mutableStateOf(state.orderedCategories) }
    val reorderState = rememberInstantReorderState("store_route_${activeList.id}")
    val gapPx = with(density) { 8.dp.toPx() }

    LaunchedEffect(activeList.id) {
        isFormExpanded = false
        editingCategory = null
        nameInput = ""
        iconInput = "🏷️"
        selectedColor = DefaultCategories.COLOR_PALETTE.first()
        validationError = null
        pendingDelete = null
        focusManager.clearFocus()
        keyboardController?.hide()
        listState.scrollToItem(0)
    }

    LaunchedEffect(activeList.id, state.orderedCategories, reorderState.draggingId) {
        if (reorderState.draggingId == null) {
            localCategories = state.orderedCategories
        }
    }

    fun resetForm() {
        isFormExpanded = false
        editingCategory = null
        nameInput = ""
        iconInput = "🏷️"
        selectedColor = DefaultCategories.COLOR_PALETTE.first()
        validationError = null
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun startEdit(cat: CategoryInfo) {
        isFormExpanded = true
        editingCategory = cat
        nameInput = cat.name
        iconInput = cat.icon
        selectedColor = cat.colorHex
        validationError = null
        scope.launch {
            listState.animateScrollToItem(1)
            runCatching { nameFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun submitCategory() {
        val trimmedName = nameInput.trim()
        if (trimmedName.isEmpty()) {
            validationError = "Bitte einen Kategorienamen eingeben."
            return
        }
        val duplicate = state.allCategoryNamesLower.any { (id, lowerName) ->
            id != editingCategory?.id && lowerName == trimmedName.lowercase()
        }
        if (duplicate) {
            validationError = "Diese Kategorie gibt es in „${activeList.name}“ bereits."
            return
        }
        viewModel.saveCategory(
            editingId = editingCategory?.id,
            name = trimmedName,
            icon = iconInput.trim().ifEmpty { "🏷️" },
            colorHex = selectedColor,
        )
        resetForm()
    }

    LiquidGlassBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Kategorien & Ladenweg",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .then(
                                        if (state.lists.size > 1) {
                                            Modifier.clickable { showListSwitcherMenu = true }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${activeList.icon} ${activeList.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.lists.size > 1) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Andere Liste wählen",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showListSwitcherMenu,
                                onDismissRequest = { showListSwitcherMenu = false },
                            ) {
                                state.lists.forEach { entry ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${entry.list.icon} ${entry.list.name}",
                                                fontWeight = if (entry.list.id == activeList.id) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                            )
                                        },
                                        onClick = {
                                            showListSwitcherMenu = false
                                            viewModel.selectList(entry.list.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück zur Liste")
                    }
                },
                actions = {
                    TextButton(onClick = onBack) {
                        Text(
                            text = "Fertig",
                            fontWeight = FontWeight.Bold,
                            color = BrandEmerald,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                userScrollEnabled = reorderState.draggingId == null,
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Per-list Categorization Mode Card
                item(key = "cat_mode") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Kategorisierung für „${activeList.name}“",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )

                            val selectedMode = when {
                                !activeList.categorizationEnabled -> 2
                                activeList.useDefaultCategories -> 0
                                else -> 1
                            }
                            val modeLabels = listOf("Supermarkt", "Nur eigene", "Ohne")

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                modeLabels.forEachIndexed { idx, label ->
                                    SegmentedButton(
                                        selected = selectedMode == idx,
                                        onClick = {
                                            when (idx) {
                                                0 -> viewModel.setListCategorizationMode(
                                                    listId = activeList.id,
                                                    categorizationEnabled = true,
                                                    useDefaultCategories = true,
                                                )
                                                1 -> viewModel.setListCategorizationMode(
                                                    listId = activeList.id,
                                                    categorizationEnabled = true,
                                                    useDefaultCategories = false,
                                                )
                                                else -> viewModel.setListCategorizationMode(
                                                    listId = activeList.id,
                                                    categorizationEnabled = false,
                                                    useDefaultCategories = activeList.useDefaultCategories,
                                                )
                                            }
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, modeLabels.size),
                                    ) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            val modeHint = when (selectedMode) {
                                0 -> "Standard-Supermarktkategorien plus eigene Kategorien – unabhängig von anderen Listen."
                                1 -> "Nur eigene Kategorien + Sonstiges – ideal z. B. für Baumarkt, Drogerie oder Packlisten."
                                else -> "Kategorisierung ist für diese Liste deaktiviert (einfache flache Liste)."
                            }
                            Text(
                                text = modeHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (state.lists.size > 1 && activeList.categorizationEnabled) {
                                FilledTonalButton(
                                    onClick = { showCopyFromDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Kategorien aus anderer Liste übernehmen")
                                }
                            }
                        }
                    }
                }

                if (!activeList.categorizationEnabled) {
                    item(key = "flat_mode_info") {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Flache Liste aktiv",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Aktiviere oben „Supermarkt“ oder „Nur eigene“, um für „${activeList.name}“ eigene Kategorien und eine individuelle Reihenfolge festzulegen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    // Create / Edit Category Bento Glass Card (collapsed by default, expandable on tap)
                    item(key = "cat_form") {
                        val isEditMode = editingCategory != null
                        val expanded = isFormExpanded || isEditMode
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (expanded) 180f else 0f,
                            label = "new_cat_chevron",
                        )
                        LiquidGlassCard(
                            shape = RoundedCornerShape(24.dp),
                            accentTint = if (expanded) parseHexColor(selectedColor) else null,
                            elevated = isEditMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isEditMode) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = BrandEmerald,
                                            shape = RoundedCornerShape(24.dp),
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isEditMode) {
                                                resetForm()
                                            } else {
                                                isFormExpanded = !isFormExpanded
                                                if (!isFormExpanded) {
                                                    validationError = null
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(BrandEmerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isEditMode) Icons.Default.Edit else Icons.Default.Add,
                                            contentDescription = null,
                                            tint = BrandEmerald,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = editingCategory?.let {
                                                "Bearbeite: ${it.icon} ${it.name}"
                                            } ?: "Neue Kategorie anlegen",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isEditMode) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (!expanded) {
                                            Text(
                                                text = "Tippen zum Aufklappen · für „${activeList.name}“",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isEditMode) {
                                        TextButton(
                                            onClick = ::resetForm,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Text("Abbrechen")
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.ExpandMore,
                                            contentDescription = if (expanded) "Zuklappen" else "Aufklappen",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .rotate(chevronRotation),
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            OutlinedTextField(
                                                value = iconInput,
                                                onValueChange = { if (it.length <= 8) iconInput = it },
                                                modifier = Modifier.width(66.dp),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                            OutlinedTextField(
                                                value = nameInput,
                                                onValueChange = {
                                                    if (it.length <= 40) {
                                                        nameInput = it
                                                        validationError = null
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .focusRequester(nameFocusRequester),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(onDone = { submitCategory() }),
                                                placeholder = {
                                                    Text(
                                                        if (activeList.useDefaultCategories) {
                                                            "Kategoriename"
                                                        } else {
                                                            "z. B. Werkzeug, Farbe, Holz"
                                                        }
                                                    )
                                                },
                                            )
                                            Button(
                                                onClick = ::submitCategory,
                                                enabled = nameInput.isNotBlank(),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(0.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = BrandEmerald,
                                                    contentColor = Color.White,
                                                ),
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = "Speichern")
                                            }
                                            if (editingCategory != null) {
                                                IconButton(onClick = ::resetForm) {
                                                    Icon(Icons.Default.Close, contentDescription = "Abbrechen")
                                                }
                                            }
                                        }

                                        validationError?.let { err ->
                                            Text(
                                                text = err,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }

                                        // Color Palette
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DefaultCategories.COLOR_PALETTE.forEach { hex ->
                                                val swatchColor = parseHexColor(hex)
                                                val selected = hex.equals(selectedColor, ignoreCase = true)
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .then(
                                                            if (selected) {
                                                                Modifier.border(
                                                                    2.5.dp,
                                                                    MaterialTheme.colorScheme.onSurface,
                                                                    CircleShape,
                                                                )
                                                            } else {
                                                                Modifier
                                                            }
                                                        )
                                                        .clickable { selectedColor = hex },
                                                )
                                            }
                                        }

                                        // Emoji Picker
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            DefaultCategories.ICON_CHOICES.forEach { emoji ->
                                                val selected = emoji == iconInput
                                                Surface(
                                                    onClick = { iconInput = emoji },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (selected) {
                                                        BrandEmerald.copy(alpha = 0.22f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                                    },
                                                    border = if (selected) {
                                                        BorderStroke(1.5.dp, BrandEmerald)
                                                    } else {
                                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                                    },
                                                ) {
                                                    Text(
                                                        text = emoji,
                                                        fontSize = 18.sp,
                                                        modifier = Modifier.padding(6.dp),
                                                    )
                                                }
                                            }
                                        }

                                        editingCategory?.let { cat ->
                                            if (cat.isBuiltin && cat.hasBuiltinEdits) {
                                                TextButton(
                                                    onClick = {
                                                        viewModel.resetBuiltinCategory(cat.id)
                                                        resetForm()
                                                    },
                                                    contentPadding = PaddingValues(0.dp),
                                                ) {
                                                    Text("Auf Standard zurücksetzen")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!activeList.useDefaultCategories && localCategories.size <= 1) {
                        item(key = "custom_only_hint") {
                            LiquidGlassCard(
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isFormExpanded = true
                                        scope.launch {
                                            listState.animateScrollToItem(1)
                                            runCatching { nameFocusRequester.requestFocus() }
                                        }
                                    },
                            ) {
                                Text(
                                    text = "Tipp: Tippe hier oder oben auf „Neue Kategorie anlegen“, um eigene Kategorien für „${activeList.name}“ anzulegen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }

                    item(key = "route_header") {
                        Column(modifier = Modifier.padding(start = 6.dp, top = 6.dp)) {
                            Text(
                                text = "Reihenfolge für „${activeList.name}“",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Einfach direkt am ⋮⋮-Griff ziehen — ohne Gedrückthalten",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "route_draggable_list_${activeList.id}") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .instantReorderColumn(
                                    state = reorderState,
                                    onDragStart = { catId ->
                                        reorderState.draggingId = catId
                                        reorderState.dragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onDragDelta = { catId, delta ->
                                        if (reorderState.draggingId != catId) return@instantReorderColumn
                                        reorderState.dragOffsetY += delta
                                        val curIdx = localCategories.indexOfFirst { it.id == catId }
                                        if (curIdx < 0) return@instantReorderColumn

                                        if (reorderState.dragOffsetY > 0f && curIdx < localCategories.lastIndex) {
                                            val nextId = localCategories[curIdx + 1].id
                                            val step = (reorderState.rowHeights[nextId] ?: 140f) + gapPx
                                            if (reorderState.dragOffsetY > step * 0.5f) {
                                                val mutable = localCategories.toMutableList()
                                                val moved = mutable.removeAt(curIdx)
                                                mutable.add(curIdx + 1, moved)
                                                localCategories = mutable
                                                reorderState.dragOffsetY -= step
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        } else if (reorderState.dragOffsetY < 0f && curIdx > 0) {
                                            val prevId = localCategories[curIdx - 1].id
                                            val step = (reorderState.rowHeights[prevId] ?: 140f) + gapPx
                                            if (-reorderState.dragOffsetY > step * 0.5f) {
                                                val mutable = localCategories.toMutableList()
                                                val moved = mutable.removeAt(curIdx)
                                                mutable.add(curIdx - 1, moved)
                                                localCategories = mutable
                                                reorderState.dragOffsetY += step
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    },
                                    onDragEnd = { catId ->
                                        if (reorderState.draggingId == catId) {
                                            val finalOrder = localCategories.map { it.id }
                                            reorderState.draggingId = null
                                            reorderState.dragOffsetY = 0f
                                            viewModel.saveCategoryOrder(finalOrder)
                                        }
                                    },
                                ),
                        ) {
                            localCategories.forEachIndexed { index, cat ->
                                key(cat.id) {
                                    val isDragging = reorderState.draggingId == cat.id
                                    val isBeingEdited = editingCategory?.id == cat.id
                                    val catColor = parseHexColor(cat.colorHex)
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragging) 1.02f else 1f,
                                        label = "cat_drag_scale",
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDragging) 10f else 0f)
                                            .onGloballyPositioned { coords ->
                                                if (reorderState.draggingId == null && coords.size.height > 0) {
                                                    reorderState.rowHeights[cat.id] = coords.size.height.toFloat()
                                                }
                                            }
                                            .graphicsLayer {
                                                translationY = if (isDragging) reorderState.dragOffsetY else 0f
                                                scaleX = dragScale
                                                scaleY = dragScale
                                            },
                                    ) {
                                        LiquidGlassCard(
                                            shape = RoundedCornerShape(18.dp),
                                            accentTint = catColor,
                                            elevated = isDragging || isBeingEdited,
                                            shadowElevation = if (isDragging) 14.dp else 2.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (isBeingEdited) {
                                                        Modifier.border(
                                                            width = 1.5.dp,
                                                            color = BrandEmerald,
                                                            shape = RoundedCornerShape(18.dp),
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                InstantDragGrip(
                                                    itemId = cat.id,
                                                    isDragging = isDragging,
                                                    reorderState = reorderState,
                                                )

                                                Text(
                                                    text = "${index + 1}.",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.width(24.dp),
                                                )
                                                ProductIconTile(
                                                    icon = cat.icon,
                                                    accentColor = catColor,
                                                    size = 34.dp,
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = cat.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IconButton(
                                                    onClick = { startEdit(cat) },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Bearbeiten",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                if (cat.id != FALLBACK_CATEGORY) {
                                                    IconButton(
                                                        onClick = { pendingDelete = cat },
                                                        modifier = Modifier.size(32.dp),
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Löschen",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeList.useDefaultCategories && state.hiddenCategories.isNotEmpty()) {
                        item(key = "hidden_cats") {
                            Column(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                                Text(
                                    text = "Ausgeblendete Standardkategorien",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    state.hiddenCategories.forEach { cat ->
                                        LiquidGlassPill(onClick = { viewModel.restoreCategory(cat.id) }) {
                                            Text(
                                                text = "↺ ${cat.icon} ${cat.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCopyFromDialog) {
        val otherLists = state.lists.filter { it.list.id != activeList.id }
        var includeLearned by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCopyFromDialog = false },
            title = { Text("Kategorien übernehmen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Wähle eine Liste, deren Kategorien und Reihenfolge für „${activeList.name}“ übernommen werden sollen:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    otherLists.forEach { entry ->
                        val catCount = state.orderedCategoriesByList[entry.list.id]?.size ?: 0
                        Surface(
                            onClick = {
                                viewModel.copyCategoriesFromList(entry.list.id, includeLearned)
                                showCopyFromDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(text = entry.list.icon, fontSize = 20.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.list.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val modeLabel = if (entry.list.useDefaultCategories) {
                                        "Supermarkt · $catCount Kategorien"
                                    } else {
                                        "Nur eigene · $catCount Kategorien"
                                    }
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Gelernte Zuordnungen mitkopieren",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Switch(
                            checked = includeLearned,
                            onCheckedChange = { includeLearned = it },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCopyFromDialog = false }) {
                    Text("Abbrechen")
                }
            },
        )
    }

    pendingDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Kategorie löschen?") },
            text = {
                Text("Kategorie „${cat.name}“ aus „${activeList.name}“ entfernen? Andere Listen bleiben unberührt.")
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Abbrechen")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeCategory(cat.id)
                        if (editingCategory?.id == cat.id) resetForm()
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Löschen")
                }
            },
        )
    }
}
