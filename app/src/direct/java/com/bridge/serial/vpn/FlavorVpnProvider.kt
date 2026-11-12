package com.bridge.serial.vpn

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FlavorVpnProvider {
    fun create(context: Context, scope: CoroutineScope): VpnBridgeController =
        DirectNoOpVpnController()
}

private class DirectNoOpVpnController : VpnBridgeController {
    override val isWireGuardFlavor: Boolean = false
    override val maxConfigChars: Int = 0

    private val _state = MutableStateFlow(
        VpnTunnelSnapshot(
            isSupportedByFlavor = false,
            status = VpnTunnelStatus.DISABLED
        )
    )
    override val state: StateFlow<VpnTunnelSnapshot> = _state.asStateFlow()

    private val _configText = MutableStateFlow("")
    override val configText: StateFlow<String> = _configText.asStateFlow()

    override fun installAlwaysOnHook() = Unit
    override fun prepareVpnIntent(): Intent? = null
    override suspend fun loadSavedConfigText(): String = ""
    override suspend fun saveConfigText(rawConf: String, autoConnect: Boolean): Result<Unit> =
        Result.success(Unit)
    override suspend fun startTunnel(): Result<Unit> = Result.success(Unit)
    override suspend fun stopTunnel(persistStop: Boolean): Result<Unit> = Result.success(Unit)
    override fun generateKeyPair(): Pair<String, String> = "" to ""
}
