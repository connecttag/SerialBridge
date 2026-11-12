package com.bridge.serial.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bridge.serial.model.SerialBridgePreferences

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = SerialBridgePreferences(context)
            if (prefs.load().autoStartOnBoot) {
                val serviceIntent = Intent(context, SerialBridgeService::class.java).apply {
                    this.action = SerialBridgeService.ACTION_START
                }
                context.startForegroundService(serviceIntent)
            }
        }
    }
}
