package com.bridge.serial.vpn

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.connecttag.wireguard.android.AndroidBackend
import org.connecttag.wireguard.android.AndroidNetworkMonitor
import org.connecttag.wireguard.config.ConfigCodec
import org.connecttag.wireguard.config.SecretExport
import org.connecttag.wireguard.core.ApplicationId
import org.connecttag.wireguard.core.PlatformKeys
import org.connecttag.wireguard.core.RuntimePolicy
import org.connecttag.wireguard.core.TunnelId
import org.connecttag.wireguard.runtime.Confirmation
import org.connecttag.wireguard.runtime.ObservedStatus
import org.connecttag.wireguard.runtime.RestoreOrigin
import org.connecttag.wireguard.runtime.TunnelController
import org.connecttag.wireguard.storage.AndroidSecretBlobs
import org.connecttag.wireguard.storage.EncryptedProfileStore

object FlavorVpnProvider {
    fun create(context: Context, scope: CoroutineScope): VpnBridgeController =
        WireGuardFlavorVpnController(context, scope)
}

private class WireGuardFlavorVpnController(
    context: Context,
    private val scope: CoroutineScope
) : VpnBridgeController {
    private val appContext = context.applicationContext
    override val isWireGuardFlavor: Boolean = true
    override val maxConfigChars: Int = ConfigCodec.MAX_INPUT_CHARS

    private val tunnelId = TunnelId("wg_serial0")
    private val secretStore = AndroidSecretBlobs(appContext, ApplicationId("com.bridge.serial"))
    private val profileStore = EncryptedProfileStore(secretStore)
    private val backend = AndroidBackend(appContext, "wg_serial0", bootRestoreSupported = true, foregroundNotification = false)

    private val controller = TunnelController(
        id = tunnelId,
        backend = backend,
        store = profileStore,
        parentScope = scope,
        network = AndroidNetworkMonitor(appContext)
    )

    private val _state = MutableStateFlow(VpnTunnelSnapshot(isSupportedByFlavor = true))
    override val state: StateFlow<VpnTunnelSnapshot> = _state.asStateFlow()

    private val _configText = MutableStateFlow("")
    override val configText: StateFlow<String> = _configText.asStateFlow()

    init {
        scope.launch {
            controller.state.collect { sdkState ->
                val peer = sdkState.observation?.peers?.firstOrNull()
                val mappedStatus = when (sdkState.status) {
                    ObservedStatus.UP -> VpnTunnelStatus.UP
                    ObservedStatus.STARTING -> VpnTunnelStatus.STARTING
                    ObservedStatus.DOWN -> VpnTunnelStatus.DOWN
                    ObservedStatus.FAILED, ObservedStatus.UNKNOWN -> VpnTunnelStatus.FAILED
                }
                _state.value = VpnTunnelSnapshot(
                    isSupportedByFlavor = true,
                    status = mappedStatus,
                    rxKilobytes = (peer?.rxBytes ?: 0L) / 1024L,
                    txKilobytes = (peer?.txBytes ?: 0L) / 1024L,
                    errorCode = sdkState.failure?.name.orEmpty()
                )
            }
        }
    }

    override fun installAlwaysOnHook() {
        AndroidBackend.installAlwaysOnHandler {
            scope.launch {
                controller.restoreOrStart(autoStart = true, origin = RestoreOrigin.SYSTEM_ALWAYS_ON)
            }
        }
    }

    override fun prepareVpnIntent(): Intent? = backend.prepareIntent()

    override suspend fun loadSavedConfigText(): String = withContext(Dispatchers.IO) {
        val stored = runCatching {
            controller.draft() ?: profileStore.read(tunnelId)
        }.getOrNull()
        val exported = stored?.let { ConfigCodec.exportWgQuick(it.configuration, SecretExport.INCLUDE) }.orEmpty()
        _configText.value = exported
        exported
    }

    override suspend fun saveConfigText(rawConf: String, autoConnect: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = ConfigCodec.parsePayload(rawConf.trim())
            val policy = RuntimePolicy(
                autoConnect = autoConnect,
                restoreOnBoot = autoConnect,
                reconnectOnNetworkChange = true
            )
            controller.replaceStoppedProfile(parsed, policy).getOrThrow()
            _configText.value = ConfigCodec.exportWgQuick(parsed, SecretExport.INCLUDE)
        }
    }

    override suspend fun startTunnel(): Result<Unit> = withContext(Dispatchers.IO) {
        val draft = runCatching { controller.draft() }.getOrNull()
        if (draft != null) {
            controller.applyDraft(Confirmation.InterfaceReady)
        } else {
            controller.start(required = Confirmation.InterfaceReady)
        }
    }

    override suspend fun stopTunnel(persistStop: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        controller.stop(persistIntent = persistStop)
    }

    override fun generateKeyPair(): Pair<String, String> {
        val pair = PlatformKeys.generate()
        return pair.privateKey.export() to pair.publicKey.value
    }
}
