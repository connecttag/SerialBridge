package com.bridge.serial.data

import android.content.Context
import android.os.SystemClock
import com.bridge.serial.R
import com.bridge.serial.model.NetworkTrafficStats
import com.bridge.serial.model.NetworkTransportMode
import com.bridge.serial.model.SerialBridgeSettings
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.connecttag.serial.android.AndroidUsbSerialManager

class RawNetworkSerialBridge(
    context: Context,
    private val serialManager: AndroidUsbSerialManager,
    externalScope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val bridgeScope = CoroutineScope(externalScope.coroutineContext + SupervisorJob() + Dispatchers.IO)

    private var transportJob: Job? = null
    private var outboundPumpJob: Job? = null
    private var outboundChannel: Channel<ByteArray>? = null
    private var serialListener: ((ByteArray, Int) -> Unit)? = null

    @Volatile private var udpSocket: DatagramSocket? = null
    @Volatile private var tcpServerSocket: ServerSocket? = null
    @Volatile private var activeTcpClientSocket: Socket? = null
    @Volatile private var maxRetainedLogLines: Int = 100
    private val tcpServerClients = CopyOnWriteArrayList<Socket>()

    private val _stats = MutableStateFlow(NetworkTrafficStats())
    val stats: StateFlow<NetworkTrafficStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun appendExternalLog(entry: String) {
        appendLog(entry)
    }

    private fun appendLog(entry: String) {
        val current = _logs.value
        val limit = maxRetainedLogLines.coerceIn(20, 500)
        _logs.value = (current + entry).takeLast(limit)
    }

    suspend fun start(settings: SerialBridgeSettings) = withContext(Dispatchers.IO) {
        stop()
        maxRetainedLogLines = settings.maxLogLines.coerceIn(20, 500)

        val channel = Channel<ByteArray>(capacity = 128, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        outboundChannel = channel

        val listener: (ByteArray, Int) -> Unit = { buffer, length ->
            if (length > 0) {
                channel.trySend(buffer.copyOf(length))
            }
        }
        serialListener = listener
        serialManager.addReadListener(listener)

        _stats.value = NetworkTrafficStats(isRunning = true)

        when (settings.transportMode) {
            NetworkTransportMode.UDP -> startUdpBridge(settings, channel)
            NetworkTransportMode.TCP_SERVER -> startTcpServerBridge(settings, channel)
            NetworkTransportMode.TCP_CLIENT -> startTcpClientBridge(settings, channel)
        }
    }

    suspend fun stop() = withContext(Dispatchers.IO) {
        serialListener?.let { serialManager.removeReadListener(it) }
        serialListener = null

        outboundChannel?.close()
        outboundChannel = null

        outboundPumpJob?.cancel()
        outboundPumpJob = null

        transportJob?.cancel()
        transportJob = null

        runCatching { udpSocket?.close() }
        udpSocket = null

        tcpServerClients.forEach { runCatching { it.close() } }
        tcpServerClients.clear()

        runCatching { tcpServerSocket?.close() }
        tcpServerSocket = null

        runCatching { activeTcpClientSocket?.close() }
        activeTcpClientSocket = null

        _stats.value = _stats.value.copy(isRunning = false, activeClients = 0)
    }

    private fun startUdpBridge(settings: SerialBridgeSettings, outbound: Channel<ByteArray>) {
        val socket = DatagramSocket(null).apply {
            reuseAddress = true
            bind(InetSocketAddress(settings.localPort))
        }
        udpSocket = socket
        appendLog(appContext.getString(R.string.log_udp_bound, settings.localPort))
        val activePeers = ConcurrentHashMap<InetSocketAddress, Long>()
        val peerTimeoutMs = settings.udpPeerTimeoutSec.coerceIn(5, 600) * 1000L
        val bufSize = settings.bufferSizeBytes.coerceIn(512, 65536)

        outboundPumpJob = bridgeScope.launch {
            for (payload in outbound) {
                if (socket.isClosed) break
                val now = SystemClock.elapsedRealtime()
                activePeers.entries.removeIf { now - it.value > peerTimeoutMs }

                val targets = mutableSetOf<InetSocketAddress>()
                if (settings.udpAutoLearnPeers) {
                    targets.addAll(activePeers.keys)
                }
                if (settings.remoteHost.isNotBlank() && settings.remotePort in 1..65535) {
                    runCatching {
                        InetSocketAddress(InetAddress.getByName(settings.remoteHost.trim()), settings.remotePort)
                    }.getOrNull()?.let { targets.add(it) }
                }

                var sent = 0
                for (target in targets) {
                    runCatching {
                        socket.send(DatagramPacket(payload, payload.size, target.address, target.port))
                        sent++
                    }
                }
                if (sent > 0) {
                    val cur = _stats.value
                    _stats.value = cur.copy(
                        txBytes = cur.txBytes + (payload.size.toLong() * sent),
                        txPackets = cur.txPackets + sent,
                        activeClients = targets.size
                    )
                }
            }
        }

        transportJob = bridgeScope.launch {
            val buffer = ByteArray(bufSize)
            while (isActive && !socket.isClosed) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                    val len = packet.length
                    if (len > 0) {
                        val sender = InetSocketAddress(packet.address, packet.port)
                        val isNewPeer = activePeers.put(sender, SystemClock.elapsedRealtime()) == null
                        if (isNewPeer && settings.udpAutoLearnPeers) {
                            appendLog(
                                appContext.getString(
                                    R.string.log_udp_peer_learned,
                                    packet.address?.hostAddress.orEmpty(),
                                    packet.port
                                )
                            )
                        }
                        val cur = _stats.value
                        _stats.value = cur.copy(
                            rxBytes = cur.rxBytes + len,
                            rxPackets = cur.rxPackets + 1,
                            activeClients = activePeers.size
                        )
                        val data = packet.data.copyOfRange(packet.offset, packet.offset + len)
                        if (serialManager.isConnected) {
                            runCatching { serialManager.write(data, data.size) }
                        }
                    }
                } catch (_: Exception) {
                    if (socket.isClosed) break
                }
            }
        }
    }

    private fun startTcpServerBridge(settings: SerialBridgeSettings, outbound: Channel<ByteArray>) {
        val server = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(settings.localPort))
        }
        tcpServerSocket = server
        val bufSize = settings.bufferSizeBytes.coerceIn(512, 65536)

        outboundPumpJob = bridgeScope.launch {
            for (payload in outbound) {
                var sent = 0
                for (client in tcpServerClients) {
                    if (client.isClosed || !client.isConnected) {
                        tcpServerClients.remove(client)
                        continue
                    }
                    runCatching {
                        val out: OutputStream = client.getOutputStream()
                        out.write(payload)
                        out.flush()
                        sent++
                    }.onFailure {
                        runCatching { client.close() }
                        tcpServerClients.remove(client)
                    }
                }
                val cur = _stats.value
                _stats.value = cur.copy(
                    txBytes = cur.txBytes + (payload.size.toLong() * sent),
                    txPackets = cur.txPackets + (if (sent > 0) 1 else 0),
                    activeClients = tcpServerClients.size
                )
            }
        }

        transportJob = bridgeScope.launch {
            while (isActive && !server.isClosed) {
                try {
                    val client = server.accept()
                    client.tcpNoDelay = settings.tcpNoDelay
                    tcpServerClients.add(client)
                    _stats.value = _stats.value.copy(activeClients = tcpServerClients.size)
                    appendLog(
                        appContext.getString(
                            R.string.log_tcp_client_connected,
                            client.inetAddress.hostAddress.orEmpty(),
                            client.port
                        )
                    )

                    launch {
                        val buf = ByteArray(bufSize)
                        try {
                            val input = client.getInputStream()
                            while (isActive && !client.isClosed) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                val cur = _stats.value
                                _stats.value = cur.copy(
                                    rxBytes = cur.rxBytes + read,
                                    rxPackets = cur.rxPackets + 1,
                                    activeClients = tcpServerClients.size
                                )
                                if (serialManager.isConnected) {
                                    runCatching { serialManager.write(buf.copyOf(read), read) }
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            runCatching { client.close() }
                            tcpServerClients.remove(client)
                            _stats.value = _stats.value.copy(activeClients = tcpServerClients.size)
                        }
                    }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }
    }

    private fun startTcpClientBridge(settings: SerialBridgeSettings, outbound: Channel<ByteArray>) {
        val bufSize = settings.bufferSizeBytes.coerceIn(512, 65536)
        val connectTimeoutMs = settings.connectTimeoutSec.coerceIn(1, 60) * 1000
        val retryDelayMs = settings.reconnectIntervalSec.coerceIn(1, 120) * 1000L

        outboundPumpJob = bridgeScope.launch {
            for (payload in outbound) {
                val sock = activeTcpClientSocket
                if (sock != null && sock.isConnected && !sock.isClosed) {
                    runCatching {
                        val out = sock.getOutputStream()
                        out.write(payload)
                        out.flush()
                        val cur = _stats.value
                        _stats.value = cur.copy(
                            txBytes = cur.txBytes + payload.size,
                            txPackets = cur.txPackets + 1,
                            activeClients = 1
                        )
                    }.onFailure {
                        runCatching { sock.close() }
                    }
                }
            }
        }

        transportJob = bridgeScope.launch {
            val buf = ByteArray(bufSize)
            while (isActive) {
                try {
                    val sock = Socket()
                    sock.tcpNoDelay = settings.tcpNoDelay
                    sock.connect(InetSocketAddress(settings.remoteHost.trim(), settings.remotePort), connectTimeoutMs)
                    activeTcpClientSocket = sock
                    _stats.value = _stats.value.copy(activeClients = 1)
                    appendLog(
                        appContext.getString(
                            R.string.log_tcp_outbound_connected,
                            settings.remoteHost,
                            settings.remotePort
                        )
                    )

                    val input = sock.getInputStream()
                    while (isActive && !sock.isClosed) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        val cur = _stats.value
                        _stats.value = cur.copy(
                            rxBytes = cur.rxBytes + read,
                            rxPackets = cur.rxPackets + 1,
                            activeClients = 1
                        )
                        if (serialManager.isConnected) {
                            runCatching { serialManager.write(buf.copyOf(read), read) }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { activeTcpClientSocket?.close() }
                    activeTcpClientSocket = null
                    _stats.value = _stats.value.copy(activeClients = 0)
                }
                if (!settings.autoReconnect) break
                delay(retryDelayMs)
            }
        }
    }
}
