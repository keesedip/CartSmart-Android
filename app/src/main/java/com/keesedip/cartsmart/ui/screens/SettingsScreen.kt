package com.keesedip.cartsmart.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.keesedip.cartsmart.BuildConfig
import com.keesedip.cartsmart.domain.model.ThemeMode
import com.keesedip.cartsmart.ui.state.CartSmartUiState
import com.keesedip.cartsmart.ui.state.CartSmartViewModel
import com.keesedip.cartsmart.ui.theme.BrandEmerald
import com.keesedip.cartsmart.ui.theme.LiquidGlassBackground
import com.keesedip.cartsmart.ui.theme.LiquidGlassCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: CartSmartUiState,
    viewModel: CartSmartViewModel,
    onBack: () -> Unit,
    onSharePlainText: () -> Unit,
    onShareBackup: () -> Unit,
    onSaveBackupFile: () -> Unit,
    onImportMerge: () -> Unit,
    onImportReplace: () -> Unit,
    onRequestNotificationPermission: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    var showAllLearned by remember { mutableStateOf(false) }
    var confirmClearLearned by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    LiquidGlassBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text("Optionen & Offline-Sync", fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "Aktive Liste: ${state.activeList.icon} ${state.activeList.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Appearance & UX (matching all HA CartSmart Visual Editor options)
                item(key = "appearance") {
                    GlassSectionCard(title = "Darstellung & Bedienung") {
                        Text(
                            text = "Design",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        val modes = listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Hell",
                            ThemeMode.DARK to "Dunkel",
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                ) {
                                    Text(label)
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(Modifier.height(8.dp))
                            SettingSwitchRow(
                                title = "Material You (Dynamische Farben)",
                                subtitle = "Übernimmt die Systemfarben deines Android-Geräts.",
                                checked = settings.dynamicColor,
                                onCheckedChange = viewModel::setDynamicColor,
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            modifier = Modifier.padding(vertical = 8.dp),
                        )

                        SettingSwitchRow(
                            title = "Fortschritts-Badge im Kopf anzeigen",
                            subtitle = "Zeigt Artikelzähler und Fortschrittsbalken oben rechts.",
                            checked = settings.showHeaderProgress,
                            onCheckedChange = viewModel::setShowHeaderProgress,
                        )
                        SettingSwitchRow(
                            title = "Ganze Zeile antippen zum Abhaken",
                            subtitle = "Erleichtert das Abhaken mit dem Daumen im Supermarkt.",
                            checked = settings.tapRowToCheck,
                            onCheckedChange = viewModel::setTapRowToCheck,
                        )
                        SettingSwitchRow(
                            title = "„Schon mal gekauft“ anzeigen",
                            subtitle = "Schnellauswahl zuletzt erledigter Artikel unter der Liste.",
                            checked = settings.showHistory,
                            onCheckedChange = viewModel::setShowHistory,
                        )
                        SettingSwitchRow(
                            title = "Kompakte Ansicht",
                            subtitle = "Reduziert Abstände für längere Einkaufslisten.",
                            checked = settings.compactMode,
                            onCheckedChange = viewModel::setCompactMode,
                        )
                        SettingSwitchRow(
                            title = "Benachrichtigungen für geteilte Listen",
                            subtitle = "Meldet neue Artikel, Einkaufsabschlüsse sowie geänderte Kategorien oder Reihenfolgen.",
                            checked = settings.sharedListNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setSharedListNotificationsEnabled(enabled)
                                if (enabled) {
                                    onRequestNotificationPermission()
                                }
                            },
                        )
                    }
                }

                // Learned Category Mappings Manager & History Cleanup
                item(key = "learned_and_history") {
                    GlassSectionCard(title = "Gelernte Zuordnungen & Verlauf") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (state.learnedEntries.isEmpty()) {
                                    "Noch keine manuellen Zuordnungen für „${state.activeList.name}“."
                                } else {
                                    "${state.learnedEntries.size} gelernte Zuordnungen in „${state.activeList.name}“"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.learnedEntries.isNotEmpty()) {
                                TextButton(
                                    onClick = { showAllLearned = !showAllLearned },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text(if (showAllLearned) "Einklappen" else "Anzeigen")
                                }
                            }
                        }

                        AnimatedVisibility(visible = showAllLearned && state.learnedEntries.isNotEmpty()) {
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                state.learnedEntries.forEachIndexed { idx, entry ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.itemKey.replaceFirstChar { it.uppercase() },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = "${entry.category.icon} ${entry.category.name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.removeLearnedKey(entry.itemKey) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Verlernen",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                TextButton(
                                    onClick = { confirmClearLearned = true },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Text("Zuordnungen von „${state.activeList.name}“ zurücksetzen")
                                }
                            }
                        }

                        if (state.recentHistory.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                            OutlinedButton(
                                onClick = { confirmClearHistory = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Verlauf von „${state.activeList.name}“ leeren (${state.recentHistory.size})")
                            }
                        }
                    }
                }

                // Offline Sync, Sharing & JSON Backup
                item(key = "offline_sync") {
                    GlassSectionCard(title = "Teilen, Offline-Sync & Backup") {
                        Text(
                            text = "Alle Daten liegen lokal auf deinem Gerät. Teile die aktuelle Liste schnell als " +
                                "Text (z. B. per Messenger) oder nutze JSON-Offline-Sync, um Listen, Ladenweg und " +
                                "gelernte Kategorien ohne Cloud zwischen Geräten zusammenzuführen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = onSharePlainText,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandEmerald,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Aktuelle Liste als Text teilen")
                        }

                        Spacer(Modifier.height(8.dp))

                        FilledTonalButton(
                            onClick = onShareBackup,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Alle Listen & Ladenweg teilen (JSON)")
                        }

                        Spacer(Modifier.height(8.dp))

                        FilledTonalButton(
                            onClick = onSaveBackupFile,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Backup als Datei speichern")
                        }

                        Spacer(Modifier.height(8.dp))

                        FilledTonalButton(
                            onClick = onImportMerge,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Offline-Sync importieren (Zusammenführen)")
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = onImportReplace,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Backup komplett wiederherstellen")
                        }
                    }
                }

                item(key = "about") {
                    GlassSectionCard(title = "Über CartSmart") {
                        Text(
                            text = "CartSmart Android v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Offline-first, werbefrei und ohne Konto-Zwang. Liquid Bento Glass Design, " +
                                "Mehrlisten-Verwaltung, optionaler Echtzeit-Live-Sync per Messenger, Spracheingabe, " +
                                "Produktsymbole, direktes Griff-Sortieren und JSON-Backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (confirmClearLearned) {
        AlertDialog(
            onDismissRequest = { confirmClearLearned = false },
            title = { Text("Gelernte Zuordnungen zurücksetzen?") },
            text = { Text("Alle manuell gelernten Artikel-Kategorien in „${state.activeList.name}“ werden entfernt. Andere Listen bleiben unverändert.") },
            dismissButton = {
                TextButton(onClick = { confirmClearLearned = false }) { Text("Abbrechen") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllLearned()
                        confirmClearLearned = false
                        showAllLearned = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Zurücksetzen")
                }
            },
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Verlauf leeren?") },
            text = { Text("Alle erledigten Einträge unter „Schon mal gekauft“ in „${state.activeList.name}“ werden entfernt.") },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Abbrechen") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearActiveListHistory()
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Leeren")
                }
            },
        )
    }
}

@Composable
private fun GlassSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
