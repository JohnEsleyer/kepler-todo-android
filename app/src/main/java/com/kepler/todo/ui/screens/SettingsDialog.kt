@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kepler.todo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kepler.todo.data.DeviceInfo
import com.kepler.todo.data.IncomingPhase
import com.kepler.todo.data.IncomingTransferState
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.OutgoingState
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.components.SectionLabel
import com.kepler.todo.sync.LanSyncService

fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1_048_576L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576.0)
}

@Composable
private fun DialogCard(
    onDismiss: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { onDismiss?.invoke() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = onDismiss != null,
            dismissOnBackPress = onDismiss != null,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = SurfaceDrawer,
            border = BorderStroke(1.dp, Color(0xFF334155)),
            shadowElevation = 24.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun DialogHeader(
    title: String,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    closeEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndigoAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.padding(top = 1.dp))
            }
        }
        if (onClose != null) {
            IconButton(onClick = onClose, enabled = closeEnabled) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = if (closeEnabled) Color(0xFF94A3B8) else Color(0xFF334155),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B)))
}

@Composable
private fun SettingsSection(title: String, icon: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column {
        Row(
            modifier = Modifier.padding(bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(6.dp))
            }
            SectionLabel(title)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceField)
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) { content() }
    }
}

/** Settings: workspace rename, LAN transfer entry point, and local data tools. */
@Composable
fun SettingsDialog(
    workspaceName: String,
    dbPath: String,
    taskCount: Int,
    projectCount: Int,
    localInfo: DeviceInfo?,
    onDismiss: () -> Unit,
    onSaveWorkspaceName: (String) -> Unit,
    onOpenTransfer: () -> Unit,
    onCopyJson: () -> Unit,
    onResetDemo: () -> Unit,
) {
    var name by remember(workspaceName) { mutableStateOf(workspaceName) }
    var saved by remember { mutableStateOf(false) }
    val trimmed = name.trim()
    val dirty = trimmed.isNotBlank() && trimmed != workspaceName

    LaunchedEffect(saved) {
        if (saved) {
            kotlinx.coroutines.delay(1600)
            saved = false
        }
    }

    DialogCard(onDismiss = onDismiss) {
        DialogHeader(
            title = "Settings",
            subtitle = "Workspace, LAN transfer, and local data",
            icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(17.dp)) },
            onClose = onDismiss,
        )
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SettingsSection("Workspace") {
                Text("Workspace Name", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; saved = false },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Kepler-Main", color = Color(0xFF64748B), fontSize = 12.sp) },
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (dirty) {
                                onSaveWorkspaceName(trimmed)
                                saved = true
                            }
                        }),
                        colors = darkFieldColors(),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            if (dirty) {
                                onSaveWorkspaceName(trimmed)
                                saved = true
                            }
                        },
                        enabled = dirty,
                        shape = RoundedCornerShape(12.dp),
                        color = if (saved) Color(0xFF059669) else IndigoAccent.copy(alpha = if (dirty) 1f else 0.4f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (saved) Icons.Filled.Check else Icons.Filled.Save,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(if (saved) "Saved" else "Save", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text(
                    "LAN transfer only succeeds between devices that share the same workspace name.",
                    color = Color(0xFF64748B),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            SettingsSection("LAN Transfer", icon = { Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(12.dp)) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoTile("Discovery (UDP)", LanSyncService.UDP_PORT.toString(), Modifier.weight(1f))
                    InfoTile("Transfer (HTTP)", LanSyncService.HTTP_PORT.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF030712))
                        .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("This device", color = Color(0xFF64748B), fontSize = 11.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = localInfo?.let { info ->
                            val ready = info.address.isNotBlank()
                            "${if (ready) "Ready on ${info.address}:${info.port}" else "Waiting for network"} · ${info.name}"
                        } ?: "Unavailable",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = onOpenTransfer,
                    shape = RoundedCornerShape(12.dp),
                    color = IndigoAccent.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, IndigoAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Color(0xFFC7D2FE), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Open LAN Transfer", color = Color(0xFFC7D2FE), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            SettingsSection("Local Data") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Projects / Tasks", color = Color(0xFF64748B), fontSize = 11.sp)
                    Text("$projectCount / $taskCount", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF030712))
                        .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text("SQLITE DATABASE", color = Color(0xFF64748B), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(
                        dbPath.ifBlank { "—" },
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = onCopyJson,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = Color(0xFFE2E8F0), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy JSON Backup", color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        onClick = onResetDemo,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.3f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore Demo Data", color = Color(0xFFFDE68A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Text(
                "Kepler Todo for Android stores the same SQLite schema as the desktop app. LAN transfer replaces your local database atomically after you approve it.",
                color = Color(0xFF64748B),
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun InfoTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF030712))
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, color = Color(0xFF64748B), fontSize = 11.sp)
        Text(value, color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}

/** LAN transfer: discover nearby Kepler Todo devices and push a SQLite snapshot. */
@Composable
fun DeviceTransferDialog(
    localInfo: DeviceInfo?,
    workspaceName: String,
    discovered: List<DeviceInfo>,
    discovering: Boolean,
    outgoing: OutgoingState?,
    onDiscover: () -> Unit,
    onTransfer: (DeviceInfo) -> Unit,
    onTransferAddress: (String, Int) -> Unit,
    onCancelOutgoing: () -> Unit,
    onDismiss: () -> Unit,
) {
    val transferring = outgoing?.running == true
    var manualAddress by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { onDiscover() }

    DialogCard(onDismiss = if (transferring) null else onDismiss) {
        DialogHeader(
            title = "LAN Transfer",
            subtitle = "Direct device-to-device SQLite sync (ports ${LanSyncService.UDP_PORT} / ${LanSyncService.HTTP_PORT})",
            icon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(17.dp)) },
            onClose = onDismiss,
            closeEnabled = !transferring,
        )
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Local device
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(IndigoAccent.copy(alpha = 0.06f))
                    .border(1.dp, IndigoAccent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Smartphone, contentDescription = null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(localInfo?.name ?: "This Device", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(localInfo?.platform.orEmpty(), color = Color(0xFF64748B), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("WORKSPACE", color = Color(0xFF64748B), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Text(workspaceName, color = Color(0xFFA5B4FC), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Connect by IP", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = manualAddress,
                        onValueChange = { manualAddress = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !transferring,
                        placeholder = { Text("192.168.1.20", color = Color(0xFF64748B), fontSize = 12.sp) },
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        shape = RoundedCornerShape(12.dp),
                        colors = darkFieldColors(),
                    )
                    Surface(
                        onClick = { onTransferAddress(manualAddress.trim(), LanSyncService.HTTP_PORT) },
                        enabled = manualAddress.isNotBlank() && !transferring,
                        shape = RoundedCornerShape(12.dp),
                        color = IndigoAccent,
                    ) { Text("Connect", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) }
                }
            }

            // Nearby devices
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Nearby Devices", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Surface(
                        onClick = onDiscover,
                        enabled = !discovering && !transferring,
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (discovering) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = Color(0xFFC7D2FE))
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(13.dp))
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(if (discovering) "Scanning..." else "Scan", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                if (discovered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, BorderSlate, RoundedCornerShape(16.dp))
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(24.dp))
                        Text(
                            if (discovering) "Looking for Kepler Todo devices..." else "No nearby Kepler Todo devices found",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            "Make sure both devices are on the same Wi-Fi and open.",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discovered.forEach { device ->
                            val mismatch = device.workspaceName.trim() != workspaceName.trim()
                            Surface(
                                onClick = { if (!mismatch && !transferring) onTransfer(device) },
                                enabled = !mismatch && !transferring,
                                shape = RoundedCornerShape(14.dp),
                                color = SurfaceField,
                                border = BorderStroke(1.dp, if (mismatch) Color(0xFFF43F5E).copy(alpha = 0.35f) else BorderSlate),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF1E293B)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (device.platform.startsWith("android")) Icons.Filled.Smartphone else Icons.Filled.Devices,
                                            contentDescription = null,
                                            tint = Color(0xFFCBD5E1),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(device.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${device.address.ifBlank { "unknown" }}:${device.port} · ${device.platform}",
                                            color = Color(0xFF64748B),
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            if (mismatch) "Workspace mismatch" else device.workspaceName,
                                            color = if (mismatch) Color(0xFFFB7185) else Color(0xFF34D399),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                        if (!mismatch) {
                                            Text("Tap to transfer", color = Color(0xFF64748B), fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress / result panel
            if (outgoing != null) {
                val failed = outgoing.success == false || outgoing.phase == "error"
                val done = outgoing.success == true
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            when {
                                done -> Color(0xFF10B981).copy(alpha = 0.08f)
                                failed -> Color(0xFFF43F5E).copy(alpha = 0.08f)
                                else -> SurfaceField
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                done -> Color(0xFF10B981).copy(alpha = 0.35f)
                                failed -> Color(0xFFF43F5E).copy(alpha = 0.35f)
                                else -> BorderSlate
                            },
                            RoundedCornerShape(16.dp),
                        )
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (outgoing.phase.isBlank()) "transfer" else outgoing.phase.replaceFirstChar { it.uppercase() },
                            color = if (done) Color(0xFF6EE7B7) else if (failed) Color(0xFFFDA4AF) else Color(0xFFA5B4FC),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text("${outgoing.percent.coerceIn(0, 100)}%", color = Color(0xFF94A3B8), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { outgoing.percent.coerceIn(0, 100) / 100f },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = if (done) Color(0xFF34D399) else if (failed) Color(0xFFF43F5E) else IndigoAccent,
                        trackColor = Color(0xFF1E293B),
                    )
                    if (outgoing.message.isNotBlank()) {
                        Text(
                            outgoing.message,
                            color = if (done) Color(0xFFA7F3D0) else if (failed) Color(0xFFFECDD3) else Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B)))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (outgoing?.running == true) {
                Surface(
                    onClick = onCancelOutgoing,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF4C0519).copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.4f)),
                ) {
                    Text("Cancel transfer", color = Color(0xFFFDA4AF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            } else if (outgoing != null) {
                Surface(
                    onClick = { onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Text("Close", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            } else {
                Surface(
                    onClick = onDismiss,
                    enabled = !transferring,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Text(
                        if (transferring) "Transferring..." else "Close",
                        color = if (transferring) Color(0xFF64748B) else Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** Approval + progress dialog for an incoming LAN database replacement. */
@Composable
fun IncomingTransferDialog(
    state: IncomingTransferState,
    onAccept: (String) -> Unit,
    onRefuse: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val terminal = state.phase == IncomingPhase.DONE || state.phase == IncomingPhase.REFUSED || state.phase == IncomingPhase.ERROR
    val title = when (state.phase) {
        IncomingPhase.PENDING -> "Incoming LAN Transfer"
        IncomingPhase.RECEIVING, IncomingPhase.INSTALLING -> "Syncing Database..."
        IncomingPhase.DONE -> "Transfer Complete"
        IncomingPhase.REFUSED -> "Transfer Refused"
        IncomingPhase.ERROR -> "Transfer Failed"
    }

    DialogCard(onDismiss = if (terminal) onDismiss else null) {
        DialogHeader(
            title = title,
            subtitle = "${state.senderName} · ${state.senderPlatform}",
            icon = {
                when (state.phase) {
                    IncomingPhase.DONE -> Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                    IncomingPhase.REFUSED, IncomingPhase.ERROR -> Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                    else -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFFA5B4FC))
                }
            },
        )
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceField)
                    .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IncomingInfoRow("Workspace", state.workspaceName, Color(0xFF34D399))
                IncomingInfoRow("Size", if (state.totalBytes > 0) formatBytes(state.totalBytes) else "Pending", Color(0xFFE2E8F0))
                if (state.receivedBytes > 0) {
                    IncomingInfoRow("Received", formatBytes(state.receivedBytes), Color(0xFFE2E8F0))
                }
            }

            if (state.phase == IncomingPhase.RECEIVING || state.phase == IncomingPhase.INSTALLING) {
                Column {
                    if (state.percent >= 0) {
                        LinearProgressIndicator(
                            progress = { state.percent.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = IndigoAccent,
                            trackColor = Color(0xFF1E293B),
                        )
                        Text(
                            "${state.percent}%",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(top = 4.dp).align(Alignment.End),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = IndigoAccent,
                            trackColor = Color(0xFF1E293B),
                        )
                    }
                }
            }

            Text(state.message, color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 18.sp)

            if (state.phase == IncomingPhase.PENDING) {
                Text(
                    "Accepting replaces all projects, tasks, and settings on this device with the sender's SQLite snapshot. The previous database is kept as a backup until the new one opens cleanly.",
                    color = Color(0xFFFDE68A).copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF59E0B).copy(alpha = 0.1f))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B)))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                state.phase == IncomingPhase.PENDING -> {
                    Surface(
                        onClick = { onRefuse(state.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF4C0519).copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refuse", color = Color(0xFFFDA4AF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = { onAccept(state.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = IndigoAccent,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Accept & Replace", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                terminal -> {
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Text("Close", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
                else -> {
                    Text("Please keep both devices connected...", color = Color(0xFF64748B), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun IncomingInfoRow(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp)
        Text(value, color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}

/** Small themed confirmation dialog used for destructive local actions. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DialogCard(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(message, color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Text("Cancel", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { onConfirm(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    color = if (destructive) Color(0xFFE11D48) else IndigoAccent,
                ) {
                    Text(confirmLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    }
}
