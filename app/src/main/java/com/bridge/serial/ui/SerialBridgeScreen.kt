package com.bridge.serial.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bridge.serial.R
import com.bridge.serial.SerialBridgeApp
import com.bridge.serial.model.BridgeThemeMode
import com.bridge.serial.model.NetworkTrafficStats
import com.bridge.serial.model.NetworkTransportMode
import com.bridge.serial.model.SerialBridgeSettings
import com.bridge.serial.model.UsbDeviceSummary
import com.bridge.serial.model.WireGuardMode
import com.bridge.serial.vpn.VpnTunnelStatus
import kotlinx.coroutines.launch
import org.connecttag.serial.SerialConnectionState
import org.connecttag.serial.SerialParity
import org.connecttag.serial.SerialStopBits

private val BAUD_RATES = listOf(9600, 19200, 38400, 57600, 115200, 230400, 460800, 921600)
private val RECONNECT_INTERVALS = listOf(2, 3, 5, 10, 30)
private val CONNECT_TIMEOUTS = listOf(3, 5, 10, 15)
private val UDP_TIMEOUTS = listOf(15, 30, 60, 120)
private val BUFFER_SIZES = listOf(1024, 4096, 8192, 16384)
private val LOG_LIMITS = listOf(50, 100, 250)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SerialBridgeScreen(
    app: SerialBridgeApp,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onRequestVpnConnect: () -> Unit,
    onImportConfFile: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by app.settings.collectAsState()
    val devices by app.availableDevices.collectAsState()
    val serialState by app.serialManager.connectionState.collectAsState()
    val netStats by app.networkBridge.stats.collectAsState()
    val logs by app.networkBridge.logs.collectAsState()
    val wgState by app.vpnController.state.collectAsState()
    val savedWgText by app.vpnController.configText.collectAsState()

    val isWgFlavor = app.vpnController.isWireGuardFlavor
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        app.refreshUsbDevices()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_dashboard)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_config)) }
                )
                if (isWgFlavor) {
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_wireguard)) }
                    )
                }
                val settingsTabIndex = if (isWgFlavor) 3 else 2
                NavigationBarItem(
                    selected = selectedTab == settingsTabIndex,
                    onClick = { selectedTab = settingsTabIndex },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_settings)) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Brand Header Banner
            SerialHeroBanner(
                isRunning = netStats.isRunning,
                isWgFlavor = isWgFlavor,
                serialState = serialState,
                connectedDeviceName = app.serialManager.connectedDeviceName,
                settings = settings,
                wgStatus = wgState.status,
                onStartService = onStartService,
                onStopService = onStopService,
                onRestartService = {
                    app.startBridgeRuntime()
                    onStartService()
                }
            )

            val settingsTabIndex = if (isWgFlavor) 3 else 2
            when (selectedTab) {
                0 -> SerialDashboardTab(
                    app = app,
                    settings = settings,
                    devices = devices,
                    serialState = serialState,
                    netStats = netStats,
                    logs = logs
                )
                1 -> SerialPortAndNetworkTab(
                    app = app,
                    settings = settings,
                    isRunning = netStats.isRunning
                )
                2 -> {
                    if (isWgFlavor) {
                        SerialWireGuardTab(
                            app = app,
                            settings = settings,
                            wgStatus = wgState.status,
                            wgError = wgState.errorCode,
                            rxKb = wgState.rxKilobytes,
                            txKb = wgState.txKilobytes,
                            savedWgText = savedWgText,
                            onRequestVpnConnect = onRequestVpnConnect,
                            onImportConfFile = onImportConfFile
                        )
                    } else {
                        SerialSettingsAutomationTab(
                            app = app,
                            settings = settings,
                            isWgFlavor = false
                        )
                    }
                }
                settingsTabIndex -> SerialSettingsAutomationTab(
                    app = app,
                    settings = settings,
                    isWgFlavor = isWgFlavor
                )
            }
        }
    }
}

