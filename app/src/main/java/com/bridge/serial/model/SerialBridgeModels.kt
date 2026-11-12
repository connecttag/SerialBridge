package com.bridge.serial.model

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.connecttag.serial.SerialParity
import org.connecttag.serial.SerialPortConfig
import org.connecttag.serial.SerialStopBits

@Serializable
enum class NetworkTransportMode {
    UDP,
    TCP_SERVER,
    TCP_CLIENT
}

@Serializable
enum class WireGuardMode {
    WITHOUT_WIREGUARD,
    WITH_WIREGUARD
}

@Serializable
enum class BridgeThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Serializable
data class SerialBridgeSettings(
    val baudRate: Int = 115200,
    val dataBits: Int = 8,
    val stopBits: SerialStopBits = SerialStopBits.ONE,
    val parity: SerialParity = SerialParity.NONE,
    val dtr: Boolean = true,
    val rts: Boolean = true,
    val transportMode: NetworkTransportMode = NetworkTransportMode.UDP,
    val localPort: Int = 14550,
    val remoteHost: String = "192.168.1.100",
    val remotePort: Int = 14550,
    val wireGuardMode: WireGuardMode = WireGuardMode.WITHOUT_WIREGUARD,
    // Automation & Auto-Start Options
    val autoStartOnBoot: Boolean = false,
    val autoStartOnAppLaunch: Boolean = false,
    val autoConnectOnUsbAttach: Boolean = true,
    val stopOnUsbDetach: Boolean = false,
    val autoConnectWireGuard: Boolean = true,
    // Connection Stability, Performance & Power Options
    val udpAutoLearnPeers: Boolean = true,
    val enableConnectionWatchdog: Boolean = true,
    val autoReconnect: Boolean = true,
    val reconnectIntervalSec: Int = 3,
    val connectTimeoutSec: Int = 5,
    val udpPeerTimeoutSec: Int = 30,
    val bufferSizeBytes: Int = 4096,
    val tcpNoDelay: Boolean = true,
    val keepCpuAwake: Boolean = true,
    val keepScreenOn: Boolean = false,
    // UI & Diagnostics Options
    val themeMode: BridgeThemeMode = BridgeThemeMode.DARK,
    val maxLogLines: Int = 100
) {
    fun toSerialPortConfig(): SerialPortConfig = SerialPortConfig(
        baudRate = baudRate,
        dataBits = dataBits,
        stopBits = stopBits,
        parity = parity,
        dtr = dtr,
        rts = rts
    )
}

data class NetworkTrafficStats(
    val rxBytes: Long = 0L,
    val rxPackets: Long = 0L,
    val txBytes: Long = 0L,
    val txPackets: Long = 0L,
    val activeClients: Int = 0,
    val isRunning: Boolean = false
)

data class UsbDeviceSummary(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val hasPermission: Boolean
)

class SerialBridgePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("serial_bridge_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val prettyJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun load(): SerialBridgeSettings {
        val raw = prefs.getString("settings_json", null) ?: return SerialBridgeSettings()
        return runCatching { json.decodeFromString<SerialBridgeSettings>(raw) }.getOrDefault(SerialBridgeSettings())
    }

    fun save(settings: SerialBridgeSettings) {
        prefs.edit().putString("settings_json", json.encodeToString(settings)).apply()
    }

    fun exportJson(settings: SerialBridgeSettings): String =
        prettyJson.encodeToString(settings)

    fun importJson(rawJson: String): Result<SerialBridgeSettings> = runCatching {
        json.decodeFromString<SerialBridgeSettings>(rawJson.trim())
    }
}
