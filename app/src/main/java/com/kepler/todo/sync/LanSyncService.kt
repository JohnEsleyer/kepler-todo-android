package com.kepler.todo.sync

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.kepler.todo.data.DeviceInfo
import com.kepler.todo.data.IncomingPhase
import com.kepler.todo.data.IncomingTransferState
import com.kepler.todo.data.TodoDatabase
import com.kepler.todo.data.TransferResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * LAN transfer compatible with the desktop Kepler Todo app (Go):
 *  - UDP discovery on port 53328: probe "KEPLER_TODO_DISCOVER_V1", replies with DeviceInfo JSON
 *  - HTTP on port 53329: GET /kepler-todo/info, POST /kepler-todo/transfer
 *
 * Incoming transfers wait for explicit user approval and replace the SQLite
 * database atomically.
 */
class LanSyncService(
    context: Context,
    private val database: TodoDatabase,
    private val onIncoming: (IncomingTransferState) -> Unit,
    private val onProgress: (phase: String, percent: Int, message: String) -> Unit,
    private val onDataReplaced: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("kepler_sync", Context.MODE_PRIVATE)
    private val deviceId: String = prefs.getString(KEY_DEVICE_ID, null) ?: run {
        val generated = "android-" + UUID.randomUUID().toString().replace("-", "").take(16)
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        generated
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)
    @Volatile private var activeConnection: HttpURLConnection? = null

    private var udpSocket: DatagramSocket? = null
    private var serverSocket: ServerSocket? = null

    private val incomingLock = Any()
    private var activeIncoming: IncomingController? = null

    private class IncomingController(val id: String) {
        val decision = CompletableDeferred<Boolean>()
    }

    val deviceName: String get() = resolveDeviceName()
    val platform: String = "android/${Build.VERSION.RELEASE}"

    private fun resolveDeviceName(): String {
        val stored = prefs.getString(KEY_DEVICE_NAME, null)
        if (!stored.isNullOrBlank()) return stored
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isNotEmpty()) model else "Android Device"
    }

    fun setDeviceName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        prefs.edit().putString(KEY_DEVICE_NAME, clean).apply()
    }

    fun localInfo(address: String = localIpAddress()): DeviceInfo = DeviceInfo(
        id = deviceId,
        name = deviceName,
        platform = platform,
        workspaceName = database.getWorkspaceName(),
        address = address,
        port = HTTP_PORT,
        version = PROTOCOL_VERSION,
    )

    fun localIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return ""
            interfaces.toList().asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList().asSequence() }
                .firstOrNull { it is java.net.Inet4Address && !it.isLoopbackAddress && !it.isLinkLocalAddress }
                ?.hostAddress.orEmpty()
        } catch (_: Exception) { "" }
    }

    /** Starts the discovery responder and HTTP receiver once. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch { runDiscoveryResponder() }
        scope.launch { runHttpServer() }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        runCatching { udpSocket?.close() }
        runCatching { serverSocket?.close() }
        synchronized(incomingLock) { activeIncoming = null }
        scope.cancel()
    }

    // -------------------------------------------------------------- Discovery

    private suspend fun runDiscoveryResponder() {
        var multicastLock: WifiManager.MulticastLock? = null
        try {
            val wifi = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("kepler-todo-discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            val socket = DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(UDP_PORT))
            }
            udpSocket = socket
            val buffer = ByteArray(2048)
            while (started.get() && !socket.isClosed) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: Exception) {
                    if (socket.isClosed) break
                    continue
                }
                val message = String(packet.data, packet.offset, packet.length, Charsets.UTF_8).trim()
                if (message != DISCOVER_PROBE) continue
                try {
                    val info = localInfo(address = localAddressFor(packet.address))
                    val payload = info.toJson().toString().toByteArray(Charsets.UTF_8)
                    socket.send(DatagramPacket(payload, payload.size, packet.address, packet.port))
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
            // Port unavailable (another instance running); discovery stays silent.
        } finally {
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }
    }

    private fun localAddressFor(remote: InetAddress?): String {
        if (remote == null) return ""
        return try {
            DatagramSocket().use { probe ->
                probe.connect(remote, UDP_PORT)
                probe.localAddress?.hostAddress.orEmpty()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun broadcastAddresses(): List<String> {
        val out = LinkedHashSet<String>()
        out.add("255.255.255.255")
        out.add("127.0.0.1")
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return out.toList()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.interfaceAddresses) {
                    addr.broadcast?.hostAddress?.let { out.add(it) }
                }
            }
        } catch (_: Exception) {
        }
        return out.toList()
    }

    /** Broadcasts the discovery probe and collects replies for ~1.6 seconds. */
    suspend fun discoverDevices(): List<DeviceInfo> = withTimeoutOrNull(1900) {
        val results = LinkedHashMap<String, DeviceInfo>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 250
            }
            val probe = DISCOVER_PROBE.toByteArray(Charsets.UTF_8)
            for (target in broadcastAddresses()) {
                try {
                    socket.send(DatagramPacket(probe, probe.size, InetAddress.getByName(target), UDP_PORT))
                } catch (_: Exception) {
                }
            }
            val buf = ByteArray(4096)
            val deadline = System.currentTimeMillis() + 1600
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Exception) {
                    break
                }
                try {
                    val json = JSONObject(String(packet.data, packet.offset, packet.length, Charsets.UTF_8))
                    val info = DeviceInfo.fromJson(json)
                    if (info.id == deviceId) continue
                    val withAddress = if (info.address.isBlank()) info.copy(address = packet.address.hostAddress ?: "") else info
                    val key = withAddress.id.ifBlank { "${withAddress.address}:${withAddress.port}" }
                    results.putIfAbsent(key, withAddress)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { socket?.close() }
        }
        results.values.toList()
    } ?: emptyList()

    // ------------------------------------------------------------- HTTP server

    private suspend fun runHttpServer() {
        try {
            val server = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(HTTP_PORT))
            }
            serverSocket = server
            while (started.get() && !server.isClosed) {
                val client = try {
                    server.accept()
                } catch (_: Exception) {
                    if (server.isClosed) break
                    continue
                }
                scope.launch { handleConnection(client) }
            }
        } catch (_: Exception) {
        }
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: InputStream,
    )

    private fun readRequest(input: BufferedInputStream): HttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        val terminator = byteArrayOf(13, 10, 13, 10)
        var matched = 0
        while (matched < 4) {
            val b = input.read()
            if (b == -1) return null
            headerBytes.write(b)
            if (headerBytes.size() > 64 * 1024) return null
            matched = when {
                b.toByte() == terminator[matched] -> matched + 1
                b.toByte() == terminator[0] -> 1
                else -> 0
            }
        }
        val lines = headerBytes.toString("UTF-8").split("\r\n")
        val requestLine = lines.firstOrNull() ?: return null
        val parts = requestLine.split(" ")
        if (parts.size < 2) return null
        val headers = HashMap<String, String>()
        for (line in lines.drop(1)) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
        }
        return HttpRequest(parts[0].uppercase(), parts[1].substringBefore('?'), headers, input)
    }

    private fun writeJsonResponse(out: OutputStream, status: Int, body: JSONObject, includeBody: Boolean = true) {
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            405 -> "Method Not Allowed"
            409 -> "Conflict"
            else -> "Internal Server Error"
        }
        val head = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: application/json\r\n")
            append("Content-Length: ${if (includeBody) bytes.size else 0}\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        out.write(head.toByteArray(Charsets.UTF_8))
        if (includeBody) out.write(bytes)
        out.flush()
    }

    private suspend fun handleConnection(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 15_000
                val input = BufferedInputStream(s.getInputStream())
                val out = s.getOutputStream()
                val request = readRequest(input) ?: return
                when {
                    request.path == INFO_PATH && request.method == "GET" -> {
                        val info = localInfo(address = s.localAddress?.hostAddress.orEmpty())
                        writeJsonResponse(out, 200, info.toJson())
                    }
                    request.path == TRANSFER_PATH && request.method == "POST" -> {
                        handleIncomingTransfer(s, request, out)
                    }
                    request.path == INFO_PATH || request.path == TRANSFER_PATH -> {
                        writeJsonResponse(out, 405, JSONObject().put("success", false).put("message", "method not allowed"))
                    }
                    else -> {
                        writeJsonResponse(out, 400, JSONObject().put("success", false).put("message", "not found"))
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun headerDecoded(headers: Map<String, String>, name: String): String {
        val raw = headers[name.lowercase()] ?: return ""
        return try {
            URLDecoder.decode(raw, "UTF-8").trim()
        } catch (_: Exception) {
            raw.trim()
        }
    }

    private suspend fun handleIncomingTransfer(socket: Socket, request: HttpRequest, out: OutputStream) {
        val localWs = database.getWorkspaceName()
        val senderWs = headerDecoded(request.headers, "x-kepler-todo-workspace")
        if (senderWs.isBlank() || senderWs != localWs.trim()) {
            writeJsonResponse(
                out, 409,
                JSONObject()
                    .put("success", false)
                    .put("message", "Workspace names do not match. Sender: \"$senderWs\", Receiver: \"$localWs\".")
            )
            return
        }

        val ctrl = IncomingController("in-${System.nanoTime()}")
        synchronized(incomingLock) {
            if (activeIncoming != null) {
                writeJsonResponse(
                    out, 409,
                    JSONObject().put("success", false).put("message", "Another transfer is already in progress on this device.")
                )
                return
            }
            activeIncoming = ctrl
        }

        val senderName = headerDecoded(request.headers, "x-kepler-todo-sender-name").ifBlank { "Nearby Device" }
        val senderPlatform = headerDecoded(request.headers, "x-kepler-todo-sender-platform")
        val totalBytes = request.headers["content-length"]?.toLongOrNull() ?: -1L
        var current = IncomingTransferState(
            id = ctrl.id,
            senderName = senderName,
            senderPlatform = senderPlatform,
            workspaceName = localWs,
            phase = IncomingPhase.PENDING,
            receivedBytes = 0,
            totalBytes = if (totalBytes > 0) totalBytes else 0,
            percent = -1,
            message = "$senderName wants to replace all tasks and projects in \"$localWs\".",
        )

        fun emit(state: IncomingTransferState) {
            current = state
            onIncoming(state)
        }

        var temp: File? = null
        try {
            emit(current)
            val approved = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { ctrl.decision.await() } ?: false
            if (!approved) {
                val msg = "Transfer was refused by the receiving device."
                emit(current.copy(phase = IncomingPhase.REFUSED, percent = 0, message = msg))
                writeJsonResponse(out, 403, JSONObject().put("success", false).put("message", msg))
                return
            }

            val tmp = database.newIncomingTempFile()
            temp = tmp
            emit(current.copy(phase = IncomingPhase.RECEIVING, percent = if (totalBytes > 0) 0 else -1, message = "Receiving SQLite database from $senderName..."))

            val buffer = ByteArray(64 * 1024)
            var written = 0L
            var lastPercent = -2
            var lastEmit = 0L
            java.io.FileOutputStream(tmp).use { fos ->
                while (true) {
                    if (totalBytes > 0) {
                        val remaining = totalBytes - written
                        if (remaining <= 0) break
                    }
                    val toRead = if (totalBytes > 0) minOf(buffer.size.toLong(), totalBytes - written).toInt() else buffer.size
                    val n = request.body.read(buffer, 0, toRead)
                    if (n <= 0) break
                    fos.write(buffer, 0, n)
                    written += n
                    val pct = if (totalBytes > 0) ((written * 100) / totalBytes).toInt().coerceIn(0, 100) else -1
                    val now = System.currentTimeMillis()
                    if (pct != lastPercent || now - lastEmit >= 120) {
                        lastPercent = pct
                        lastEmit = now
                        emit(current.copy(receivedBytes = written, percent = pct, message = "Receiving database from $senderName..."))
                    }
                }
                fos.flush()
            }
            if (totalBytes > 0 && written != totalBytes) {
                throw IllegalStateException("Transfer interrupted (received $written of $totalBytes bytes)")
            }

            emit(current.copy(phase = IncomingPhase.INSTALLING, receivedBytes = written, percent = -1, message = "Verifying & installing SQLite database..."))
            database.replaceDatabaseAtomically(tmp)
            temp = null
            emit(current.copy(phase = IncomingPhase.DONE, receivedBytes = written, percent = 100, message = "Database replaced cleanly from $senderName."))
            onDataReplaced()
            writeJsonResponse(
                out, 200,
                JSONObject()
                    .put("success", true)
                    .put("message", "Database received and replaced atomically.")
                    .put("bytes", written)
                    .put("targetWorkspaceName", localWs)
            )
        } catch (e: Exception) {
            val msg = e.message ?: "Transfer failed"
            emit(current.copy(phase = IncomingPhase.ERROR, percent = 0, message = msg))
            runCatching {
                writeJsonResponse(out, 500, JSONObject().put("success", false).put("message", msg))
            }
        } finally {
            temp?.delete()
            synchronized(incomingLock) {
                if (activeIncoming === ctrl) activeIncoming = null
            }
        }
    }

    fun acceptIncoming(id: String): Boolean {
        val ctrl = synchronized(incomingLock) { activeIncoming } ?: return false
        if (ctrl.id != id) return false
        return ctrl.decision.complete(true)
    }

    fun refuseIncoming(id: String): Boolean {
        val ctrl = synchronized(incomingLock) { activeIncoming } ?: return false
        if (ctrl.id != id) return false
        return ctrl.decision.complete(false)
    }

    // ------------------------------------------------------------ HTTP client

    fun cancelOutgoing() {
        cancelled.set(true)
        activeConnection?.disconnect()
    }

    suspend fun transferToAddress(host: String, port: Int = HTTP_PORT): TransferResult =
        transferToDevice(DeviceInfo("", host.trim(), "", database.getWorkspaceName(), host.trim(), port))

    suspend fun transferToDevice(device: DeviceInfo): TransferResult {
        cancelled.set(false)
        val host = device.address.trim().removePrefix("http://").trimEnd('/')
        if (host.isEmpty()) return TransferResult(false, "Target device address is required.")
        val port = if (device.port > 0) device.port else HTTP_PORT
        val localWs = database.getWorkspaceName()

        onProgress("verifying", 8, "Checking target device...")
        val target = try {
            val infoUrl = URL("http://$host:$port$INFO_PATH")
            val conn = (infoUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 20_000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode != 200) {
                    return TransferResult(false, "Target device returned HTTP ${conn.responseCode}.")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                DeviceInfo.fromJson(JSONObject(body))
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            onProgress("error", 0, e.message ?: "Could not reach target device.")
            return TransferResult(false, "Could not reach target device: ${e.message ?: "connection failed"}")
        }

        if (target.workspaceName.trim() != localWs.trim()) {
            val msg = "Workspace names do not match. This device: \"$localWs\", Target: \"${target.workspaceName}\"."
            onProgress("error", 0, msg)
            return TransferResult(false, msg)
        }

        onProgress("preparing", 25, "Creating consistent SQLite snapshot...")
        val snapshot = File(appContext.cacheDir, "kepler-todo-snap-${System.nanoTime()}.db")
        try {
            database.writeSnapshotTo(snapshot)
            val size = snapshot.length()
            onProgress("sending", 35, "Waiting for receiver approval...")
            val url = URL("http://$host:$port$TRANSFER_PATH")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 120_000
                setFixedLengthStreamingMode(size)
                setRequestProperty("Content-Type", "application/octet-stream")
                setRequestProperty("X-Kepler-Todo-Workspace", URLEncoder.encode(localWs, "UTF-8"))
                setRequestProperty("X-Kepler-Todo-Sender-Name", URLEncoder.encode(deviceName, "UTF-8"))
                setRequestProperty("X-Kepler-Todo-Sender-Platform", URLEncoder.encode(platform, "UTF-8"))
            }
            activeConnection = conn
            try {
                var sent = 0L
                var lastPct = -1
                conn.outputStream.use { output ->
                    snapshot.inputStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (cancelled.get()) throw java.io.IOException("Transfer cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            sent += n
                            val pct = if (size > 0) ((sent * 100) / size).toInt() else 0
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress("sending", 35 + pct * 60 / 100, "Sending database to target...")
                            }
                        }
                    }
                }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                val success = status == 200 && json?.optBoolean("success", false) == true
                val message = json?.optString("message").orEmpty().ifBlank {
                    if (success) "Synced cleanly to ${target.name}." else "Target rejected transfer (HTTP $status)"
                }
                val result = TransferResult(
                    success = success,
                    message = if (success) "Synced cleanly to ${target.name}." else message,
                    targetName = target.name,
                    targetWorkspaceName = target.workspaceName,
                    bytes = size,
                )
                if (success) onProgress("done", 100, result.message) else onProgress("error", 0, message)
                return result
            } catch (e: Exception) {
                val msg = e.message ?: "Transfer failed"
                onProgress("error", 0, msg)
                return TransferResult(false, "Transfer failed: $msg")
            } finally {
                conn.disconnect()
                activeConnection = null
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Could not create snapshot"
            onProgress("error", 0, msg)
            return TransferResult(false, msg)
        } finally {
            runCatching { snapshot.delete() }
        }
    }

    companion object {
        const val UDP_PORT = 53328
        const val HTTP_PORT = 53329
        const val DISCOVER_PROBE = "KEPLER_TODO_DISCOVER_V1"
        const val INFO_PATH = "/kepler-todo/info"
        const val TRANSFER_PATH = "/kepler-todo/transfer"
        const val PROTOCOL_VERSION = "1.0"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val APPROVAL_TIMEOUT_MS = 5 * 60 * 1000L
    }
}