@Composable
private fun SerialHeroBanner(
    isRunning: Boolean,
    isWgFlavor: Boolean,
    serialState: SerialConnectionState,
    connectedDeviceName: String,
    settings: SerialBridgeSettings,
    wgStatus: VpnTunnelStatus,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onRestartService: () -> Unit
) {
    val gradientColors = if (isRunning) {
        listOf(Color(0xFF0C2D48), Color(0xFF0A2438), MaterialTheme.colorScheme.surface)
    } else {
        listOf(Color(0xFF131F36), MaterialTheme.colorScheme.surface)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRunning) SerialBrandColors.EmeraldActive.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(gradientColors))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlavorBadgePill(isWgFlavor = isWgFlavor)
                        }
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Status Pill + Endpoint Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusIndicatorPill(
                    active = isRunning,
                    text = if (isRunning) stringResource(R.string.bridge_state_active)
                    else stringResource(R.string.bridge_state_stopped)
                )
                Text(
                    text = stringResource(
                        R.string.kpi_endpoint_summary,
                        settings.transportMode.name,
                        if (settings.transportMode == NetworkTransportMode.TCP_CLIENT) settings.remotePort else settings.localPort
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = if (isRunning) onStopService else onStartService,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) SerialBrandColors.CrimsonError else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isRunning) R.string.action_stop_bridge else R.string.action_start_bridge),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (isRunning) {
                    OutlinedButton(onClick = onRestartService) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_restart_bridge), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FlavorBadgePill(isWgFlavor: Boolean) {
    val bgColor = if (isWgFlavor) SerialBrandColors.EmeraldActive.copy(alpha = 0.16f)
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val textColor = if (isWgFlavor) SerialBrandColors.EmeraldActive else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.4f))
    ) {
        Text(
            text = stringResource(if (isWgFlavor) R.string.flavor_badge_wireguard else R.string.flavor_badge_direct),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun StatusIndicatorPill(active: Boolean, text: String) {
    val dotColor = if (active) SerialBrandColors.EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(50),
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = dotColor
            )
        }
    }
}

