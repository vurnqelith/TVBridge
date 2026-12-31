package com.tvbridge.launcher.installer

import android.content.Context
import com.tvbridge.launcher.data.ReceivedApk
import com.tvbridge.launcher.data.ServerState
import com.tvbridge.launcher.util.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Lightweight embedded HTTP server running on port 8899 using plain ServerSocket.
 * Lets users upload APK files directly from a phone or PC browser over local Wi-Fi,
 * streaming multipart payloads directly to disk to stay memory-safe on low-RAM TV boxes.
 */
class WirelessApkServer(
    private val context: Context,
    private val installerManager: ApkInstallerManager,
    private val port: Int = DEFAULT_PORT
) {

    companion object {
        const val DEFAULT_PORT = 8899
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val UPLOAD_DIR_NAME = "apks"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var acceptJob: Job? = null
    private var serverSocket: ServerSocket? = null

    private val _state = MutableStateFlow(ServerState(port = port))
    val state: StateFlow<ServerState> = _state.asStateFlow()

    private val uploadDir: File by lazy {
        File(context.filesDir, UPLOAD_DIR_NAME).apply { mkdirs() }
    }

    fun start() {
        if (_state.value.isRunning) return
        val ip = NetworkUtils.getLocalIpAddress()
        if (ip == null) {
            _state.update {
                it.copy(
                    isRunning = false,
                    errorMessage = "No active Wi-Fi or Ethernet network found. Connect your TV to your LAN first.",
                    statusMessage = "Network unavailable"
                )
            }
            return
        }

        val existingApks = loadExistingUploadedApks()
        runCatching {
            val socket = ServerSocket(port, 16, InetAddress.getByName("0.0.0.0"))
            serverSocket = socket
            val url = "http://$ip:$port"
            val qr = QrCodeGenerator.generateQrBitmap(url, sizePx = 420)

            _state.value = ServerState(
                isRunning = true,
                port = port,
                serverUrl = url,
                qrBitmap = qr,
                receivedApks = existingApks,
                statusMessage = "Ready — scan QR code or open $url on your phone/PC",
                errorMessage = null
            )

            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        launch { handleClient(client) }
                    } catch (_: SocketException) {
                        break
                    } catch (_: Exception) {
                        // Keep serving subsequent clients
                    }
                }
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isRunning = false,
                    errorMessage = "Could not start server on port $port: ${err.localizedMessage}",
                    statusMessage = "Server failed to start"
                )
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.update {
            it.copy(
                isRunning = false,
                serverUrl = null,
                activeUploadName = null,
                statusMessage = "Server stopped"
            )
        }
    }

    fun removeUploadedApk(apk: ReceivedApk) {
        runCatching { File(apk.filePath).delete() }
        _state.update { current ->
            current.copy(receivedApks = current.receivedApks.filterNot { it.id == apk.id })
        }
    }

    private fun loadExistingUploadedApks(): List<ReceivedApk> {
        return uploadDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val (label, pkg, ver) = installerManager.inspectApkMetadata(file)
                ReceivedApk(
                    id = UUID.nameUUIDFromBytes(file.absolutePath.toByteArray()).toString(),
                    fileName = file.name,
                    filePath = file.absolutePath,
                    sizeBytes = file.length(),
                    receivedAtMillis = file.lastModified(),
                    appLabel = label,
                    packageName = pkg,
                    versionName = ver
                )
            }
            ?: emptyList()
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 60_000
            val input = BufferedInputStream(client.getInputStream(), 64 * 1024)
            val output = client.getOutputStream()

            val headerBlock = readHeaders(input) ?: return
            val lines = headerBlock.split("\r\n")
            val requestLine = lines.firstOrNull() ?: return
            val requestParts = requestLine.split(" ")
            if (requestParts.size < 2) return

            val method = requestParts[0].uppercase()
            val path = requestParts[1].substringBefore('?')

            val headers = mutableMapOf<String, String>()
            for (i in 1 until lines.size) {
                val idx = lines[i].indexOf(':')
                if (idx > 0) {
                    val key = lines[i].substring(0, idx).trim().lowercase()
                    val value = lines[i].substring(idx + 1).trim()
                    headers[key] = value
                }
            }

            when {
                method == "GET" && (path == "/" || path == "/index.html") -> {
                    sendResponse(output, "200 OK", "text/html; charset=utf-8", buildUploadHtml().toByteArray(StandardCharsets.UTF_8))
                }

                method == "GET" && path == "/api/apks" -> {
                    val json = JSONArray().apply {
                        _state.value.receivedApks.forEach { apk ->
                            put(
                                JSONObject()
                                    .put("name", apk.fileName)
                                    .put("label", apk.appLabel ?: apk.fileName)
                                    .put("size", NetworkUtils.formatByteSize(apk.sizeBytes))
                                    .put("version", apk.versionName ?: "")
                            )
                        }
                    }.toString()
                    sendResponse(output, "200 OK", "application/json", json.toByteArray(StandardCharsets.UTF_8))
                }

                method == "POST" && path == "/upload" -> {
                    handleMultipartUpload(input, output, headers)
                }

                method == "OPTIONS" -> {
                    sendResponse(output, "204 No Content", "text/plain", ByteArray(0))
                }

                else -> {
                    sendResponse(output, "404 Not Found", "text/plain", "Not Found".toByteArray(StandardCharsets.UTF_8))
                }
            }
        }
    }

    private fun handleMultipartUpload(
        input: BufferedInputStream,
        output: OutputStream,
        headers: Map<String, String>
    ) {
        val contentType = headers["content-type"] ?: ""
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val boundaryToken = contentType.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("boundary=", ignoreCase = true) }
            ?.substringAfter("=")
            ?.trim('"')

        if (boundaryToken.isNullOrBlank()) {
            sendJsonError(output, "400 Bad Request", "Invalid multipart upload header.")
            return
        }

        val closingBoundaryBytes = "\r\n--$boundaryToken".toByteArray(StandardCharsets.ISO_8859_1)

        // Wrap body reads so we never read past Content-Length if provided
        val bodyStream = if (contentLength > 0L) {
            BoundedInputStream(input, contentLength)
        } else {
            input
        }

        val partResult = runCatching {
            saveUploadedPart(bodyStream, boundaryToken, closingBoundaryBytes)
        }.getOrElse { err ->
            _state.update {
                it.copy(
                    activeUploadName = null,
                    statusMessage = "Upload failed: ${err.localizedMessage}"
                )
            }
            sendJsonError(output, "500 Internal Server Error", err.localizedMessage ?: "Upload failed.")
            return
        }

        if (partResult == null) {
            _state.update { it.copy(activeUploadName = null) }
            sendJsonError(output, "400 Bad Request", "No .apk file found in upload request.")
            return
        }

        val (savedFile, uploadedName) = partResult
        val (label, pkg, ver) = installerManager.inspectApkMetadata(savedFile)
        val received = ReceivedApk(
            id = UUID.randomUUID().toString(),
            fileName = uploadedName,
            filePath = savedFile.absolutePath,
            sizeBytes = savedFile.length(),
            receivedAtMillis = System.currentTimeMillis(),
            appLabel = label,
            packageName = pkg,
            versionName = ver
        )

        _state.update { current ->
            current.copy(
                activeUploadName = null,
                receivedApks = listOf(received) + current.receivedApks.filterNot { it.filePath == savedFile.absolutePath },
                statusMessage = "Received ${label ?: uploadedName} (${NetworkUtils.formatByteSize(savedFile.length())}) — ready to install!"
            )
        }

        val responseJson = JSONObject()
            .put("ok", true)
            .put("fileName", uploadedName)
            .put("label", label ?: uploadedName)
            .put("size", NetworkUtils.formatByteSize(savedFile.length()))
            .put("packageName", pkg ?: "")
            .toString()

        sendResponse(output, "200 OK", "application/json", responseJson.toByteArray(StandardCharsets.UTF_8))
    }

    /**
     * Streams the multipart file part straight to disk while watching for the closing boundary marker.
     */
    private fun saveUploadedPart(
        input: InputStream,
        boundary: String,
        closingBoundary: ByteArray
    ): Pair<File, String>? {
        val buffered = BufferedInputStream(input, 64 * 1024)
        var detectedFileName: String? = null

        // Advance through initial part headers until we find a file field
        while (true) {
            val line = readLineBytes(buffered) ?: return null
            val text = line.toString(StandardCharsets.UTF_8).trimEnd('\r', '\n')
            if (text.startsWith("--$boundary--")) return null
            if (text.startsWith("--$boundary")) {
                val partHeaders = mutableListOf<String>()
                while (true) {
                    val hLine = readLineBytes(buffered) ?: return null
                    val hText = hLine.toString(StandardCharsets.UTF_8).trimEnd('\r', '\n')
                    if (hText.isEmpty()) break
                    partHeaders.add(hText)
                }
                val disposition = partHeaders.firstOrNull {
                    it.startsWith("Content-Disposition", ignoreCase = true)
                }
                val filename = disposition?.let { extractFilename(it) }
                if (!filename.isNullOrBlank()) {
                    detectedFileName = sanitizeApkName(filename)
                    break
                }
            }
        }

        val safeName = detectedFileName ?: return null
        _state.update {
            it.copy(
                activeUploadName = safeName,
                statusMessage = "Receiving $safeName…"
            )
        }

        val targetFile = File(uploadDir, "${System.currentTimeMillis()}_$safeName")
        val tailBuffer = ByteArray(closingBoundary.size)
        var tailLength = 0

        FileOutputStream(targetFile).use { fos ->
            val readBuf = ByteArray(32 * 1024)
            var foundEnd = false
            while (!foundEnd) {
                val n = buffered.read(readBuf)
                if (n == -1) break

                val combined = ByteArray(tailLength + n)
                if (tailLength > 0) {
                    System.arraycopy(tailBuffer, 0, combined, 0, tailLength)
                }
                System.arraycopy(readBuf, 0, combined, tailLength, n)

                val matchIndex = indexOfBytes(combined, closingBoundary)
                if (matchIndex >= 0) {
                    fos.write(combined, 0, matchIndex)
                    foundEnd = true
                } else {
                    val safeWriteLen = (combined.size - closingBoundary.size).coerceAtLeast(0)
                    if (safeWriteLen > 0) {
                        fos.write(combined, 0, safeWriteLen)
                    }
                    tailLength = combined.size - safeWriteLen
                    System.arraycopy(combined, safeWriteLen, tailBuffer, 0, tailLength)
                }
            }
            fos.flush()
        }

        if (targetFile.length() == 0L) {
            targetFile.delete()
            return null
        }
        return targetFile to safeName
    }

    private fun readHeaders(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        var matched = 0
        val target = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
        while (out.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) break
            out.write(b)
            if (b.toByte() == target[matched]) {
                matched++
                if (matched == target.size) {
                    return out.toString(StandardCharsets.ISO_8859_1.name()).trimEnd('\r', '\n')
                }
            } else {
                matched = if (b.toByte() == target[0]) 1 else 0
            }
        }
        return null
    }

    private fun readLineBytes(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1) {
            out.write(b)
            if (b == '\n'.code) break
            b = input.read()
        }
        return out.toByteArray()
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val limit = haystack.size - needle.size
        outer@ for (i in 0..limit) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun extractFilename(contentDisposition: String): String? {
        val match = Regex("filename=\"([^\"]+)\"").find(contentDisposition)
            ?: Regex("filename=([^;\\s]+)").find(contentDisposition)
        return match?.groupValues?.getOrNull(1)?.substringAfterLast('/')?.substringAfterLast('\\')
    }

    private fun sanitizeApkName(name: String): String {
        val cleaned = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
    }

    private fun sendJsonError(output: OutputStream, status: String, message: String) {
        val json = JSONObject().put("ok", false).put("error", message).toString()
        sendResponse(output, status, "application/json", json.toByteArray(StandardCharsets.UTF_8))
    }

    private fun sendResponse(output: OutputStream, status: String, contentType: String, body: ByteArray) {
        val headers = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(StandardCharsets.ISO_8859_1))
        if (body.isNotEmpty()) output.write(body)
        output.flush()
    }

    private fun buildUploadHtml(): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>TVBridge Wireless APK Transfer</title>
          <style>
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
              background: radial-gradient(circle at top right, #152242, #070b14 60%);
              color: #f3f7ff;
              min-height: 100vh;
              display: flex;
              align-items: center;
              justify-content: center;
              padding: 20px;
            }
            .card {
              width: 100%;
              max-width: 520px;
              background: rgba(19, 27, 46, 0.94);
              border: 1px solid rgba(0, 229, 255, 0.3);
              border-radius: 20px;
              padding: 28px;
              box-shadow: 0 24px 60px rgba(0, 0, 0, 0.55);
            }
            .brand { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
            .badge {
              background: linear-gradient(135deg, #00e5ff, #7c4dff);
              color: #070b14; font-weight: 800; font-size: 13px;
              padding: 5px 10px; border-radius: 8px; letter-spacing: 0.6px;
            }
            h1 { font-size: 22px; font-weight: 700; }
            p.sub { color: #99a7c2; font-size: 14px; margin-bottom: 22px; }
            .drop {
              border: 2px dashed rgba(0, 229, 255, 0.45);
              border-radius: 16px;
              padding: 34px 20px;
              text-align: center;
              cursor: pointer;
              background: rgba(0, 229, 255, 0.04);
              transition: border-color 0.2s, background 0.2s;
            }
            .drop.drag { border-color: #00e5ff; background: rgba(0, 229, 255, 0.14); }
            .drop input { display: none; }
            .drop-title { font-size: 16px; font-weight: 600; margin-bottom: 6px; }
            .drop-hint { font-size: 13px; color: #99a7c2; }
            .btn {
              margin-top: 18px; width: 100%; border: none; border-radius: 12px;
              background: linear-gradient(135deg, #00e5ff, #5c6bc0);
              color: #070b14; font-size: 15px; font-weight: 700;
              padding: 13px 16px; cursor: pointer;
            }
            .btn:disabled { opacity: 0.45; cursor: not-allowed; }
            .progress-wrap { margin-top: 18px; display: none; }
            .bar-bg { width: 100%; height: 10px; border-radius: 99px; background: #0d1426; overflow: hidden; }
            .bar-fill { width: 0%; height: 100%; background: linear-gradient(90deg, #00e5ff, #00e676); transition: width 0.12s; }
            .status { margin-top: 10px; font-size: 13px; color: #99a7c2; text-align: center; }
            .status.ok { color: #00e676; }
            .status.err { color: #ff5252; }
            .list { margin-top: 22px; border-top: 1px solid rgba(255,255,255,0.08); padding-top: 14px; }
            .list h2 { font-size: 13px; text-transform: uppercase; letter-spacing: 1px; color: #99a7c2; margin-bottom: 10px; }
            .item {
              display: flex; justify-content: space-between; align-items: center;
              background: rgba(9, 13, 22, 0.7); border-radius: 10px; padding: 10px 12px; margin-bottom: 8px;
              font-size: 13px;
            }
            .item span.sz { color: #00e5ff; font-weight: 600; }
          </style>
        </head>
        <body>
          <div class="card">
            <div class="brand">
              <span class="badge">TVBRIDGE</span>
              <h1>Send APK to TV</h1>
            </div>
            <p class="sub">Upload any Android phone or tablet <strong>.apk</strong> straight to your Android TV over local Wi-Fi.</p>
            <label class="drop" id="dropZone">
              <input type="file" id="apkInput" accept=".apk,application/vnd.android.package-archive" />
              <div class="drop-title" id="dropTitle">Tap to choose an APK file</div>
              <div class="drop-hint">or drag &amp; drop it here</div>
            </label>
            <button class="btn" id="uploadBtn" disabled>Send to TV</button>
            <div class="progress-wrap" id="progressWrap">
              <div class="bar-bg"><div class="bar-fill" id="barFill"></div></div>
              <div class="status" id="statusText">Ready</div>
            </div>
            <div class="list">
              <h2>Sent to TV</h2>
              <div id="apkList"><div class="drop-hint">No APKs uploaded yet.</div></div>
            </div>
          </div>
          <script>
            const dropZone = document.getElementById('dropZone');
            const apkInput = document.getElementById('apkInput');
            const dropTitle = document.getElementById('dropTitle');
            const uploadBtn = document.getElementById('uploadBtn');
            const progressWrap = document.getElementById('progressWrap');
            const barFill = document.getElementById('barFill');
            const statusText = document.getElementById('statusText');
            const apkList = document.getElementById('apkList');
            let selectedFile = null;

            function setFile(file) {
              if (!file) return;
              selectedFile = file;
              dropTitle.textContent = file.name + ' (' + (file.size / 1048576).toFixed(1) + ' MB)';
              uploadBtn.disabled = false;
            }

            apkInput.addEventListener('change', (e) => setFile(e.target.files[0]));
            dropZone.addEventListener('dragover', (e) => { e.preventDefault(); dropZone.classList.add('drag'); });
            dropZone.addEventListener('dragleave', () => dropZone.classList.remove('drag'));
            dropZone.addEventListener('drop', (e) => {
              e.preventDefault();
              dropZone.classList.remove('drag');
              setFile(e.dataTransfer.files[0]);
            });

            uploadBtn.addEventListener('click', () => {
              if (!selectedFile) return;
              progressWrap.style.display = 'block';
              statusText.className = 'status';
              statusText.textContent = 'Uploading…';
              barFill.style.width = '0%';
              uploadBtn.disabled = true;

              const form = new FormData();
              form.append('apk', selectedFile);
              const xhr = new XMLHttpRequest();
              xhr.open('POST', '/upload', true);
              xhr.upload.onprogress = (e) => {
                if (e.lengthComputable) {
                  const pct = Math.round((e.loaded / e.total) * 100);
                  barFill.style.width = pct + '%';
                  statusText.textContent = 'Uploading ' + pct + '%…';
                }
              };
              xhr.onload = () => {
                try {
                  const res = JSON.parse(xhr.responseText);
                  if (xhr.status === 200 && res.ok) {
                    barFill.style.width = '100%';
                    statusText.className = 'status ok';
                    statusText.textContent = 'Sent "' + res.label + '" to TV! Press Install on your TV.';
                    refreshList();
                  } else {
                    statusText.className = 'status err';
                    statusText.textContent = res.error || 'Upload failed.';
                  }
                } catch (_) {
                  statusText.className = 'status err';
                  statusText.textContent = 'Unexpected server response.';
                }
                uploadBtn.disabled = false;
              };
              xhr.onerror = () => {
                statusText.className = 'status err';
                statusText.textContent = 'Network error during upload.';
                uploadBtn.disabled = false;
              };
              xhr.send(form);
            });

            function refreshList() {
              fetch('/api/apks').then(r => r.json()).then(items => {
                if (!items.length) {
                  apkList.innerHTML = '<div class="drop-hint">No APKs uploaded yet.</div>';
                  return;
                }
                apkList.innerHTML = items.map(i =>
                  '<div class="item"><span>' + escapeHtml(i.label) + '</span><span class="sz">' + escapeHtml(i.size) + '</span></div>'
                ).join('');
              }).catch(() => {});
            }

            function escapeHtml(str) {
              return String(str).replace(/[&<>"']/g, s => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[s]));
            }
            refreshList();
          </script>
        </body>
        </html>
    """.trimIndent()

    private class BoundedInputStream(
        private val delegate: InputStream,
        private var remaining: Long
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = delegate.read()
            if (b != -1) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n > 0) remaining -= n
            return n
        }
    }
}
