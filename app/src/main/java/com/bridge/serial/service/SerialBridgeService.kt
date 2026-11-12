package com.bridge.serial.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.bridge.serial.R
import com.bridge.serial.SerialBridgeApp
import com.bridge.serial.model.WireGuardMode
import com.bridge.serial.ui.MainActivity
import com.bridge.serial.vpn.VpnTunnelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.connecttag.serial.SerialConnectionState

class SerialBridgeService : Service() {

    companion object {
        const val CHANNEL_ID = "serial_bridge_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.bridge.serial.ACTION_START"
        const val ACTION_STOP = "com.bridge.serial.ACTION_STOP"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null

    private val app: SerialBridgeApp
        get() = application as SerialBridgeApp

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                SerialBridgeApp.ACTION_USB_PERMISSION -> {
                    app.refreshUsbDevices()
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && !app.serialManager.isConnected && app.settings.value.autoConnectOnUsbAttach) {
                        app.appScope.launch {
                            app.serialManager.autoConnect(app.settings.value.toSerialPortConfig())
                        }
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    app.refreshUsbDevices()
                    if (!app.serialManager.isConnected && app.settings.value.autoConnectOnUsbAttach) {
                        app.appScope.launch {
                            app.serialManager.autoConnect(app.settings.value.toSerialPortConfig())
                        }
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    device?.let { app.serialManager.onDeviceDetached(it) }
                    app.refreshUsbDevices()
                    if (app.settings.value.stopOnUsbDetach) {
                        app.stopBridgeRuntime()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        syncWakeLock(app.settings.value.keepCpuAwake)
        registerUsbReceiver()
        observeStatesForNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            app.stopBridgeRuntime()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        syncWakeLock(app.settings.value.keepCpuAwake)
        promoteToForeground(buildStatusNotification())
        if (intent?.action == ACTION_START || !app.networkBridge.stats.value.isRunning) {
            app.startBridgeRuntime()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbReceiver) }
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeStatesForNotification() {
        serviceScope.launch {
            combine(
                app.serialManager.connectionState,
                app.networkBridge.stats,
                app.vpnController.state,
                app.settings
            ) { _, _, _, currentSettings ->
                syncWakeLock(currentSettings.keepCpuAwake)
                buildStatusNotification()
            }.collect { notification ->
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildStatusNotification(): Notification {
        val serialStateText = when (app.serialManager.connectionState.value) {
            SerialConnectionState.CONNECTED -> getString(R.string.serial_status_connected, app.serialManager.connectedDeviceName)
            SerialConnectionState.CONNECTING -> getString(R.string.serial_status_connecting)
            SerialConnectionState.RECONNECTING -> getString(R.string.serial_status_reconnecting)
            SerialConnectionState.ERROR -> getString(R.string.serial_status_error)
            SerialConnectionState.DISCONNECTED -> getString(R.string.serial_status_disconnected)
        }

        val netModeText = app.settings.value.transportMode.name
        val vpnSnap = app.vpnController.state.value
        val vpnText = if (!app.vpnController.isWireGuardFlavor || app.settings.value.wireGuardMode == WireGuardMode.WITHOUT_WIREGUARD) {
            getString(R.string.vpn_status_disabled)
        } else {
            when (vpnSnap.status) {
                VpnTunnelStatus.UP -> getString(R.string.vpn_status_up)
                VpnTunnelStatus.STARTING -> getString(R.string.vpn_status_starting)
                VpnTunnelStatus.DOWN, VpnTunnelStatus.DISABLED -> getString(R.string.vpn_status_down)
                VpnTunnelStatus.FAILED -> getString(R.string.vpn_status_failed, vpnSnap.errorCode)
            }
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SerialBridgeService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_serial_bridge)
            .setContentTitle(getString(R.string.notif_title_running))
            .setContentText(getString(R.string.notif_text_status, serialStateText, netModeText, vpnText))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, getString(R.string.action_stop_bridge), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
    }

    private fun registerUsbReceiver() {
        val filter = IntentFilter().apply {
            addAction(SerialBridgeApp.ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(usbReceiver, filter)
        }
    }

    private fun syncWakeLock(shouldKeepAwake: Boolean) {
        if (shouldKeepAwake) {
            if (wakeLock?.isHeld != true) {
                val pm = getSystemService(PowerManager::class.java) ?: return
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SerialBridge::WakeLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }
}
