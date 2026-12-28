package com.keesedip.cartsmart.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keesedip.cartsmart.domain.classifier.DefaultCategories
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.ui.state.CartSmartUiState
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.theme.BrandEmerald
import com.keesedip.cartsmart.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreRouteScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingCategory by remember { mutableStateOf<CategoryInfo?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var iconInput by remember { mutableStateOf("🏷️") }
    var selectedColor by remember { mutableStateOf(DefaultCategories.COLOR_PALETTE.first()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CategoryInfo?>(null) }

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

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ladenweg & Kategorien", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Create / Edit Category Form
            item(key = "cat_form") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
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
                                modifier = Modifier.width(68.dp),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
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
                                shape = RoundedCornerShape(12.dp),
                                placeholder = { Text("Kategoriename") },
                            )
                            Button(
                                onClick = ::submitCategory,
                                shape = RoundedCornerShape(12.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DefaultCategories.ICON_CHOICES.forEach { emoji ->
                                val selected = emoji == iconInput
                                Surface(
                                    onClick = { iconInput = emoji },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) {
                                        BrandEmerald.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.5.dp, BrandEmerald)
                                    } else {
                                        null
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
                Text(
                    text = "LADENWEG (REIHENFOLGE IM SUPERMARKT)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
            }

            itemsIndexed(
                items = state.orderedCategories,
                key = { _, cat -> cat.id },
            ) { index, cat ->
                val catColor = parseHexColor(cat.colorHex)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(50.dp)
                                .background(catColor),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp),
                        )
                        Text(
                            text = "${cat.icon} ${cat.name}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.moveCategory(cat.id, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Nach oben")
                        }
                        IconButton(
                            onClick = { viewModel.moveCategory(cat.id, 1) },
                            enabled = index < state.orderedCategories.lastIndex,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Nach unten")
                        }
                        IconButton(
                            onClick = { startEdit(cat) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Bearbeiten",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (cat.id != FALLBACK_CATEGORY) {
                            IconButton(
                                onClick = { pendingDelete = cat },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Löschen",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }

            if (state.hiddenCategories.isNotEmpty()) {
                item(key = "hidden_cats") {
                    Column(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                        Text(
                            text = "GELÖSCHTE KATEGORIEN",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.hiddenCategories.forEach { cat ->
                                Surface(
                                    onClick = { viewModel.restoreCategory(cat.id) },
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "↺ ${cat.icon} ${cat.name}",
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
