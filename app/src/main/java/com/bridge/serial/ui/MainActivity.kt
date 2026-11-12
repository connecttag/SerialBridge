package com.bridge.serial.ui

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.bridge.serial.R
import com.bridge.serial.SerialBridgeApp
import com.bridge.serial.service.SerialBridgeService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val app: SerialBridgeApp
        get() = application as SerialBridgeApp

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (app.vpnController.prepareVpnIntent() == null) {
            app.appScope.launch { app.vpnController.startTunnel() }
        } else {
            Toast.makeText(this, getString(R.string.msg_vpn_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    private val importConfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && app.vpnController.isWireGuardFlavor) {
            app.appScope.launch {
                val maxChars = app.vpnController.maxConfigChars.coerceAtLeast(65536)
                val content = runCatching {
                    contentResolver.openInputStream(uri)?.reader(Charsets.UTF_8)?.use { reader ->
                        val buffer = CharArray(maxChars)
                        val count = reader.read(buffer)
                        if (count > 0) String(buffer, 0, count) else ""
                    }.orEmpty()
                }.getOrDefault("")
                val saved = app.vpnController.saveConfigText(content)
                runOnUiThread {
                    val msgRes = if (saved.isSuccess) R.string.msg_wg_saved else R.string.msg_wg_invalid
                    Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val currentSettings = app.settings.value
        val isUsbAttachedIntent = intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED
        if (currentSettings.autoStartOnAppLaunch || (isUsbAttachedIntent && currentSettings.autoConnectOnUsbAttach)) {
            startBridgeForegroundService()
        }

        setContent {
            val settings by app.settings.collectAsState()
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            SerialBridgeTheme(themeMode = settings.themeMode) {
                SerialBridgeScreen(
                    app = app,
                    onStartService = { startBridgeForegroundService() },
                    onStopService = {
                        val stopIntent = Intent(this, SerialBridgeService::class.java).apply {
                            action = SerialBridgeService.ACTION_STOP
                        }
                        startService(stopIntent)
                    },
                    onRequestVpnConnect = {
                        val prepare = app.vpnController.prepareVpnIntent()
                        if (prepare == null) {
                            app.appScope.launch { app.vpnController.startTunnel() }
                        } else {
                            vpnPermissionLauncher.launch(prepare)
                        }
                    },
                    onImportConfFile = {
                        importConfLauncher.launch(arrayOf("*/*"))
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED && app.settings.value.autoConnectOnUsbAttach) {
            startBridgeForegroundService()
        }
    }

    private fun startBridgeForegroundService() {
        val startIntent = Intent(this, SerialBridgeService::class.java).apply {
            action = SerialBridgeService.ACTION_START
        }
        startForegroundService(startIntent)
    }
}
