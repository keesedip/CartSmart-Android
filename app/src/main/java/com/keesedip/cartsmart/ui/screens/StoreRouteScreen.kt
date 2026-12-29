package com.keesedip.cartsmart.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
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
import com.keesedip.cartsmart.ui.theme.LiquidGlassBackground
import com.keesedip.cartsmart.ui.theme.LiquidGlassCard
import com.keesedip.cartsmart.ui.theme.LiquidGlassPill
import com.keesedip.cartsmart.ui.theme.ProductIconTile
import com.keesedip.cartsmart.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreRouteScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var editingCategory by remember { mutableStateOf<CategoryInfo?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var iconInput by remember { mutableStateOf("🏷️") }
    var selectedColor by remember { mutableStateOf(DefaultCategories.COLOR_PALETTE.first()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CategoryInfo?>(null) }

    // Drag & Drop state for categories in Store Route
    var localCategories by remember { mutableStateOf(state.orderedCategories) }
    var draggingCatId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Float>() }

    LaunchedEffect(state.orderedCategories, draggingCatId) {
        if (draggingCatId == null) {
            localCategories = state.orderedCategories
        }
    }

    fun resetForm() {
        editingCategory = null
        nameInput = ""
        iconInput = "🏷️"
        selectedColor = DefaultCategories.COLOR_PALETTE.first()
        validationError = null
    }

    fun startEdit(cat: CategoryInfo) {
        editingCategory = cat
        nameInput = cat.name
        iconInput = cat.icon
        selectedColor = cat.colorHex
        validationError = null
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
            validationError = "Diese Kategorie gibt es bereits (eventuell unter den gelöschten)."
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
                title = { Text("Ladenweg & Kategorien", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Create / Edit Category Bento Glass Card
                item(key = "cat_form") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        accentTint = parseHexColor(selectedColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (editingCategory == null) "Neue Kategorie" else "Kategorie bearbeiten",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )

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
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    placeholder = { Text("Kategoriename") },
                                )
                                Button(
                                    onClick = ::submitCategory,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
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

                item(key = "route_header") {
                    Column(modifier = Modifier.padding(start = 6.dp, top = 6.dp)) {
                        Text(
                            text = "Ladenweg (Reihenfolge im Supermarkt)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Am ⋮⋮-Griff ziehen oder Pfeile nutzen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Draggable Category List (rendered in a Column for smooth cross-row drag & drop)
                item(key = "route_draggable_list") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        localCategories.forEachIndexed { index, cat ->
                            val isDragging = draggingCatId == cat.id
                            val catColor = parseHexColor(cat.colorHex)
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.025f else 1f,
                                label = "cat_drag_scale",
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .onGloballyPositioned { coords ->
                                        if (!isDragging && coords.size.height > 0) {
                                            rowHeights[cat.id] = coords.size.height.toFloat()
                                        }
                                    }
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = dragScale
                                        scaleY = dragScale
                                        rotationZ = if (isDragging) -0.45f else 0f
                                    },
                            ) {
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    accentTint = catColor,
                                    elevated = isDragging,
                                    shadowElevation = if (isDragging) 16.dp else 2.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        // 6-Dot Drag & Drop Grip
                                        Box(
                                            modifier = Modifier
                                                .size(width = 32.dp, height = 38.dp)
                                                .pointerInput(cat.id) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = {
                                                            draggingCatId = cat.id
                                                            dragOffsetY = 0f
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        },
                                                        onVerticalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            if (draggingCatId != cat.id) return@detectVerticalDragGestures
                                                            dragOffsetY += dragAmount
                                                            val curIdx = localCategories.indexOfFirst { it.id == cat.id }
                                                            if (curIdx < 0) return@detectVerticalDragGestures

                                                            if (dragOffsetY > 0f && curIdx < localCategories.lastIndex) {
                                                                val nextId = localCategories[curIdx + 1].id
                                                                val step = (rowHeights[nextId] ?: 140f) + 20f
                                                                if (dragOffsetY > step * 0.5f) {
                                                                    val mutable = localCategories.toMutableList()
                                                                    val moved = mutable.removeAt(curIdx)
                                                                    mutable.add(curIdx + 1, moved)
                                                                    localCategories = mutable
                                                                    dragOffsetY -= step
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else if (dragOffsetY < 0f && curIdx > 0) {
                                                                val prevId = localCategories[curIdx - 1].id
                                                                val step = (rowHeights[prevId] ?: 140f) + 20f
                                                                if (-dragOffsetY > step * 0.5f) {
                                                                    val mutable = localCategories.toMutableList()
                                                                    val moved = mutable.removeAt(curIdx)
                                                                    mutable.add(curIdx - 1, moved)
                                                                    localCategories = mutable
                                                                    dragOffsetY += step
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (draggingCatId == cat.id) {
                                                                val finalOrder = localCategories.map { it.id }
                                                                draggingCatId = null
                                                                dragOffsetY = 0f
                                                                viewModel.saveCategoryOrder(finalOrder)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            if (draggingCatId == cat.id) {
                                                                draggingCatId = null
                                                                dragOffsetY = 0f
                                                            }
                                                        },
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragIndicator,
                                                contentDescription = "Ziehen zum Sortieren",
                                                tint = if (isDragging) {
                                                    BrandEmerald
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                                },
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }

                                        Text(
                                            text = "${index + 1}.",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(22.dp),
                                        )
                                        ProductIconTile(
                                            icon = cat.icon,
                                            accentColor = catColor,
                                            size = 34.dp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { viewModel.moveCategory(cat.id, -1) },
                                            enabled = index > 0,
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Nach oben", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.moveCategory(cat.id, 1) },
                                            enabled = index < localCategories.lastIndex,
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Nach unten", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { startEdit(cat) },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Bearbeiten", modifier = Modifier.size(17.dp))
                                        }
                                        if (cat.id != FALLBACK_CATEGORY) {
                                            IconButton(
                                                onClick = { pendingDelete = cat },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Löschen",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.hiddenCategories.isNotEmpty()) {
                    item(key = "hidden_cats") {
                        Column(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                            Text(
                                text = "Gelöschte Kategorien",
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

    pendingDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Kategorie löschen?") },
            text = {
                Text("Kategorie „${cat.name}“ löschen? Zugeordnete Artikel werden automatisch neu eingeordnet.")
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Löschen")
                }
            },
        )
    }
}
