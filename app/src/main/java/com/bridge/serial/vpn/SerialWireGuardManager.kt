package com.bridge.serial.vpn

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

enum class VpnTunnelStatus {
    DISABLED,
    DOWN,
    STARTING,
    UP,
    FAILED
}

data class VpnTunnelSnapshot(
    val isSupportedByFlavor: Boolean,
    val status: VpnTunnelStatus = VpnTunnelStatus.DOWN,
    val rxKilobytes: Long = 0L,
    val txKilobytes: Long = 0L,
    val errorCode: String = ""
)

interface VpnBridgeController {
    val isWireGuardFlavor: Boolean
    val state: StateFlow<VpnTunnelSnapshot>
    val configText: StateFlow<String>
    val maxConfigChars: Int

    fun installAlwaysOnHook()
    fun prepareVpnIntent(): Intent?
    suspend fun loadSavedConfigText(): String
    suspend fun saveConfigText(rawConf: String, autoConnect: Boolean = true): Result<Unit>
    suspend fun startTunnel(): Result<Unit>
    suspend fun stopTunnel(persistStop: Boolean = true): Result<Unit>
    fun generateKeyPair(): Pair<String, String>
}
