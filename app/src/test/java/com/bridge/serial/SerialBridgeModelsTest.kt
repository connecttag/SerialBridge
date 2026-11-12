package com.bridge.serial

import com.bridge.serial.model.BridgeThemeMode
import com.bridge.serial.model.NetworkTransportMode
import com.bridge.serial.model.SerialBridgeSettings
import com.bridge.serial.model.WireGuardMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.connecttag.serial.SerialParity
import org.connecttag.serial.SerialStopBits
import org.junit.Assert.assertEquals
import org.junit.Test

class SerialBridgeModelsTest {

    @Test
    fun settingsRoundTripAndSerialPortConfigMapping() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = SerialBridgeSettings(
            baudRate = 57600,
            dataBits = 8,
            stopBits = SerialStopBits.TWO,
            parity = SerialParity.EVEN,
            dtr = false,
            rts = true,
            transportMode = NetworkTransportMode.TCP_SERVER,
            localPort = 5000,
            remoteHost = "10.8.0.2",
            remotePort = 5000,
            wireGuardMode = WireGuardMode.WITH_WIREGUARD,
            autoStartOnBoot = true,
            autoStartOnAppLaunch = true,
            autoConnectOnUsbAttach = true,
            stopOnUsbDetach = true,
            autoConnectWireGuard = true,
            autoReconnect = true,
            reconnectIntervalSec = 5,
            connectTimeoutSec = 10,
            udpPeerTimeoutSec = 60,
            bufferSizeBytes = 8192,
            tcpNoDelay = true,
            keepCpuAwake = true,
            keepScreenOn = true,
            themeMode = BridgeThemeMode.LIGHT,
            maxLogLines = 250
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<SerialBridgeSettings>(encoded)
        assertEquals(original, decoded)

        val portCfg = decoded.toSerialPortConfig()
        assertEquals(57600, portCfg.baudRate)
        assertEquals(SerialStopBits.TWO, portCfg.stopBits)
        assertEquals(SerialParity.EVEN, portCfg.parity)
        assertEquals(false, portCfg.dtr)
        assertEquals(true, portCfg.rts)
    }
}
