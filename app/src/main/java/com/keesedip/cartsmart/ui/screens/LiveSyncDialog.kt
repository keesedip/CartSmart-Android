package com.keesedip.cartsmart.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keesedip.cartsmart.data.sync.RoomSyncStatus
import com.keesedip.cartsmart.domain.model.ShoppingList
import com.keesedip.cartsmart.domain.sync.LiveSyncInvite
import com.keesedip.cartsmart.domain.sync.LiveSyncInviteCodec
import com.keesedip.cartsmart.ui.theme.BrandAmber
import com.keesedip.cartsmart.ui.theme.BrandEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSyncDialog(
    activeList: ShoppingList,
    syncStatus: RoomSyncStatus?,
    isOwner: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onShareViaMessenger: () -> Unit,
    onCopyCodeSuccess: () -> Unit,
    onJoinFromInput: (String) -> Unit,
    onStopOrLeave: (deleteRoomIfOwner: Boolean) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var joinInput by remember { mutableStateOf("") }
    var confirmStop by remember { mutableStateOf(false) }
    var codeCopiedFeedback by remember { mutableStateOf(false) }
    var emptyClipboardHint by remember { mutableStateOf(false) }

    val parsedJoin = remember(joinInput) { LiveSyncInviteCodec.parse(joinInput) }
    val currentInvite = remember(activeList.syncRoomId, activeList.syncSecret) {
        if (activeList.isShared) {
            LiveSyncInvite(activeList.syncRoomId!!, activeList.syncSecret!!)
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = null,
                    tint = BrandEmerald,
                )
                Text(
                    text = "Gemeinsam einkaufen",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val tabs = listOf("Teilen", "Beitreten")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = {
                                selectedTab = idx
                                emptyClipboardHint = false
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        ) {
                            Text(label)
                        }
                    }
                }

                if (selectedTab == 0) {
                    if (currentInvite != null) {
                        val memberCount = syncStatus?.memberCount ?: 1
                        val statusColor = when {
                            syncStatus?.errorMessage != null -> MaterialTheme.colorScheme.error
                            syncStatus?.isFromCache == true || syncStatus?.hasPendingWrites == true -> BrandAmber
                            else -> BrandEmerald
                        }
                        val statusLabel = when {
                            syncStatus?.errorMessage != null -> "Sync-Hinweis: ${syncStatus.errorMessage}"
                            syncStatus?.hasPendingWrites == true -> "Offline-Puffer aktiv · $memberCount Geräte"
                            syncStatus?.isFromCache == true -> "Offline (synchronisiert bei Netz) · $memberCount Geräte"
                            memberCount == 1 -> "Live-Sync aktiv · Warte auf Partner"
                            else -> "Live-Sync aktiv · $memberCount Geräte verbunden"
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        Text(
                            text = "Einladungscode für „${activeList.name}“:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = currentInvite.code,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(currentInvite.code))
                                        codeCopiedFeedback = true
                                        onCopyCodeSuccess()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Code kopieren",
                                        tint = if (codeCopiedFeedback) BrandEmerald else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        if (codeCopiedFeedback) {
                            Text(
                                text = "✓ Einladungscode in Zwischenablage kopiert",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandEmerald,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Button(
                            onClick = onShareViaMessenger,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandEmerald,
                                contentColor = Color.White,
                            ),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Per Messenger teilen")
                            }
                        }

                        TextButton(
                            onClick = { confirmStop = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isOwner) "Live-Sync beenden" else "Geteilte Liste verlassen")
                        }
                    } else {
                        Text(
                            text = "Teile „${activeList.name}“ per WhatsApp, Signal oder Telegram. " +
                                "Änderungen und Abhaken werden in Echtzeit synchronisiert — ganz ohne Konto " +
                                "und mit Offline-Puffer bei Funklöchern im Supermarkt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onShareViaMessenger,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandEmerald,
                                contentColor = Color.White,
                            ),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Verbinde…")
                            } else {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Live-Sync starten & teilen")
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Füge den Einladungscode oder einfach die komplette WhatsApp-/Signal-Nachricht ein:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = {
                            joinInput = it
                            emptyClipboardHint = false
                        },
                        placeholder = { Text("CS-… oder gesamte Einladung") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                joinInput = pasted
                                emptyClipboardHint = false
                            } else {
                                emptyClipboardHint = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Aus Zwischenablage einfügen")
                    }

                    if (emptyClipboardHint) {
                        Text(
                            text = "Die Zwischenablage enthält aktuell keinen Text.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (joinInput.isNotBlank()) {
                        Text(
                            text = if (parsedJoin != null) {
                                "✓ Einladung erkannt (Raum ${parsedJoin.roomId})"
                            } else {
                                "Kein gültiger CartSmart-Code erkannt"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (parsedJoin != null) BrandEmerald else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Spacer(Modifier.height(2.dp))

                    Button(
                        onClick = { onJoinFromInput(joinInput) },
                        enabled = parsedJoin != null && !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandEmerald,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Trete bei…")
                        } else {
                            Text("Geteilter Liste beitreten")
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

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text(if (isOwner) "Live-Sync beenden?" else "Geteilte Liste verlassen?") },
            text = {
                Text(
                    if (isOwner) {
                        "Alle Artikel bleiben lokal auf deinem Gerät erhalten. Der gemeinsame Sync-Raum wird für alle Teilnehmer geschlossen."
                    } else {
                        "Die Synchronisation für „${activeList.name}“ wird getrennt. Alle bisherigen Artikel bleiben als lokale Liste erhalten."
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = false }) { Text("Abbrechen") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmStop = false
                        onStopOrLeave(isOwner)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(if (isOwner) "Beenden" else "Verlassen")
                }
            },
        )
    }
}
