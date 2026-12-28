package com.keesedip.cartsmart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.ui.state.AppDestination
import com.keesedip.cartsmart.ui.state.CartSmartUiState
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.state.CategoryGroupUi
import com.keesedip.cartsmart.ui.theme.BrandEmerald
import com.keesedip.cartsmart.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingListScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    modifier: Modifier = Modifier,
) {
    val compact = state.settings.compactMode

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Einkaufsliste",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = if (state.openCount == 1) "1 Artikel" else "${state.openCount} Artikel",
                                highlighted = false,
                            )
                            if (state.inCartCount > 0) {
                                StatusPill(
                                    text = "${state.inCartCount} im Wagen",
                                    highlighted = true,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(
                            onClick = { viewModel.navigateTo(AppDestination.STORE_ROUTE) },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Ladenweg & Kategorien",
                            )
                        }
                        FilledTonalIconButton(
                            onClick = { viewModel.navigateTo(AppDestination.SETTINGS) },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Einstellungen & Offline-Sync",
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = state.openCount > 0 && state.inCartCount > 0) {
                    val progress by animateFloatAsState(
                        targetValue = if (state.openCount > 0) {
                            state.inCartCount.toFloat() / state.openCount.toFloat()
                        } else {
                            0f
                        },
                        label = "cart_progress",
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = BrandEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Quick-Add Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.queryText,
                        onValueChange = viewModel::onQueryChanged,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("z. B. 2 l Milch") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.submitNewItem() }),
                        trailingIcon = state.previewCategory?.let { cat ->
                            {
                                val catColor = parseHexColor(cat.colorHex)
                                Surface(
                                    onClick = viewModel::toggleQuickCategoryPicker,
                                    shape = RoundedCornerShape(10.dp),
                                    color = catColor.copy(alpha = 0.16f),
                                    modifier = Modifier.padding(end = 6.dp),
                                ) {
                                    Text(
                                        text = "${cat.icon} ${cat.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        },
                    )
                    Button(
                        onClick = { viewModel.submitNewItem() },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Artikel hinzufügen",
                        )
                    }
                }

                // Quick category override picker
                AnimatedVisibility(visible = state.showQuickCategoryPicker && state.queryText.isNotBlank()) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val activeId = state.previewCategory?.id
                        state.orderedCategories.forEach { cat ->
                            FilterChip(
                                selected = cat.id == activeId,
                                onClick = { viewModel.selectQuickCategoryOverride(cat.id) },
                                label = {
                                    Text(
                                        text = "${cat.icon} ${cat.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                            )
                        }
                    }
                }

                // Autocomplete suggestions
                AnimatedVisibility(visible = state.suggestions.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 3.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column {
                            state.suggestions.forEachIndexed { idx, suggestion ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.submitNewItem(suggestion.item.summary) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = suggestion.item.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${suggestion.category.icon} ${suggestion.category.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Main Scrollable List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = 14.dp,
                vertical = if (compact) 8.dp else 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
        ) {
            if (state.groups.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(text = "🛒", style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Alles erledigt!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Füge oben einen Artikel hinzu oder wähle aus „Schon mal gekauft“.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(
                    items = state.groups,
                    key = { it.category.id },
                ) { group ->
                    CategoryGroupCard(
                        group = group,
                        compact = compact,
                        tapRowToCheck = state.settings.tapRowToCheck,
                        highlightedItemId = state.highlightedItemId,
                        onToggleCollapsed = { viewModel.toggleGroupCollapsed(group.category.id) },
                        onToggleCart = viewModel::toggleCart,
                        onEditItem = viewModel::openEditItem,
                        onMoveItem = { itemId, dir ->
                            val openIds = group.items.filter { !it.inCart }.map { it.id }
                            viewModel.moveItemInCategory(itemId, dir, openIds)
                        },
                    )
                }
            }

            // Checkout Bar
            if (state.inCartCount > 0) {
                item(key = "checkout_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = viewModel::checkoutInCart,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Einkauf abschließen (${state.inCartCount})",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        FilledTonalButton(
                            onClick = viewModel::clearCart,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Leeren", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Recently Bought ("Schon mal gekauft")
            if (state.settings.showHistory && state.recentHistory.isNotEmpty()) {
                item(key = "history") {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "SCHON MAL GEKAUFT",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.recentHistory.size > 10) {
                                TextButton(onClick = viewModel::toggleShowAllHistory) {
                                    Text(
                                        text = if (state.showAllHistory) {
                                            "Weniger"
                                        } else {
                                            "Alle (${state.recentHistory.size})"
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val visibleHistory = if (state.showAllHistory) {
                            state.recentHistory
                        } else {
                            state.recentHistory.take(10)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            visibleHistory.forEach { item ->
                                Surface(
                                    onClick = { viewModel.submitNewItem(item.summary) },
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "＋ ${item.summary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Item Modal
    state.editingItem?.let { item ->
        EditItemDialog(
            item = item,
            categories = state.orderedCategories,
            learned = state.learned,
            onDismiss = viewModel::closeEditItem,
            onDelete = { viewModel.deleteItem(item.id) },
            onSave = { name, note, catId, resetLearned ->
                viewModel.saveEditItem(item.id, name, note, catId, resetLearned)
            },
        )
    }
}

@Composable
private fun StatusPill(text: String, highlighted: Boolean) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (highlighted) {
            BrandEmerald.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun CategoryGroupCard(
    group: CategoryGroupUi,
    compact: Boolean,
    tapRowToCheck: Boolean,
    highlightedItemId: String?,
    onToggleCollapsed: () -> Unit,
    onToggleCart: (String) -> Unit,
    onEditItem: (String) -> Unit,
    onMoveItem: (String, Int) -> Unit,
) {
    val catColor = parseHexColor(group.category.colorHex)
    val chevronRotation by animateFloatAsState(
        targetValue = if (group.isCollapsed) -90f else 0f,
        label = "chevron",
    )
    val openUnchecked = group.items.filter { !it.inCart }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, catColor.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(catColor.copy(alpha = 0.06f)),
        ) {
            // Left color accent bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .heightIn(min = 44.dp)
                    .background(catColor),
            )
            Column(modifier = Modifier.weight(1f)) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleCollapsed)
                        .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${group.category.icon} ${group.category.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val badge = if (group.inCartCount > 0) {
                            "${group.inCartCount}/${group.items.size}"
                        } else {
                            "${group.items.size}"
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(chevronRotation),
                        )
                    }
                }

                AnimatedVisibility(visible = !group.isCollapsed) {
                    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                        group.items.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                            }
                            val uncheckedIdx = openUnchecked.indexOfFirst { it.id == item.id }
                            ShoppingItemRow(
                                item = item,
                                catColor = catColor,
                                compact = compact,
                                tapRowToCheck = tapRowToCheck,
                                isHighlighted = item.id == highlightedItemId,
                                canMoveUp = !item.inCart && uncheckedIdx > 0,
                                canMoveDown = !item.inCart && uncheckedIdx >= 0 && uncheckedIdx < openUnchecked.lastIndex,
                                onToggleCart = { onToggleCart(item.id) },
                                onEdit = { onEditItem(item.id) },
                                onMoveUp = { onMoveItem(item.id, -1) },
                                onMoveDown = { onMoveItem(item.id, 1) },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    catColor: Color,
    compact: Boolean,
    tapRowToCheck: Boolean,
    isHighlighted: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleCart: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val parsed = remember(item.summary) { ItemClassifier.parseQuantity(item.summary) }
    val rowBg by animateColorAsState(
        targetValue = if (isHighlighted) BrandEmerald.copy(alpha = 0.22f) else Color.Transparent,
        label = "row_flash",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .then(if (tapRowToCheck) Modifier.clickable(onClick = onToggleCart) else Modifier)
            .alpha(if (item.inCart) 0.55f else 1f)
            .padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Check circle button
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleCart),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(23.dp)
                    .clip(CircleShape)
                    .background(if (item.inCart) BrandEmerald else Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = if (item.inCart) BrandEmerald else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (item.inCart) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Im Wagen",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (parsed.quantity.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = catColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = parsed.quantity,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = parsed.name.ifEmpty { item.summary },
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.inCart) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (canMoveUp || canMoveDown) {
            if (canMoveUp) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Nach oben",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (canMoveDown) {
                IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Nach unten",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Bearbeiten",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditItemDialog(
    item: ShoppingItem,
    categories: List<CategoryInfo>,
    learned: Map<String, String>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit,
) {
    val orderedIds = remember(categories) { categories.map { it.id } }
    val initialCat = remember(item, learned, orderedIds) {
        ItemClassifier.resolveCategory(item.summary, learned, orderedIds)
    }
    val itemKey = remember(item) { ItemClassifier.normalizeKey(item.summary) }
    val hadLearned = remember(itemKey, learned) { learned.containsKey(itemKey) }

    var name by remember(item.id) { mutableStateOf(item.summary) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var selectedCatId by remember(item.id) { mutableStateOf(initialCat) }
    var resetLearned by remember(item.id) { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    val selectedCat = categories.firstOrNull { it.id == selectedCatId }
        ?: categories.firstOrNull { it.id == FALLBACK_CATEGORY }
        ?: categories.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Artikel bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Artikel (mit optionaler Menge)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notiz (optional)") },
                    placeholder = { Text("z. B. Bio, 3,5 % oder Marke") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                ) {
                    OutlinedTextField(
                        value = "${selectedCat.icon} ${selectedCat.name}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategorie") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.icon} ${cat.name}") },
                                onClick = {
                                    selectedCatId = cat.id
                                    resetLearned = false
                                    dropdownExpanded = false
                                },
                            )
                        }
                    }
                }
                if (hadLearned && !resetLearned) {
                    TextButton(
                        onClick = {
                            resetLearned = true
                            val auto = ItemClassifier.guessCategory(ItemClassifier.normalizeKey(name))
                            selectedCatId = if (auto in orderedIds) auto else FALLBACK_CATEGORY
                        },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Automatische Kategorie wiederherstellen")
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Löschen")
                }
                TextButton(onClick = onDismiss) {
                    Text("Abbrechen")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), note.trim(), selectedCatId, resetLearned)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
            ) {
                Text("Speichern")
            }
        },
    )
}
