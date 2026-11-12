package com.bridge.serial

import android.app.Application
import com.bridge.serial.data.RawNetworkSerialBridge
import com.bridge.serial.model.SerialBridgePreferences
import com.bridge.serial.model.SerialBridgeSettings
import com.bridge.serial.model.UsbDeviceSummary
import com.bridge.serial.model.WireGuardMode
import com.bridge.serial.vpn.FlavorVpnProvider
import com.bridge.serial.vpn.VpnBridgeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.connecttag.serial.android.AndroidUsbSerialManager
import org.connecttag.serial.android.SharedPreferencesSerialIdentityStore

class SerialBridgeApp : Application() {

    companion object {
        const val ACTION_USB_PERMISSION = "com.bridge.serial.USB_PERMISSION"
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val preferences by lazy { SerialBridgePreferences(this) }

    private val _settings = MutableStateFlow(SerialBridgeSettings())
    val settings: StateFlow<SerialBridgeSettings> = _settings.asStateFlow()

    private val _availableDevices = MutableStateFlow<List<UsbDeviceSummary>>(emptyList())
    val availableDevices: StateFlow<List<UsbDeviceSummary>> = _availableDevices.asStateFlow()

    val serialManager by lazy {
        AndroidUsbSerialManager(
            context = this,
            permissionAction = ACTION_USB_PERMISSION,
            identityStore = SharedPreferencesSerialIdentityStore(this, "serial_bridge_identity"),
            coroutineScope = appScope
        )
    }

    val networkBridge by lazy {
        RawNetworkSerialBridge(this, serialManager, appScope)
    }

    val vpnController: VpnBridgeController by lazy {
        FlavorVpnProvider.create(this, appScope)
    }

    override fun onCreate() {
        super.onCreate()
        val loaded = preferences.load()
        _settings.value = if (!vpnController.isWireGuardFlavor) {
            loaded.copy(wireGuardMode = WireGuardMode.WITHOUT_WIREGUARD)
        } else {
            loaded
        }
        refreshUsbDevices()

        if (vpnController.isWireGuardFlavor) {
            appScope.launch {
                vpnController.loadSavedConfigText()
            }
            vpnController.installAlwaysOnHook()
        }
        startWatchdogLoop()
    }

    private fun startWatchdogLoop() {
        appScope.launch {
            while (isActive) {
                delay(10_000L)
                val current = _settings.value
                if (!current.enableConnectionWatchdog || !networkBridge.stats.value.isRunning) continue
                refreshUsbDevices()
                if (!serialManager.isConnected && _availableDevices.value.any { it.hasPermission }) {
                    val reconnected = runCatching {
                        serialManager.autoConnect(current.toSerialPortConfig())
                        serialManager.isConnected
                    }.getOrDefault(false)
                    if (reconnected) {
                        networkBridge.appendExternalLog(getString(R.string.log_watchdog_serial_recovered))
                    }
                }
            }
        }
    }

    fun updateSettings(updated: SerialBridgeSettings) {
        val normalized = if (!vpnController.isWireGuardFlavor) {
            updated.copy(wireGuardMode = WireGuardMode.WITHOUT_WIREGUARD)
        } else {
            updated
        }
        _settings.value = normalized
        preferences.save(normalized)
    }

    fun resetSettingsToDefault() {
        updateSettings(SerialBridgeSettings())
    }

    fun exportSettingsJson(): String =
        preferences.exportJson(_settings.value)

    fun importSettingsJson(rawJson: String): Result<Unit> =
        preferences.importJson(rawJson).map { imported ->
            updateSettings(imported)
            if (networkBridge.stats.value.isRunning) {
                startBridgeRuntime()
            }
        }

    fun refreshUsbDevices() {
        val drivers = runCatching { serialManager.getAvailableDrivers() }.getOrDefault(emptyList())
        _availableDevices.value = drivers.map { drv ->
            val dev = drv.device
            UsbDeviceSummary(
                deviceId = dev.deviceId,
                name = dev.productName?.takeIf { it.isNotBlank() } ?: dev.deviceName,
                vendorId = dev.vendorId,
                productId = dev.productId,
                hasPermission = serialManager.hasPermission(dev)
            )
        }
    }

    fun startBridgeRuntime() {
        appScope.launch {
            val current = _settings.value
            refreshUsbDevices()
            serialManager.autoConnect(current.toSerialPortConfig())
            if (
                vpnController.isWireGuardFlavor &&
                current.wireGuardMode == WireGuardMode.WITH_WIREGUARD &&
                current.autoConnectWireGuard
            ) {
                if (vpnController.prepareVpnIntent() == null) {
                    vpnController.startTunnel()
                }
            } else if (vpnController.isWireGuardFlavor && current.wireGuardMode == WireGuardMode.WITHOUT_WIREGUARD) {
                vpnController.stopTunnel(persistStop = false)
            }
            networkBridge.start(current)
        }
    }

    fun stopBridgeRuntime() {
        appScope.launch {
            networkBridge.stop()
            serialManager.close()
            if (vpnController.isWireGuardFlavor && _settings.value.wireGuardMode == WireGuardMode.WITH_WIREGUARD) {
                vpnController.stopTunnel(persistStop = false)
            }
        }
    }
}
