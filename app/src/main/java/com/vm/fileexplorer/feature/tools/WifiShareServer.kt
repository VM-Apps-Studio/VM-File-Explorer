package com.vm.fileexplorer.feature.tools

import com.vm.fileexplorer.core.common.AppLogger
import com.vm.fileexplorer.core.ui.components.FileFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

class WifiShareServer(
    private val rootDir: File,
    private val preferredPort: Int = 8080
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    var activePort: Int = preferredPort
        private set

    fun start(scope: CoroutineScope): Boolean {
        if (serverSocket != null) return true
        return try {
            val socket = runCatching { ServerSocket(preferredPort) }
                .getOrElse { ServerSocket(0) }
            serverSocket = socket
            activePort = socket.localPort
            acceptJob = scope.launch(Dispatchers.IO) {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) { handleClient(client) }
                }
            }
            true
        } catch (e: Exception) {
            AppLogger.e("WifiShareServer", "Failed to start HTTP server", e)
            false
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                sendText(s.getOutputStream(), "405 Method Not Allowed", "Method Not Allowed")
                return
            }

            val rawPath = parts[1].substringBefore('?')
            val decodedRel = URLDecoder.decode(rawPath, "UTF-8").trimStart('/')
            val target = if (decodedRel.isEmpty()) rootDir else File(rootDir, decodedRel)
            val canonicalRoot = rootDir.canonicalPath
            val canonicalTarget = target.canonicalPath

            if (!canonicalTarget.startsWith(canonicalRoot)) {
                sendText(s.getOutputStream(), "403 Forbidden", "Access Denied")
                return
            }

            if (!target.exists()) {
                sendText(s.getOutputStream(), "404 Not Found", "Not Found")
                return
            }

            val out = s.getOutputStream()
            if (target.isDirectory) {
                val html = buildDirectoryHtml(target, decodedRel)
                val bytes = html.toByteArray(Charsets.UTF_8)
                out.write(
                    ("HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/html; charset=UTF-8\r\n" +
                        "Content-Length: ${bytes.size}\r\n" +
                        "Connection: close\r\n\r\n").toByteArray()
                )
                out.write(bytes)
                out.flush()
            } else {
                val len = target.length()
                val safeName = target.name.replace("\"", "_")
                out.write(
                    ("HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/octet-stream\r\n" +
                        "Content-Disposition: attachment; filename=\"$safeName\"\r\n" +
                        "Content-Length: $len\r\n" +
                        "Connection: close\r\n\r\n").toByteArray()
                )
                BufferedInputStream(FileInputStream(target)).use { bis ->
                    val buf = ByteArray(64 * 1024)
                    var read = bis.read(buf)
                    while (read > 0) {
                        out.write(buf, 0, read)
                        read = bis.read(buf)
                    }
                }
                out.flush()
            }
        }
    }

    private fun buildDirectoryHtml(dir: File, relPath: String): String {
        val children = dir.listFiles()?.sortedWith(
            compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }
        ).orEmpty()

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        sb.append("<title>VM File Explorer</title>")
        sb.append("<style>body{font-family:system-ui,sans-serif;max-width:860px;margin:24px auto;padding:0 16px;background:#f7f9fc;color:#1b1f24}")
        sb.append("h2{color:#1F5FBF}a{text-decoration:none;color:#1F5FBF}table{width:100%;border-collapse:collapse;background:#fff;border-radius:8px;overflow:hidden}")
        sb.append("th,td{padding:10px 12px;border-bottom:1px solid #e5e7eb;text-align:left}tr:hover{background:#f1f5f9}</style></head><body>")
        sb.append("<h2>VM File Explorer — /${escapeHtml(relPath)}</h2>")

        if (relPath.isNotEmpty()) {
            val parent = relPath.substringBeforeLast('/', "")
            val parentHref = if (parent.isEmpty()) "/" else "/${encodePath(parent)}"
            sb.append("<p><a href=\"$parentHref\">⬆ Parent Folder</a></p>")
        }

        sb.append("<table><tr><th>Name</th><th>Size</th></tr>")
        for (child in children) {
            if (child.name.startsWith(".")) continue
            val childRel = if (relPath.isEmpty()) child.name else "$relPath/${child.name}"
            val href = "/${encodePath(childRel)}"
            val label = if (child.isDirectory) "📁 ${escapeHtml(child.name)}/" else "📄 ${escapeHtml(child.name)}"
            val size = if (child.isDirectory) "—" else FileFormatters.formatBytes(child.length())
            sb.append("<tr><td><a href=\"$href\">$label</a></td><td>$size</td></tr>")
        }
        sb.append("</table></body></html>")
        return sb.toString()
    }

    private fun sendText(out: OutputStream, status: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        out.write(
            ("HTTP/1.1 $status\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray()
        )
        out.write(bytes)
        out.flush()
    }

    private fun encodePath(relPath: String): String =
        relPath.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    companion object {
        fun getLocalIpAddress(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank()) return@runCatching host
                    }
                }
            }
            null
        }.getOrNull()
    }
}