@Composable
private fun SerialDashboardTab(
    app: SerialBridgeApp,
    settings: SerialBridgeSettings,
    devices: List<UsbDeviceSummary>,
    serialState: SerialConnectionState,
    netStats: NetworkTrafficStats,
    logs: List<String>
) {
    val scope = rememberCoroutineScope()
    val serialCounters = app.serialManager.diagnosticCounters()

    // 2x2 KPI Grid
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KpiMetricCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Cable,
            title = stringResource(R.string.kpi_serial_rx_tx),
            value = stringResource(R.string.kpi_serial_value, serialCounters.rxBytes, serialCounters.txBytes),
            accent = MaterialTheme.colorScheme.primary
        )
        KpiMetricCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Hub,
            title = stringResource(R.string.kpi_active_peers),
            value = stringResource(R.string.kpi_peers_value, netStats.activeClients),
            accent = SerialBrandColors.EmeraldActive
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KpiMetricCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.SwapHoriz,
            title = stringResource(R.string.kpi_net_rx),
            value = stringResource(R.string.kpi_bytes_packets, netStats.rxBytes, netStats.rxPackets),
            accent = SerialBrandColors.ElectricCyan
        )
        KpiMetricCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Bolt,
            title = stringResource(R.string.kpi_net_tx),
            value = stringResource(R.string.kpi_bytes_packets, netStats.txBytes, netStats.txPackets),
            accent = SerialBrandColors.AmberWarning
        )
    }

    // USB-Serial Hardware Card
    SectionCard(
        icon = Icons.Default.Usb,
        title = stringResource(R.string.section_serial_device),
        trailing = {
            OutlinedButton(onClick = { app.refreshUsbDevices() }) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.serial_scan_devices))
            }
        }
    ) {
        val serialStatusText = when (serialState) {
            SerialConnectionState.CONNECTED -> stringResource(
                R.string.serial_status_connected,
                app.serialManager.connectedDeviceName
            )
            SerialConnectionState.CONNECTING -> stringResource(R.string.serial_status_connecting)
            SerialConnectionState.RECONNECTING -> stringResource(R.string.serial_status_reconnecting)
            SerialConnectionState.ERROR -> stringResource(R.string.serial_status_error)
            SerialConnectionState.DISCONNECTED -> stringResource(R.string.serial_status_disconnected)
        }
        StatusIndicatorPill(
            active = serialState == SerialConnectionState.CONNECTED,
            text = serialStatusText
        )

        if (devices.isEmpty()) {
            Text(
                text = stringResource(R.string.serial_no_devices),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            devices.forEach { dev ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.serial_device_item,
                                    dev.name,
                                    dev.vendorId,
                                    dev.productId
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    if (dev.hasPermission) R.string.serial_permission_granted
                                    else R.string.serial_permission_needed
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dev.hasPermission) SerialBrandColors.EmeraldActive
                                else SerialBrandColors.AmberWarning
                            )
                        }
                        Button(
                            onClick = {
                                val driver = app.serialManager.getAvailableDrivers()
                                    .firstOrNull { it.device.deviceId == dev.deviceId }
                                if (driver != null) {
                                    app.serialManager.rememberSelectedDevice(driver)
                                    scope.launch {
                                        app.serialManager.open(driver, settings.toSerialPortConfig())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    // Live Diagnostics Console Card
    SectionCard(
        icon = Icons.Default.Terminal,
        title = stringResource(R.string.section_diagnostics),
        trailing = {
            OutlinedButton(onClick = { app.networkBridge.clearLogs() }) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.clear_logs))
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SerialBrandColors.TerminalBg)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            if (logs.isEmpty()) {
                Text(
                    text = stringResource(R.string.log_empty),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF64748B)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    logs.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SerialPortAndNetworkTab(
    app: SerialBridgeApp,
    settings: SerialBridgeSettings,
    isRunning: Boolean
) {
    val context = LocalContext.current
    var showSerialSheet by remember { mutableStateOf(false) }
    var showNetworkSheet by remember { mutableStateOf(false) }
    var localPortText by remember(settings.localPort) { mutableStateOf(settings.localPort.toString()) }
    var remoteHostText by remember(settings.remoteHost) { mutableStateOf(settings.remoteHost) }
    var remotePortText by remember(settings.remotePort) { mutableStateOf(settings.remotePort.toString()) }

    val parityLabel = when (settings.parity) {
        SerialParity.NONE -> stringResource(R.string.parity_none)
        SerialParity.ODD -> stringResource(R.string.parity_odd)
        SerialParity.EVEN -> stringResource(R.string.parity_even)
        else -> settings.parity.name
    }
    val stopBitsLabel = when (settings.stopBits) {
        SerialStopBits.ONE -> stringResource(R.string.stop_bits_1)
        SerialStopBits.ONE_POINT_FIVE -> stringResource(R.string.stop_bits_1_5)
        SerialStopBits.TWO -> stringResource(R.string.stop_bits_2)
    }

    SectionCard(
        icon = Icons.Default.Speed,
        title = stringResource(R.string.section_serial_device),
        trailing = {
            OutlinedButton(onClick = { showSerialSheet = true }) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_edit))
            }
        }
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.serial_baud_rate)}: ${settings.baudRate} | ${settings.dataBits} / $parityLabel / $stopBitsLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(
                        R.string.serial_summary_signals,
                        stringResource(if (settings.dtr) R.string.state_on else R.string.state_off),
                        stringResource(if (settings.rts) R.string.state_on else R.string.state_off)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val transportLabel = when (settings.transportMode) {
        NetworkTransportMode.UDP -> stringResource(R.string.transport_udp)
        NetworkTransportMode.TCP_SERVER -> stringResource(R.string.transport_tcp_server)
        NetworkTransportMode.TCP_CLIENT -> stringResource(R.string.transport_tcp_client)
    }
    val endpointSummary = when (settings.transportMode) {
        NetworkTransportMode.UDP -> ":${settings.localPort} <-> ${settings.remoteHost}:${settings.remotePort}"
        NetworkTransportMode.TCP_SERVER -> "0.0.0.0:${settings.localPort}"
        NetworkTransportMode.TCP_CLIENT -> "-> ${settings.remoteHost}:${settings.remotePort}"
    }

    SectionCard(
        icon = Icons.Default.Lan,
        title = stringResource(R.string.section_network_transport),
        trailing = {
            OutlinedButton(
                onClick = {
                    localPortText = settings.localPort.toString()
                    remoteHostText = settings.remoteHost
                    remotePortText = settings.remotePort.toString()
                    showNetworkSheet = true
                }
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_edit))
            }
        }
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = transportLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                CopyableTextRow(
                    text = endpointSummary,
                    copyValue = endpointSummary,
                    color = SerialBrandColors.EmeraldActive
                )
            }
        }
    }

    if (showSerialSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSerialSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_serial_device),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.serial_baud_rate),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BAUD_RATES.forEach { rate ->
                        FilterChip(
                            selected = settings.baudRate == rate,
                            onClick = { app.updateSettings(settings.copy(baudRate = rate)) },
                            label = { Text(rate.toString()) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                Text(
                    text = stringResource(R.string.serial_data_bits),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.dataBits == 7,
                        onClick = { app.updateSettings(settings.copy(dataBits = 7)) },
                        label = { Text(stringResource(R.string.data_bits_7)) }
                    )
                    FilterChip(
                        selected = settings.dataBits == 8,
                        onClick = { app.updateSettings(settings.copy(dataBits = 8)) },
                        label = { Text(stringResource(R.string.data_bits_8)) }
                    )
                }

                Text(
                    text = stringResource(R.string.serial_parity),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.parity == SerialParity.NONE,
                        onClick = { app.updateSettings(settings.copy(parity = SerialParity.NONE)) },
                        label = { Text(stringResource(R.string.parity_none)) }
                    )
                    FilterChip(
                        selected = settings.parity == SerialParity.ODD,
                        onClick = { app.updateSettings(settings.copy(parity = SerialParity.ODD)) },
                        label = { Text(stringResource(R.string.parity_odd)) }
                    )
                    FilterChip(
                        selected = settings.parity == SerialParity.EVEN,
                        onClick = { app.updateSettings(settings.copy(parity = SerialParity.EVEN)) },
                        label = { Text(stringResource(R.string.parity_even)) }
                    )
                }

                Text(
                    text = stringResource(R.string.serial_stop_bits),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.stopBits == SerialStopBits.ONE,
                        onClick = { app.updateSettings(settings.copy(stopBits = SerialStopBits.ONE)) },
                        label = { Text(stringResource(R.string.stop_bits_1)) }
                    )
                    FilterChip(
                        selected = settings.stopBits == SerialStopBits.ONE_POINT_FIVE,
                        onClick = { app.updateSettings(settings.copy(stopBits = SerialStopBits.ONE_POINT_FIVE)) },
                        label = { Text(stringResource(R.string.stop_bits_1_5)) }
                    )
                    FilterChip(
                        selected = settings.stopBits == SerialStopBits.TWO,
                        onClick = { app.updateSettings(settings.copy(stopBits = SerialStopBits.TWO)) },
                        label = { Text(stringResource(R.string.stop_bits_2)) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                Text(
                    text = stringResource(R.string.serial_flow_signals),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                SettingSwitchRow(
                    title = stringResource(R.string.serial_dtr),
                    checked = settings.dtr,
                    onCheckedChange = { app.updateSettings(settings.copy(dtr = it)) }
                )
                SettingSwitchRow(
                    title = stringResource(R.string.serial_rts),
                    checked = settings.rts,
                    onCheckedChange = { app.updateSettings(settings.copy(rts = it)) }
                )

                Button(
                    onClick = {
                        if (isRunning) {
                            app.startBridgeRuntime()
                        }
                        showSerialSheet = false
                        Toast.makeText(context, context.getString(R.string.msg_settings_saved), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save_settings), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showNetworkSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNetworkSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_network_transport),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.transportMode == NetworkTransportMode.UDP,
                        onClick = { app.updateSettings(settings.copy(transportMode = NetworkTransportMode.UDP)) },
                        label = { Text(stringResource(R.string.transport_udp)) }
                    )
                    FilterChip(
                        selected = settings.transportMode == NetworkTransportMode.TCP_SERVER,
                        onClick = { app.updateSettings(settings.copy(transportMode = NetworkTransportMode.TCP_SERVER)) },
                        label = { Text(stringResource(R.string.transport_tcp_server)) }
                    )
                    FilterChip(
                        selected = settings.transportMode == NetworkTransportMode.TCP_CLIENT,
                        onClick = { app.updateSettings(settings.copy(transportMode = NetworkTransportMode.TCP_CLIENT)) },
                        label = { Text(stringResource(R.string.transport_tcp_client)) }
                    )
                }

                if (settings.transportMode != NetworkTransportMode.TCP_CLIENT) {
                    OutlinedTextField(
                        value = localPortText,
                        onValueChange = { localPortText = it },
                        label = { Text(stringResource(R.string.field_local_port)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (settings.transportMode != NetworkTransportMode.TCP_SERVER) {
                    OutlinedTextField(
                        value = remoteHostText,
                        onValueChange = { remoteHostText = it },
                        label = { Text(stringResource(R.string.field_remote_host)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = remotePortText,
                        onValueChange = { remotePortText = it },
                        label = { Text(stringResource(R.string.field_remote_port)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (settings.transportMode == NetworkTransportMode.UDP) {
                    SettingSwitchRow(
                        title = stringResource(R.string.setting_udp_auto_learn),
                        subtitle = stringResource(R.string.setting_udp_auto_learn_desc),
                        checked = settings.udpAutoLearnPeers,
                        onCheckedChange = { app.updateSettings(settings.copy(udpAutoLearnPeers = it)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showNetworkSheet = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            val lPort = localPortText.toIntOrNull()?.coerceIn(1, 65535) ?: settings.localPort
                            val rPort = remotePortText.toIntOrNull()?.coerceIn(1, 65535) ?: settings.remotePort
                            val updated = settings.copy(
                                localPort = lPort,
                                remoteHost = remoteHostText.trim(),
                                remotePort = rPort
                            )
                            app.updateSettings(updated)
                            if (isRunning) {
                                app.startBridgeRuntime()
                            }
                            showNetworkSheet = false
                            Toast.makeText(context, context.getString(R.string.msg_settings_saved), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.save_settings), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SerialWireGuardTab(
    app: SerialBridgeApp,
    settings: SerialBridgeSettings,
    wgStatus: VpnTunnelStatus,
    wgError: String,
    rxKb: Long,
    txKb: Long,
    savedWgText: String,
    onRequestVpnConnect: () -> Unit,
    onImportConfFile: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var wgConfigDraft by remember(savedWgText) { mutableStateOf(savedWgText) }
    var generatedPublicKey by remember { mutableStateOf("") }
    var showWgConfigSheet by remember { mutableStateOf(false) }

    SectionCard(
        icon = Icons.Default.Shield,
        title = stringResource(R.string.section_vpn_mode)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.wireGuardMode == WireGuardMode.WITHOUT_WIREGUARD,
                onClick = {
                    app.updateSettings(settings.copy(wireGuardMode = WireGuardMode.WITHOUT_WIREGUARD))
                    scope.launch { app.vpnController.stopTunnel(persistStop = false) }
                },
                label = { Text(stringResource(R.string.mode_without_wireguard)) }
            )
            FilterChip(
                selected = settings.wireGuardMode == WireGuardMode.WITH_WIREGUARD,
                onClick = {
                    app.updateSettings(settings.copy(wireGuardMode = WireGuardMode.WITH_WIREGUARD))
                },
                label = { Text(stringResource(R.string.mode_with_wireguard)) }
            )
        }

        val vpnStatusString = if (settings.wireGuardMode == WireGuardMode.WITHOUT_WIREGUARD) {
            stringResource(R.string.vpn_status_disabled)
        } else {
            when (wgStatus) {
                VpnTunnelStatus.UP -> stringResource(R.string.vpn_status_up)
                VpnTunnelStatus.STARTING -> stringResource(R.string.vpn_status_starting)
                VpnTunnelStatus.DOWN, VpnTunnelStatus.DISABLED -> stringResource(R.string.vpn_status_down)
                VpnTunnelStatus.FAILED -> stringResource(R.string.vpn_status_failed, wgError)
            }
        }

        StatusIndicatorPill(
            active = settings.wireGuardMode == WireGuardMode.WITH_WIREGUARD && wgStatus == VpnTunnelStatus.UP,
            text = stringResource(R.string.vpn_status_label, vpnStatusString)
        )

        if (settings.wireGuardMode == WireGuardMode.WITH_WIREGUARD) {
            Text(
                text = stringResource(R.string.vpn_stats_format, rxKb, txKb),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (savedWgText.isNotBlank()) {
                        stringResource(R.string.vpn_config_configured, savedWgText.length)
                    } else {
                        stringResource(R.string.vpn_config_empty)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        wgConfigDraft = savedWgText
                        showWgConfigSheet = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_edit_wg_config))
                }

                val isTunnelActive = wgStatus == VpnTunnelStatus.UP || wgStatus == VpnTunnelStatus.STARTING
                Button(
                    onClick = {
                        if (isTunnelActive) {
                            scope.launch { app.vpnController.stopTunnel() }
                        } else {
                            onRequestVpnConnect()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTunnelActive) SerialBrandColors.CrimsonError else SerialBrandColors.EmeraldActive
                    )
                ) {
                    Icon(
                        imageVector = if (isTunnelActive) Icons.Default.Stop else Icons.Default.Security,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (isTunnelActive) R.string.vpn_disconnect_now else R.string.vpn_connect_now))
                }
            }
        }
    }

    if (showWgConfigSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWgConfigSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_edit_wg_config),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = wgConfigDraft,
                    onValueChange = { wgConfigDraft = it },
                    label = { Text(stringResource(R.string.vpn_config_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    maxLines = 12
                )

                if (generatedPublicKey.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            CopyableTextRow(
                                text = stringResource(R.string.vpn_generated_pubkey, generatedPublicKey),
                                copyValue = generatedPublicKey,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onImportConfFile) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vpn_import_conf))
                    }
                    OutlinedButton(onClick = {
                        val (_, pubKey) = app.vpnController.generateKeyPair()
                        generatedPublicKey = pubKey
                    }) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vpn_generate_keys))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showWgConfigSheet = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val res = app.vpnController.saveConfigText(wgConfigDraft)
                                val msg = if (res.isSuccess) R.string.msg_wg_saved else R.string.msg_wg_invalid
                                Toast.makeText(context, context.getString(msg), Toast.LENGTH_SHORT).show()
                                if (res.isSuccess) {
                                    showWgConfigSheet = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vpn_save_config))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SerialSettingsAutomationTab(
    app: SerialBridgeApp,
    settings: SerialBridgeSettings,
    isWgFlavor: Boolean
) {
    val context = LocalContext.current
    var showBackupRestoreSheet by remember { mutableStateOf(false) }

    // 1. Auto-Start & Lifecycle Automation Card
    SectionCard(
        icon = Icons.Default.PowerSettingsNew,
        title = stringResource(R.string.section_automation)
    ) {
        Text(
            text = stringResource(R.string.section_automation_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingSwitchRow(
            title = stringResource(R.string.setting_auto_start_boot),
            subtitle = stringResource(R.string.setting_auto_start_boot_desc),
            checked = settings.autoStartOnBoot,
            onCheckedChange = { app.updateSettings(settings.copy(autoStartOnBoot = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_auto_start_launch),
            subtitle = stringResource(R.string.setting_auto_start_launch_desc),
            checked = settings.autoStartOnAppLaunch,
            onCheckedChange = { app.updateSettings(settings.copy(autoStartOnAppLaunch = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_auto_connect_usb),
            subtitle = stringResource(R.string.setting_auto_connect_usb_desc),
            checked = settings.autoConnectOnUsbAttach,
            onCheckedChange = { app.updateSettings(settings.copy(autoConnectOnUsbAttach = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_stop_on_usb_detach),
            subtitle = stringResource(R.string.setting_stop_on_usb_detach_desc),
            checked = settings.stopOnUsbDetach,
            onCheckedChange = { app.updateSettings(settings.copy(stopOnUsbDetach = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_connection_watchdog),
            subtitle = stringResource(R.string.setting_connection_watchdog_desc),
            checked = settings.enableConnectionWatchdog,
            onCheckedChange = { app.updateSettings(settings.copy(enableConnectionWatchdog = it)) }
        )

        if (isWgFlavor) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingSwitchRow(
                title = stringResource(R.string.setting_auto_connect_wg),
                subtitle = stringResource(R.string.setting_auto_connect_wg_desc),
                checked = settings.autoConnectWireGuard,
                onCheckedChange = { app.updateSettings(settings.copy(autoConnectWireGuard = it)) }
            )
        }
    }

    // 2. Stability, Network Tuning & Power Card
    SectionCard(
        icon = Icons.Default.Bolt,
        title = stringResource(R.string.section_stability_power)
    ) {
        SettingSwitchRow(
            title = stringResource(R.string.setting_auto_reconnect),
            subtitle = stringResource(R.string.setting_auto_reconnect_desc),
            checked = settings.autoReconnect,
            onCheckedChange = { app.updateSettings(settings.copy(autoReconnect = it)) }
        )

        if (settings.autoReconnect) {
            Text(
                text = stringResource(R.string.setting_reconnect_interval),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RECONNECT_INTERVALS.forEach { sec ->
                    FilterChip(
                        selected = settings.reconnectIntervalSec == sec,
                        onClick = { app.updateSettings(settings.copy(reconnectIntervalSec = sec)) },
                        label = { Text(stringResource(R.string.unit_seconds_format, sec)) }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        Text(
            text = stringResource(R.string.setting_connect_timeout),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CONNECT_TIMEOUTS.forEach { sec ->
                FilterChip(
                    selected = settings.connectTimeoutSec == sec,
                    onClick = { app.updateSettings(settings.copy(connectTimeoutSec = sec)) },
                    label = { Text(stringResource(R.string.unit_seconds_format, sec)) }
                )
            }
        }

        Text(
            text = stringResource(R.string.setting_udp_peer_timeout),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UDP_TIMEOUTS.forEach { sec ->
                FilterChip(
                    selected = settings.udpPeerTimeoutSec == sec,
                    onClick = { app.updateSettings(settings.copy(udpPeerTimeoutSec = sec)) },
                    label = { Text(stringResource(R.string.unit_seconds_format, sec)) }
                )
            }
        }

        Text(
            text = stringResource(R.string.setting_buffer_size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BUFFER_SIZES.forEach { bytes ->
                FilterChip(
                    selected = settings.bufferSizeBytes == bytes,
                    onClick = { app.updateSettings(settings.copy(bufferSizeBytes = bytes)) },
                    label = { Text(stringResource(R.string.unit_bytes_format, bytes)) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_tcp_nodelay),
            subtitle = stringResource(R.string.setting_tcp_nodelay_desc),
            checked = settings.tcpNoDelay,
            onCheckedChange = { app.updateSettings(settings.copy(tcpNoDelay = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_keep_cpu_awake),
            subtitle = stringResource(R.string.setting_keep_cpu_awake_desc),
            checked = settings.keepCpuAwake,
            onCheckedChange = { app.updateSettings(settings.copy(keepCpuAwake = it)) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        SettingSwitchRow(
            title = stringResource(R.string.setting_keep_screen_on),
            subtitle = stringResource(R.string.setting_keep_screen_on_desc),
            checked = settings.keepScreenOn,
            onCheckedChange = { app.updateSettings(settings.copy(keepScreenOn = it)) }
        )
    }

    // 3. Appearance & System Reset Card
    SectionCard(
        icon = Icons.Default.Settings,
        title = stringResource(R.string.section_appearance_system)
    ) {
        Text(
            text = stringResource(R.string.setting_theme_mode),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.themeMode == BridgeThemeMode.DARK,
                onClick = { app.updateSettings(settings.copy(themeMode = BridgeThemeMode.DARK)) },
                label = { Text(stringResource(R.string.theme_dark)) }
            )
            FilterChip(
                selected = settings.themeMode == BridgeThemeMode.LIGHT,
                onClick = { app.updateSettings(settings.copy(themeMode = BridgeThemeMode.LIGHT)) },
                label = { Text(stringResource(R.string.theme_light)) }
            )
            FilterChip(
                selected = settings.themeMode == BridgeThemeMode.SYSTEM,
                onClick = { app.updateSettings(settings.copy(themeMode = BridgeThemeMode.SYSTEM)) },
                label = { Text(stringResource(R.string.theme_system)) }
            )
        }

        Text(
            text = stringResource(R.string.setting_max_logs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LOG_LIMITS.forEach { limit ->
                FilterChip(
                    selected = settings.maxLogLines == limit,
                    onClick = { app.updateSettings(settings.copy(maxLogLines = limit)) },
                    label = { Text(stringResource(R.string.unit_lines_format, limit)) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        OutlinedButton(
            onClick = { showBackupRestoreSheet = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                Icons.Default.FileOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_backup_restore_json),
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedButton(
            onClick = {
                app.resetSettingsToDefault()
                Toast.makeText(context, context.getString(R.string.msg_settings_reset), Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, SerialBrandColors.AmberWarning.copy(alpha = 0.7f))
        ) {
            Icon(
                Icons.Default.RestartAlt,
                contentDescription = null,
                tint = SerialBrandColors.AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_reset_defaults),
                color = SerialBrandColors.AmberWarning,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showBackupRestoreSheet) {
        var jsonDraft by remember { mutableStateOf(app.exportSettingsJson()) }
        ModalBottomSheet(
            onDismissRequest = { showBackupRestoreSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.backup_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.backup_sheet_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = jsonDraft,
                    onValueChange = { jsonDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    maxLines = 12
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, jsonDraft) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_copy_json))
                    }
                    Button(
                        onClick = {
                            val ok = app.importSettingsJson(jsonDraft).isSuccess
                            val msg = if (ok) R.string.msg_json_imported else R.string.msg_json_invalid
                            Toast.makeText(context, context.getString(msg), Toast.LENGTH_SHORT).show()
                            if (ok) {
                                showBackupRestoreSheet = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_import_json))
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableTextRow(
    text: String,
    copyValue: String,
    color: Color
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = color,
            modifier = Modifier.weight(1f)
        )
        if (copyValue.isNotBlank()) {
            IconButton(
                onClick = { copyToClipboard(context, copyValue) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy),
                    tint = color,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("bridge", text))
    Toast.makeText(context, context.getString(R.string.msg_copied_clipboard), Toast.LENGTH_SHORT).show()
}

@Composable
private fun KpiMetricCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SectionCard(
    icon: ImageVector,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
