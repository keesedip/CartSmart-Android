package com.keesedip.cartsmart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RemoveShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.classifier.ProductIconResolver
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList
import com.keesedip.cartsmart.ui.state.AppDestination
import com.keesedip.cartsmart.ui.state.CartSmartUiState
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.state.CategoryGroupUi
import com.keesedip.cartsmart.ui.state.ShoppingListUi
import com.keesedip.cartsmart.ui.theme.BrandAmber
import com.keesedip.cartsmart.ui.theme.BrandEmerald
import com.keesedip.cartsmart.ui.theme.BrandEmeraldDeep
import com.keesedip.cartsmart.ui.theme.InstantDragGrip
import com.keesedip.cartsmart.ui.theme.InstantReorderState
import com.keesedip.cartsmart.ui.theme.LiquidGlassBackground
import com.keesedip.cartsmart.ui.theme.LiquidGlassCard
import com.keesedip.cartsmart.ui.theme.LiquidGlassPill
import com.keesedip.cartsmart.ui.theme.LocalIsDarkTheme
import com.keesedip.cartsmart.ui.theme.ProductIconTile
import com.keesedip.cartsmart.ui.theme.glassBorderBrush
import com.keesedip.cartsmart.ui.theme.glassFillBrush
import com.keesedip.cartsmart.ui.theme.instantReorderColumn
import com.keesedip.cartsmart.ui.theme.parseHexColor
import com.keesedip.cartsmart.ui.theme.rememberInstantReorderState

private val LIST_ICON_CHOICES = listOf(
    "🛒", "🏪", "🧴", "🔧", "🏠", "🎉", "🏕️", "🐾", "💊", "🌱", "🎁", "📋",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ShoppingListScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    onShareText: (String) -> Unit,
    onStartVoiceInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = state.settings.compactMode
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var isInputFocused by remember { mutableStateOf(false) }
    var showListsDialog by remember { mutableStateOf(false) }
    var showLiveSyncDialog by remember { mutableStateOf(false) }
    var isAnyItemDragging by remember { mutableStateOf(false) }

    fun focusComposer() {
        inputFocusRequester.requestFocus()
        keyboardController?.show()
    }

    fun dismissComposerFocus() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    // Reset scroll to top cleanly when switching lists
    LaunchedEffect(state.activeList.id) {
        listState.scrollToItem(0)
    }

    // Auto-scroll to the category card containing a newly added, updated, or edited item
    LaunchedEffect(state.highlightedItemId, state.groups) {
        val targetId = state.highlightedItemId ?: return@LaunchedEffect
        val groupIdx = state.groups.indexOfFirst { group ->
            group.items.any { it.id == targetId }
        }
        if (groupIdx >= 0) {
            listState.animateScrollToItem(groupIdx)
        }
    }

    LiquidGlassBackground(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // Minimalist Liquid Bento Header with Multi-List Switcher & Live-Sync Pill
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
                        // Tappable List Title Switcher
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    dismissComposerFocus()
                                    showListsDialog = true
                                }
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = state.activeList.icon,
                                fontSize = 24.sp,
                            )
                            Text(
                                text = state.activeList.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Liste wechseln oder anlegen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Live-Sync Share / Join Pill
                            val isShared = state.activeList.isShared
                            val syncStatus = state.activeListSyncStatus
                            val dotColor = when {
                                syncStatus?.errorMessage != null -> MaterialTheme.colorScheme.error
                                syncStatus?.isFromCache == true || syncStatus?.hasPendingWrites == true -> BrandAmber
                                else -> BrandEmerald
                            }
                            LiquidGlassPill(
                                onClick = {
                                    dismissComposerFocus()
                                    showLiveSyncDialog = true
                                },
                                accentTint = if (isShared) BrandEmerald else null,
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isShared) 10.dp else 9.dp,
                                        vertical = 7.dp,
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (isShared) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        val count = syncStatus?.memberCount ?: 1
                                        Text(
                                            text = if (count > 1) "Live · $count" else "Live",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.GroupAdd,
                                            contentDescription = "Liste live teilen oder beitreten",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            // Optional Floating Glass Progress Pill
                            if (state.settings.showHeaderProgress) {
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(99.dp),
                                    shadowElevation = if (isDark) 2.dp else 5.dp,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        val summaryText = if (state.inCartCount > 0) {
                                            "${state.inCartCount} / ${state.openCount}"
                                        } else if (state.openCount == 1) {
                                            "1 Artikel"
                                        } else {
                                            "${state.openCount} Artikel"
                                        }
                                        Text(
                                            text = summaryText,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (state.openCount > 0) {
                                            val progress by animateFloatAsState(
                                                targetValue = state.inCartCount.toFloat() / state.openCount.toFloat(),
                                                label = "pill_progress",
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier
                                                    .width(68.dp)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(99.dp)),
                                                color = BrandEmerald,
                                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Floating Liquid Glass Search, Voice & Quick-Add Capsule with clear focus glow
                    val capsuleFocusBorder by animateColorAsState(
                        targetValue = if (isInputFocused) BrandEmerald else Color.Transparent,
                        label = "capsule_focus_border",
                    )
                    val searchIconTint by animateColorAsState(
                        targetValue = if (isInputFocused) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "search_icon_tint",
                    )
                    LiquidGlassCard(
                        shape = RoundedCornerShape(99.dp),
                        accentTint = if (isInputFocused) BrandEmerald else null,
                        elevated = isInputFocused,
                        shadowElevation = if (isInputFocused) 10.dp else if (isDark) 2.dp else 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isInputFocused) 1.5.dp else 0.dp,
                                color = capsuleFocusBorder,
                                shape = RoundedCornerShape(99.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = searchIconTint,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (state.queryText.isEmpty()) {
                                    Text(
                                        text = "Artikel hinzufügen…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                BasicTextField(
                                    value = state.queryText,
                                    onValueChange = viewModel::onQueryChanged,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(BrandEmerald),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (state.queryText.isNotBlank()) {
                                                viewModel.submitNewItem()
                                            } else {
                                                dismissComposerFocus()
                                            }
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(inputFocusRequester)
                                        .onFocusChanged { isInputFocused = it.isFocused },
                                )
                            }

                            if (state.queryText.isEmpty()) {
                                // Voice input button (native equivalent to HA Assist)
                                IconButton(
                                    onClick = {
                                        dismissComposerFocus()
                                        onStartVoiceInput()
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Spracheingabe",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                // Live Category Preview Pill (tappable to override category before adding)
                                state.previewCategory?.let { cat ->
                                    val catColor = parseHexColor(cat.colorHex)
                                    LiquidGlassPill(
                                        onClick = viewModel::toggleQuickCategoryPicker,
                                        accentTint = catColor,
                                        modifier = Modifier.padding(end = 4.dp),
                                    ) {
                                        Text(
                                            text = "${cat.icon} ${cat.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = viewModel::clearQuery,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Eingabe leeren",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Circular Emerald Add Button
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .shadow(4.dp, CircleShape, ambientColor = BrandEmerald, spotColor = BrandEmerald)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDeep))
                                    )
                                    .clickable {
                                        if (state.queryText.isBlank()) {
                                            focusComposer()
                                        } else {
                                            viewModel.submitNewItem()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Artikel hinzufügen",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    // Hint when typed item already exists in the currently selected category
                    AnimatedVisibility(
                        visible = state.previewDuplicateInCategory &&
                            state.activeList.categorizationEnabled &&
                            state.previewCategory != null &&
                            !state.showQuickCategoryPicker,
                    ) {
                        state.previewCategory?.let { cat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiquidGlassPill(
                                    onClick = viewModel::toggleQuickCategoryPicker,
                                    accentTint = BrandAmber,
                                ) {
                                    Text(
                                        text = "Bereits in ${cat.icon} ${cat.name} · andere Kategorie wählen",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Quick category override chips (marks categories already containing this item)
                    AnimatedVisibility(visible = state.showQuickCategoryPicker && state.queryText.isNotBlank()) {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (state.occupiedCategoriesForQuery.isNotEmpty()) {
                                    Text(
                                        text = "Wähle eine freie Kategorie (✓ = bereits enthalten)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val activeId = state.previewCategory?.id
                                    state.orderedCategories.forEach { cat ->
                                        val isOccupied = cat.id in state.occupiedCategoriesForQuery
                                        FilterChip(
                                            selected = cat.id == activeId,
                                            onClick = { viewModel.selectQuickCategoryOverride(cat.id) },
                                            label = {
                                                Text(
                                                    text = if (isOccupied) {
                                                        "✓ ${cat.icon} ${cat.name}"
                                                    } else {
                                                        "${cat.icon} ${cat.name}"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live autocomplete suggestions
                    AnimatedVisibility(visible = state.suggestions.isNotEmpty()) {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            elevated = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        ) {
                            Column {
                                state.suggestions.forEachIndexed { idx, suggestion ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        )
                                    }
                                    val productIcon = remember(suggestion.item.summary, suggestion.category.icon) {
                                        ProductIconResolver.resolveIcon(
                                            suggestion.item.summary,
                                            suggestion.category.icon,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val targetCat = state.pendingCategoryOverride ?: suggestion.category.id
                                                viewModel.submitNewItem(
                                                    explicitText = suggestion.item.summary,
                                                    explicitCategoryId = if (state.activeList.categorizationEnabled) targetCat else null,
                                                )
                                                dismissComposerFocus()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(text = productIcon, fontSize = 18.sp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = suggestion.item.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (state.activeList.categorizationEnabled) {
                                            Text(
                                                text = suggestion.category.name,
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

                // Bento Category Modules & History
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    userScrollEnabled = !isAnyItemDragging,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 112.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
                ) {
                    if (state.groups.isEmpty()) {
                        item(key = "empty") {
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .clickable { focusComposer() },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(text = state.activeList.icon, fontSize = 40.sp)
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "Alles erledigt!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Tippe hier oder oben, um einen Artikel hinzuzufügen.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = state.groups,
                            key = { "${state.activeList.id}_${it.category.id}" },
                        ) { group ->
                            BentoGlassCategoryCard(
                                group = group,
                                compact = compact,
                                tapRowToCheck = state.settings.tapRowToCheck,
                                showCategoryHeader = state.activeList.categorizationEnabled,
                                highlightedItemId = state.highlightedItemId,
                                onToggleCollapsed = {
                                    dismissComposerFocus()
                                    viewModel.toggleGroupCollapsed(group.category.id)
                                },
                                onToggleCart = { id ->
                                    dismissComposerFocus()
                                    viewModel.toggleCart(id)
                                },
                                onEditItem = { id ->
                                    dismissComposerFocus()
                                    viewModel.openEditItem(id)
                                },
                                onReorderItems = viewModel::reorderItemsInCategory,
                                onDraggingChanged = { isAnyItemDragging = it },
                            )
                        }
                    }

                    // Clear-cart subtle pill when items are in cart
                    if (state.inCartCount > 0) {
                        item(key = "clear_cart_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                LiquidGlassPill(onClick = viewModel::clearCart) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RemoveShoppingCart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Wagen leeren",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // "Schon mal gekauft" glass chips (tap = add again, long-press = remove from history)
                    if (state.settings.showHistory && state.recentHistory.isNotEmpty()) {
                        item(key = "history") {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.padding(start = 4.dp)) {
                                        Text(
                                            text = "Schon mal gekauft",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Antippen zum Hinzufügen · gedrückt halten zum Entfernen",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (state.recentHistory.size > 10) {
                                        TextButton(
                                            onClick = viewModel::toggleShowAllHistory,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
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
                                Spacer(Modifier.height(8.dp))
                                val visibleHistory = if (state.showAllHistory) {
                                    state.recentHistory
                                } else {
                                    state.recentHistory.take(10)
                                }
                                val openKeysInActive = remember(state.groups) {
                                    state.groups.flatMap { it.items }
                                        .map { ItemClassifier.normalizeKey(it.summary) }
                                        .toSet()
                                }
                                val historyKeyCounts = remember(state.recentHistory) {
                                    state.recentHistory.groupingBy { ItemClassifier.normalizeKey(it.summary) }.eachCount()
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    visibleHistory.forEach { item ->
                                        val historyCat = state.recentHistoryCategories[item.id]
                                        val icon = remember(item.summary, historyCat?.icon) {
                                            ProductIconResolver.resolveIcon(item.summary, historyCat?.icon ?: "＋")
                                        }
                                        val normKey = remember(item.summary) { ItemClassifier.normalizeKey(item.summary) }
                                        val chipLabel = if (
                                            state.activeList.categorizationEnabled &&
                                            historyCat != null &&
                                            (normKey in openKeysInActive || (historyKeyCounts[normKey] ?: 0) > 1)
                                        ) {
                                            "$icon ${item.summary} · ${historyCat.icon} ${historyCat.name}"
                                        } else {
                                            "$icon ${item.summary}"
                                        }
                                        LiquidGlassPill(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .combinedClickable(
                                                    onClick = {
                                                        viewModel.submitNewItem(
                                                            explicitText = item.summary,
                                                            explicitCategoryId = if (state.activeList.categorizationEnabled) historyCat?.id else null,
                                                        )
                                                    },
                                                    onLongClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        viewModel.removeFromHistory(item)
                                                    },
                                                ),
                                        ) {
                                            Text(
                                                text = chipLabel,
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

            // Floating One-Handed Liquid Glass Bottom Thumb Dock
            LiquidBottomThumbDock(
                inCartCount = state.inCartCount,
                openCount = state.openCount,
                onOpenStoreRoute = {
                    dismissComposerFocus()
                    viewModel.navigateTo(AppDestination.STORE_ROUTE)
                },
                onCheckout = {
                    dismissComposerFocus()
                    viewModel.checkoutInCart()
                },
                onFocusAdd = ::focusComposer,
                onOpenSettings = {
                    dismissComposerFocus()
                    viewModel.navigateTo(AppDestination.SETTINGS)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // Multi-List Switcher & Manager Dialog
    if (showListsDialog) {
        ListsManagerDialog(
            lists = state.lists,
            activeListId = state.activeList.id,
            onDismiss = { showListsDialog = false },
            onSelectList = { id ->
                viewModel.selectList(id)
                showListsDialog = false
            },
            onOpenCategoriesForList = { id ->
                viewModel.selectList(id)
                showListsDialog = false
                viewModel.navigateTo(AppDestination.STORE_ROUTE)
            },
            onCreateList = { name, icon, categorizationEnabled, useDefaultCategories ->
                viewModel.createList(name, icon, categorizationEnabled, useDefaultCategories)
                showListsDialog = false
            },
            onUpdateList = { id, name, icon, categorizationEnabled, useDefaultCategories ->
                viewModel.updateList(id, name, icon, categorizationEnabled, useDefaultCategories)
            },
            onToggleCategorization = { id, enabled ->
                viewModel.setListCategorizationEnabled(id, enabled)
            },
            onDeleteList = { id ->
                viewModel.deleteList(id)
            },
        )
    }

    // Live-Sync Share / Join Dialog
    if (showLiveSyncDialog) {
        LiveSyncDialog(
            activeList = state.activeList,
            syncStatus = state.activeListSyncStatus,
            isOwner = state.isActiveListSyncOwner,
            isBusy = state.isLiveSyncBusy,
            onDismiss = { showLiveSyncDialog = false },
            onShareViaMessenger = {
                viewModel.shareActiveListLive { shareMessage ->
                    onShareText(shareMessage)
                }
            },
            onCopyCodeSuccess = {
                viewModel.showSnackbar("Einladungscode kopiert")
            },
            onJoinFromInput = { raw ->
                viewModel.joinSharedListFromInput(raw) {
                    showLiveSyncDialog = false
                }
            },
            onStopOrLeave = { deleteRoomIfOwner ->
                viewModel.stopOrLeaveActiveListSync(deleteRoomIfOwner)
                showLiveSyncDialog = false
            },
        )
    }

    // Edit Item Modal (with optional Move to Another List & Per-List Categories)
    state.editingItem?.let { item ->
        EditItemDialog(
            item = item,
            categoriesByList = state.orderedCategoriesByList,
            customCategoriesByList = state.customCategoriesByList,
            fallbackCategories = state.orderedCategories,
            lists = state.lists.map { it.list },
            learnedByList = state.learnedByList,
            openItemsByList = state.openItemsByList,
            categorizationEnabled = state.activeList.categorizationEnabled,
            onDismiss = viewModel::closeEditItem,
            onDelete = { viewModel.deleteItem(item.id) },
            onSave = { name, note, catId, targetListId, resetLearned ->
                viewModel.saveEditItem(item.id, name, note, catId, targetListId, resetLearned)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ListsManagerDialog(
    lists: List<ShoppingListUi>,
    activeListId: String,
    onDismiss: () -> Unit,
    onSelectList: (String) -> Unit,
    onOpenCategoriesForList: (String) -> Unit,
    onCreateList: (String, String, Boolean, Boolean) -> Unit,
    onUpdateList: (String, String, String, Boolean, Boolean) -> Unit,
    onToggleCategorization: (String, Boolean) -> Unit,
    onDeleteList: (String) -> Unit,
) {
    val dialogScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val nameFocusRequester = remember { FocusRequester() }
    var editingList by remember { mutableStateOf<ShoppingList?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var iconInput by remember { mutableStateOf("🛒") }
    var categorizationInput by remember { mutableStateOf(true) }
    var useDefaultsInput by remember { mutableStateOf(true) }
    var pendingDelete by remember { mutableStateOf<ShoppingList?>(null) }

    fun resetListForm() {
        editingList = null
        nameInput = ""
        iconInput = "🛒"
        categorizationInput = true
        useDefaultsInput = true
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun submitListForm() {
        val trimmed = nameInput.trim()
        if (trimmed.isEmpty()) return
        val target = editingList
        if (target == null) {
            onCreateList(trimmed, iconInput, categorizationInput, useDefaultsInput)
        } else {
            onUpdateList(target.id, trimmed, iconInput, categorizationInput, useDefaultsInput)
            resetListForm()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einkaufslisten") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(dialogScrollState),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                lists.forEach { entry ->
                    val isSelected = entry.list.id == activeListId
                    val isBeingEdited = editingList?.id == entry.list.id
                    Surface(
                        onClick = { onSelectList(entry.list.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isBeingEdited -> BrandAmber.copy(alpha = 0.16f)
                            isSelected -> BrandEmerald.copy(alpha = 0.16f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = when {
                            isBeingEdited -> BorderStroke(1.5.dp, BrandAmber)
                            isSelected -> BorderStroke(1.5.dp, BrandEmerald)
                            else -> null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = entry.list.icon, fontSize = 20.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.list.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val countText = if (entry.openCount == 1) {
                                        "1 offener Artikel"
                                    } else {
                                        "${entry.openCount} offene Artikel"
                                    }
                                    val metaParts = buildList {
                                        add(countText)
                                        if (entry.list.isShared) add("🟢 Live")
                                        when {
                                            !entry.list.categorizationEnabled -> add("Flach")
                                            !entry.list.useDefaultCategories -> add("Eigene Kategorien")
                                        }
                                    }
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenCategoriesForList(entry.list.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Category,
                                        contentDescription = "Kategorien dieser Liste anpassen",
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingList = entry.list
                                        nameInput = entry.list.name
                                        iconInput = entry.list.icon
                                        categorizationInput = entry.list.categorizationEnabled
                                        useDefaultsInput = entry.list.useDefaultCategories
                                        scope.launch {
                                            dialogScrollState.animateScrollTo(dialogScrollState.maxValue)
                                            nameFocusRequester.requestFocus()
                                            keyboardController?.show()
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Bearbeiten", modifier = Modifier.size(17.dp))
                                }
                                if (lists.size > 1) {
                                    IconButton(
                                        onClick = { pendingDelete = entry.list },
                                        modifier = Modifier.size(32.dp),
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Kategorisierung",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Switch(
                                    checked = entry.list.categorizationEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleCategorization(entry.list.id, enabled)
                                        if (editingList?.id == entry.list.id) {
                                            categorizationInput = enabled
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = editingList?.let { "Bearbeite: ${it.icon} ${it.name}" } ?: "Neue Liste anlegen",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (editingList != null) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (editingList != null) {
                        TextButton(
                            onClick = ::resetListForm,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("Abbrechen")
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 40) nameInput = it },
                        placeholder = { Text("z. B. Drogerie, Baumarkt") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitListForm() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(nameFocusRequester),
                    )
                    Button(
                        onClick = ::submitListForm,
                        enabled = nameInput.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandEmerald,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = if (editingList == null) Icons.Default.Add else Icons.Default.Check,
                            contentDescription = "Speichern",
                        )
                    }
                }

                Text(
                    text = "Kategorisierung für diese Liste",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
                val selectedMode = when {
                    !categorizationInput -> 2
                    useDefaultsInput -> 0
                    else -> 1
                }
                val modeLabels = listOf("Supermarkt", "Eigene", "Ohne")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modeLabels.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedMode == idx,
                            onClick = {
                                when (idx) {
                                    0 -> {
                                        categorizationInput = true
                                        useDefaultsInput = true
                                    }
                                    1 -> {
                                        categorizationInput = true
                                        useDefaultsInput = false
                                    }
                                    else -> {
                                        categorizationInput = false
                                    }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, modeLabels.size),
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text(
                    text = when (selectedMode) {
                        0 -> "Standard-Supermarktkategorien + eigene Kategorien"
                        1 -> "Startet leer mit nur eigenen Kategorien + Sonstiges"
                        else -> "Einfache flache Liste ohne Kategorien"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LIST_ICON_CHOICES.forEach { emoji ->
                        val active = emoji == iconInput
                        Surface(
                            onClick = { iconInput = emoji },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) BrandEmerald.copy(alpha = 0.2f) else Color.Transparent,
                            border = if (active) BorderStroke(1.dp, BrandEmerald) else null,
                        ) {
                            Text(text = emoji, fontSize = 18.sp, modifier = Modifier.padding(5.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        },
    )

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Liste löschen?") },
            text = { Text("Liste „${target.name}“ und alle darin enthaltenen Artikel wirklich löschen?") },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Abbrechen") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteList(target.id)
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

@Composable
private fun LiquidBottomThumbDock(
    inCartCount: Int,
    openCount: Int,
    onOpenStoreRoute: () -> Unit,
    onCheckout: () -> Unit,
    onFocusAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val dockShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val dockBg = if (isDark) {
        Color(0xFF131D24).copy(alpha = 0.88f)
    } else {
        Color.White.copy(alpha = 0.82f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = dockShape,
                ambientColor = if (isDark) Color.Black else Color(0xFF1B3B2B).copy(alpha = 0.16f),
                spotColor = if (isDark) Color.Black else Color(0xFF1B3B2B).copy(alpha = 0.16f),
            )
            .clip(dockShape)
            .background(dockBg)
            .border(1.dp, glassBorderBrush(isDark = isDark), dockShape)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
            DockIconAction(
                icon = Icons.Outlined.LocationOn,
                label = "Kategorien",
                onClick = onOpenStoreRoute,
                modifier = Modifier.width(78.dp),
            )

            if (inCartCount > 0) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .height(48.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(99.dp),
                            ambientColor = BrandEmerald,
                            spotColor = BrandEmerald,
                        )
                        .clip(RoundedCornerShape(99.dp))
                        .background(Brush.horizontalGradient(listOf(BrandEmerald, BrandEmeraldDeep)))
                        .clickable(onClick = onCheckout),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Einkauf abschließen ($inCartCount)",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                LiquidGlassPill(
                    onClick = onFocusAdd,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                        .height(44.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = BrandEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (openCount == 0) "Neuen Artikel anlegen" else "Artikel hinzufügen",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            DockIconAction(
                icon = Icons.Outlined.Settings,
                label = "Optionen",
                onClick = onOpenSettings,
                modifier = Modifier.width(78.dp),
            )
            }
        }
    }
}

@Composable
private fun DockIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun BentoGlassCategoryCard(
    group: CategoryGroupUi,
    compact: Boolean,
    tapRowToCheck: Boolean,
    showCategoryHeader: Boolean,
    highlightedItemId: String?,
    onToggleCollapsed: () -> Unit,
    onToggleCart: (String) -> Unit,
    onEditItem: (String) -> Unit,
    onReorderItems: (List<String>) -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
) {
    val catColor = parseHexColor(group.category.colorHex)
    val haptics = LocalHapticFeedback.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (group.isCollapsed) -90f else 0f,
        label = "chevron",
    )

    val uncheckedSource = remember(group.items) { group.items.filter { !it.inCart } }
    val checkedSource = remember(group.items) { group.items.filter { it.inCart } }

    var localUnchecked by remember(group.category.id) { mutableStateOf(uncheckedSource) }
    val reorderState = rememberInstantReorderState(group.category.id)

    LaunchedEffect(uncheckedSource, reorderState.draggingId) {
        if (reorderState.draggingId == null) {
            localUnchecked = uncheckedSource
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onDraggingChanged(false)
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        accentTint = catColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Category Header (omitted in flat list mode)
            if (showCategoryHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleCollapsed)
                        .padding(
                            start = 16.dp,
                            end = 14.dp,
                            top = if (compact) 10.dp else 13.dp,
                            bottom = if (compact) 6.dp else 8.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 4.dp, height = 18.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(catColor),
                        )
                        Text(
                            text = group.category.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val badge = if (group.inCartCount > 0) {
                            "${group.inCartCount}/${group.items.size}"
                        } else {
                            "${group.items.size}"
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = catColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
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
            }

            AnimatedVisibility(visible = !showCategoryHeader || !group.isCollapsed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = if (showCategoryHeader) 0.dp else 8.dp,
                            bottom = 10.dp,
                        ),
                ) {
                    // Stationary reorder container for unchecked items
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .instantReorderColumn(
                                state = reorderState,
                                onDragStart = { itemId ->
                                    reorderState.draggingId = itemId
                                    reorderState.dragOffsetY = 0f
                                    onDraggingChanged(true)
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDragDelta = { itemId, delta ->
                                    if (reorderState.draggingId != itemId) return@instantReorderColumn
                                    reorderState.dragOffsetY += delta
                                    val curIdx = localUnchecked.indexOfFirst { it.id == itemId }
                                    if (curIdx < 0) return@instantReorderColumn

                                    if (reorderState.dragOffsetY > 0f && curIdx < localUnchecked.lastIndex) {
                                        val nextId = localUnchecked[curIdx + 1].id
                                        val step = reorderState.rowHeights[nextId] ?: 140f
                                        if (reorderState.dragOffsetY > step * 0.5f) {
                                            val mutable = localUnchecked.toMutableList()
                                            val moved = mutable.removeAt(curIdx)
                                            mutable.add(curIdx + 1, moved)
                                            localUnchecked = mutable
                                            reorderState.dragOffsetY -= step
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    } else if (reorderState.dragOffsetY < 0f && curIdx > 0) {
                                        val prevId = localUnchecked[curIdx - 1].id
                                        val step = reorderState.rowHeights[prevId] ?: 140f
                                        if (-reorderState.dragOffsetY > step * 0.5f) {
                                            val mutable = localUnchecked.toMutableList()
                                            val moved = mutable.removeAt(curIdx)
                                            mutable.add(curIdx - 1, moved)
                                            localUnchecked = mutable
                                            reorderState.dragOffsetY += step
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onDragEnd = { itemId ->
                                    if (reorderState.draggingId == itemId) {
                                        val finalIds = localUnchecked.map { it.id }
                                        reorderState.draggingId = null
                                        reorderState.dragOffsetY = 0f
                                        onDraggingChanged(false)
                                        onReorderItems(finalIds)
                                    }
                                },
                            ),
                    ) {
                        localUnchecked.forEachIndexed { idx, item ->
                            key(item.id) {
                                val isDragging = reorderState.draggingId == item.id
                                BentoProductRow(
                                    item = item,
                                    categoryIcon = group.category.icon,
                                    catColor = catColor,
                                    compact = compact,
                                    tapRowToCheck = tapRowToCheck,
                                    isHighlighted = item.id == highlightedItemId,
                                    showTopDivider = idx > 0 && !isDragging,
                                    isDragging = isDragging,
                                    dragOffsetY = if (isDragging) reorderState.dragOffsetY else 0f,
                                    showDragHandle = localUnchecked.size > 1,
                                    reorderState = reorderState,
                                    onMeasuredHeight = { h ->
                                        if (reorderState.draggingId == null) {
                                            reorderState.rowHeights[item.id] = h
                                        }
                                    },
                                    onToggleCart = { onToggleCart(item.id) },
                                    onEdit = { onEditItem(item.id) },
                                )
                            }
                        }
                    }

                    checkedSource.forEachIndexed { idx, item ->
                        key(item.id) {
                            BentoProductRow(
                                item = item,
                                categoryIcon = group.category.icon,
                                catColor = catColor,
                                compact = compact,
                                tapRowToCheck = tapRowToCheck,
                                isHighlighted = item.id == highlightedItemId,
                                showTopDivider = idx > 0 || localUnchecked.isNotEmpty(),
                                isDragging = false,
                                dragOffsetY = 0f,
                                showDragHandle = false,
                                reorderState = null,
                                onMeasuredHeight = {},
                                onToggleCart = { onToggleCart(item.id) },
                                onEdit = { onEditItem(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoProductRow(
    item: ShoppingItem,
    categoryIcon: String,
    catColor: Color,
    compact: Boolean,
    tapRowToCheck: Boolean,
    isHighlighted: Boolean,
    showTopDivider: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    showDragHandle: Boolean,
    reorderState: InstantReorderState?,
    onMeasuredHeight: (Float) -> Unit,
    onToggleCart: () -> Unit,
    onEdit: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val parsed = remember(item.summary) { ItemClassifier.parseQuantity(item.summary) }
    val productIcon = remember(item.summary, categoryIcon) {
        ProductIconResolver.resolveIcon(item.summary, categoryIcon)
    }
    val flashBg by animateColorAsState(
        targetValue = if (isHighlighted) BrandEmerald.copy(alpha = 0.22f) else Color.Transparent,
        label = "flash",
    )
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.02f else 1f,
        label = "drag_scale",
    )
    val rowShape = RoundedCornerShape(16.dp)
    val dragFill = glassFillBrush(isDark = isDark, tint = catColor, elevated = true)
    val dragBorder = glassBorderBrush(isDark = isDark, accentTint = catColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .onGloballyPositioned { coords ->
                if (!isDragging && coords.size.height > 0) {
                    onMeasuredHeight(coords.size.height.toFloat())
                }
            }
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = dragScale
                scaleY = dragScale
            },
    ) {
        if (showTopDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.26f),
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        // Single stable Row container (never swaps branches on isDragging)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isDragging) {
                        Modifier
                            .shadow(12.dp, rowShape)
                            .clip(rowShape)
                            .background(dragFill)
                            .border(1.dp, dragBorder, rowShape)
                    } else {
                        Modifier
                            .clip(rowShape)
                            .background(flashBg)
                    }
                )
                .clickable(enabled = tapRowToCheck && !isDragging, onClick = onToggleCart)
                .alpha(if (item.inCart) 0.56f else 1f)
                .padding(horizontal = 6.dp, vertical = if (compact) 6.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isDragging, onClick = onToggleCart),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .clip(CircleShape)
                        .background(if (item.inCart) BrandEmerald else Color.Transparent)
                        .border(
                            width = 2.dp,
                            color = if (item.inCart) {
                                BrandEmerald
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            },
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

            Spacer(Modifier.width(4.dp))

            ProductIconTile(
                icon = productIcon,
                accentColor = catColor,
                size = if (compact) 34.dp else 38.dp,
            )

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = parsed.name.ifEmpty { item.summary },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.inCart) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (parsed.quantity.isNotEmpty()) {
                        LiquidGlassPill {
                            Text(
                                text = parsed.quantity,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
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

            IconButton(
                onClick = onEdit,
                enabled = !isDragging,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Bearbeiten",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }

            if (showDragHandle && reorderState != null) {
                InstantDragGrip(
                    itemId = item.id,
                    isDragging = isDragging,
                    reorderState = reorderState,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditItemDialog(
    item: ShoppingItem,
    categoriesByList: Map<String, List<CategoryInfo>>,
    customCategoriesByList: Map<String, List<CustomCategory>>,
    fallbackCategories: List<CategoryInfo>,
    lists: List<ShoppingList>,
    learnedByList: Map<String, Map<String, String>>,
    openItemsByList: Map<String, List<ShoppingItem>>,
    categorizationEnabled: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (String, String, String, String?, Boolean) -> Unit,
) {
    var name by remember(item.id) { mutableStateOf(item.summary) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var selectedListId by remember(item.id) { mutableStateOf(item.listId) }
    var resetLearned by remember(item.id) { mutableStateOf(false) }
    var catDropdownExpanded by remember { mutableStateOf(false) }
    var listDropdownExpanded by remember { mutableStateOf(false) }

    val selectedList = lists.firstOrNull { it.id == selectedListId } ?: lists.firstOrNull()
    val effectiveListId = selectedList?.id ?: item.listId
    val categories = categoriesByList[effectiveListId]?.takeIf { it.isNotEmpty() } ?: fallbackCategories
    val customCategories = customCategoriesByList[effectiveListId].orEmpty()
    val learned = learnedByList[effectiveListId].orEmpty()
    val useDefaults = selectedList?.useDefaultCategories ?: true
    val orderedIds = remember(categories) { categories.map { it.id } }

    fun resolveForSelectedList(summaryText: String, includeLearned: Boolean): String =
        ItemClassifier.resolveCategory(
            summary = summaryText,
            learned = if (includeLearned) learned else emptyMap(),
            orderedCategories = orderedIds,
            useDefaultCategories = useDefaults,
            customCategories = customCategories,
        )

    var selectedCatId by remember(item.id) {
        mutableStateOf(
            ItemClassifier.resolveItemCategory(
                summary = item.summary,
                explicitCategoryId = item.categoryId,
                learned = learned,
                orderedCategories = orderedIds,
                useDefaultCategories = useDefaults,
                customCategories = customCategories,
            )
        )
    }

    LaunchedEffect(effectiveListId, orderedIds) {
        if (selectedCatId !in orderedIds) {
            selectedCatId = resolveForSelectedList(name, includeLearned = !resetLearned)
        }
    }

    val itemKey = remember(name) { ItemClassifier.normalizeKey(name) }
    val autoCatForName = remember(name, orderedIds, useDefaults, customCategories) {
        resolveForSelectedList(name, includeLearned = false)
    }
    val hadLearned = remember(itemKey, learned, item.categoryId, autoCatForName) {
        learned.containsKey(itemKey) || (!item.categoryId.isNullOrBlank() && item.categoryId != autoCatForName)
    }

    val selectedCat = categories.firstOrNull { it.id == selectedCatId }
        ?: categories.firstOrNull { it.id == FALLBACK_CATEGORY }
        ?: categories.first()

    val showCategoryControls = selectedList?.categorizationEnabled ?: categorizationEnabled

    val targetOpenItems = openItemsByList[effectiveListId].orEmpty()
    val occupiedCategoryIds = remember(targetOpenItems, item.id, itemKey, showCategoryControls, learned, orderedIds, useDefaults, customCategories) {
        if (itemKey.isEmpty() || !showCategoryControls) {
            emptySet()
        } else {
            targetOpenItems
                .filter { other -> other.id != item.id && ItemClassifier.normalizeKey(other.summary) == itemKey }
                .map { other ->
                    ItemClassifier.resolveItemCategory(
                        summary = other.summary,
                        explicitCategoryId = other.categoryId,
                        learned = learned,
                        orderedCategories = orderedIds,
                        useDefaultCategories = useDefaults,
                        customCategories = customCategories,
                    )
                }
                .toSet()
        }
    }

    val hasDuplicateCollision = remember(targetOpenItems, item.id, itemKey, showCategoryControls, selectedCat.id, occupiedCategoryIds) {
        if (itemKey.isEmpty()) {
            false
        } else if (showCategoryControls) {
            selectedCat.id in occupiedCategoryIds
        } else {
            targetOpenItems.any { other ->
                other.id != item.id && ItemClassifier.normalizeKey(other.summary) == itemKey
            }
        }
    }

    val previewIcon = remember(name, selectedCat.icon, selectedList?.icon, showCategoryControls) {
        val fallbackIcon = if (showCategoryControls) selectedCat.icon else (selectedList?.icon ?: "🛒")
        ProductIconResolver.resolveIcon(name, fallbackIcon)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProductIconTile(
                    icon = previewIcon,
                    accentColor = if (showCategoryControls) parseHexColor(selectedCat.colorHex) else BrandEmerald,
                    size = 38.dp,
                )
                Text("Artikel bearbeiten")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Artikel (mit optionaler Menge)") },
                    singleLine = true,
                    isError = hasDuplicateCollision,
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
                if (showCategoryControls) {
                    ExposedDropdownMenuBox(
                        expanded = catDropdownExpanded,
                        onExpandedChange = { catDropdownExpanded = !catDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = "${selectedCat.icon} ${selectedCat.name}",
                            onValueChange = {},
                            readOnly = true,
                            isError = hasDuplicateCollision,
                            label = { Text("Kategorie") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = catDropdownExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = catDropdownExpanded,
                            onDismissRequest = { catDropdownExpanded = false },
                        ) {
                            categories.forEach { cat ->
                                val occupied = cat.id in occupiedCategoryIds
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (occupied) {
                                                "✓ ${cat.icon} ${cat.name} (bereits enthalten)"
                                            } else {
                                                "${cat.icon} ${cat.name}"
                                            },
                                        )
                                    },
                                    onClick = {
                                        selectedCatId = cat.id
                                        resetLearned = false
                                        catDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                if (hasDuplicateCollision) {
                    Text(
                        text = if (showCategoryControls) {
                            "Dieser Artikel steht bereits in „${selectedCat.name}“. Wähle eine andere Kategorie."
                        } else {
                            "Dieser Artikel steht bereits auf der ausgewählten Liste."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (lists.size > 1 && selectedList != null) {
                    ExposedDropdownMenuBox(
                        expanded = listDropdownExpanded,
                        onExpandedChange = { listDropdownExpanded = !listDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = "${selectedList.icon} ${selectedList.name}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Liste") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = listDropdownExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = listDropdownExpanded,
                            onDismissRequest = { listDropdownExpanded = false },
                        ) {
                            lists.forEach { list ->
                                DropdownMenuItem(
                                    text = { Text("${list.icon} ${list.name}") },
                                    onClick = {
                                        if (selectedListId != list.id) {
                                            selectedListId = list.id
                                            val targetCats = categoriesByList[list.id].orEmpty()
                                            val targetIds = targetCats.map { it.id }
                                            val targetLearned = learnedByList[list.id].orEmpty()
                                            val targetCustoms = customCategoriesByList[list.id].orEmpty()
                                            selectedCatId = ItemClassifier.resolveCategory(
                                                summary = name,
                                                learned = targetLearned,
                                                orderedCategories = targetIds,
                                                useDefaultCategories = list.useDefaultCategories,
                                                customCategories = targetCustoms,
                                            )
                                            resetLearned = false
                                        }
                                        listDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                if (showCategoryControls && hadLearned && !resetLearned) {
                    TextButton(
                        onClick = {
                            resetLearned = true
                            selectedCatId = resolveForSelectedList(name, includeLearned = false)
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
                enabled = name.isNotBlank() && !hasDuplicateCollision,
                onClick = {
                    if (name.isNotBlank() && !hasDuplicateCollision) {
                        onSave(name.trim(), note.trim(), selectedCatId, selectedListId, resetLearned)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmerald,
                    contentColor = Color.White,
                ),
            ) {
                Text("Speichern")
            }
        },
    )
}
