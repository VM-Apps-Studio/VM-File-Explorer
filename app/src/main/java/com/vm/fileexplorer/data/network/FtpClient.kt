package com.vm.fileexplorer.data.network

import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

data class FtpEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

class FtpClient : Closeable {
    private var controlSocket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null

    val isConnected: Boolean
        get() = controlSocket?.let { it.isConnected && !it.isClosed } == true

    suspend fun connect(
        host: String,
        port: Int = 21,
        user: String = "anonymous",
        pass: String = ""
    ): AppResult<String> = withContext(Dispatchers.IO) {
        try {
            close()
            val socket = Socket()
            socket.connect(InetSocketAddress(host.trim(), port), 10_000)
            socket.soTimeout = 15_000
            controlSocket = socket
            reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            val greeting = readResponse()
            if (greeting.first !in 200..299) {
                close()
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, greeting.second)
            }

            val userRes = sendCommand("USER ${user.ifBlank { "anonymous" }}")
            if (userRes.first == 331) {
                val passRes = sendCommand("PASS $pass")
                if (passRes.first !in 200..299) {
                    close()
                    return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, passRes.second)
                }
            } else if (userRes.first !in 200..299) {
                close()
                return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, userRes.second)
            }

            sendCommand("TYPE I")
            val pwd = pwdInternal()
            AppResult.Success(pwd)
        } catch (e: Exception) {
            close()
            AppResult.Failure(ErrorReason.IO_ERROR, e.message ?: "Connection failed")
        }
    }

    suspend fun listDirectory(dirPath: String): AppResult<List<FtpEntry>> = withContext(Dispatchers.IO) {
        try {
            val cleanDir = dirPath.ifBlank { "/" }
            val cwdRes = sendCommand("CWD $cleanDir")
            if (cwdRes.first !in 200..299) {
                return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, cwdRes.second)
            }
            val dataSocket = openPassiveSocket()
                ?: return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Could not open passive connection")
            val listRes = sendCommand("LIST")
            if (listRes.first !in listOf(125, 150)) {
                dataSocket.close()
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, listRes.second)
            }
            val entries = mutableListOf<FtpEntry>()
            dataSocket.use { ds ->
                BufferedReader(InputStreamReader(ds.getInputStream(), Charsets.UTF_8)).use { br ->
                    br.forEachLine { line ->
                        parseListLine(cleanDir, line)?.let { entries.add(it) }
                    }
                }
            }
            readResponse()
            val sorted = entries.sortedWith(compareByDescending<FtpEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            AppResult.Success(sorted)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message ?: "Failed to list directory")
        }
    }

    suspend fun downloadFile(remotePath: String, destFile: File): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            destFile.parentFile?.mkdirs()
            val dataSocket = openPassiveSocket()
                ?: return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Passive mode failed")
            val retrRes = sendCommand("RETR $remotePath")
            if (retrRes.first !in listOf(125, 150)) {
                dataSocket.close()
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, retrRes.second)
            }
            dataSocket.use { ds ->
                BufferedInputStream(ds.getInputStream()).use { input ->
                    BufferedOutputStream(FileOutputStream(destFile)).use { output ->
                        input.copyTo(output, 16 * 1024)
                    }
                }
            }
            val done = readResponse()
            if (done.first !in 200..299) {
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, done.second)
            }
            AppResult.Success(destFile)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message ?: "Download failed")
        }
    }

    suspend fun uploadStream(remotePath: String, input: InputStream): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val dataSocket = openPassiveSocket()
                ?: return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Passive mode failed")
            val storRes = sendCommand("STOR $remotePath")
            if (storRes.first !in listOf(125, 150)) {
                dataSocket.close()
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, storRes.second)
            }
            dataSocket.use { ds ->
                BufferedOutputStream(ds.getOutputStream()).use { output ->
                    input.copyTo(output, 16 * 1024)
                }
            }
            val done = readResponse()
            if (done.first !in 200..299) {
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, done.second)
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message ?: "Upload failed")
        }
    }

    suspend fun uploadFile(remotePath: String, localFile: File): AppResult<Unit> =
        FileInputStream(localFile).use { uploadStream(remotePath, it) }

    suspend fun makeDirectory(remotePath: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val res = sendCommand("MKD $remotePath")
            if (res.first in 200..299) AppResult.Success(Unit)
            else AppResult.Failure(ErrorReason.IO_ERROR, res.second)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun deleteEntry(entry: FtpEntry): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val cmd = if (entry.isDirectory) "RMD ${entry.path}" else "DELE ${entry.path}"
            val res = sendCommand(cmd)
            if (res.first in 200..299) AppResult.Success(Unit)
            else AppResult.Failure(ErrorReason.IO_ERROR, res.second)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    override fun close() {
        runCatching {
            if (controlSocket?.isClosed == false) {
                writer?.write("QUIT\r\n")
                writer?.flush()
            }
        }
        runCatching { reader?.close() }
        runCatching { writer?.close() }
        runCatching { controlSocket?.close() }
        reader = null
        writer = null
        controlSocket = null
    }

    private fun pwdInternal(): String {
        val res = sendCommand("PWD")
        val firstQuote = res.second.indexOf('"')
        val lastQuote = res.second.lastIndexOf('"')
        return if (firstQuote >= 0 && lastQuote > firstQuote) {
            res.second.substring(firstQuote + 1, lastQuote)
        } else "/"
    }

    private fun sendCommand(cmd: String): Pair<Int, String> {
        val w = writer ?: throw IllegalStateException("Not connected")
        w.write("$cmd\r\n")
        w.flush()
        return readResponse()
    }

    private fun readResponse(): Pair<Int, String> {
        val r = reader ?: throw IllegalStateException("Not connected")
        val firstLine = r.readLine() ?: throw IllegalStateException("Connection closed")
        val code = firstLine.take(3).toIntOrNull() ?: -1
        if (firstLine.length >= 4 && firstLine[3] == '-') {
            val sb = StringBuilder(firstLine)
            while (true) {
                val line = r.readLine() ?: break
                sb.append('\n').append(line)
                if (line.startsWith("$code ")) break
            }
            return code to sb.toString()
        }
        return code to firstLine
    }

    private fun openPassiveSocket(): Socket? {
        val res = sendCommand("PASV")
        if (res.first != 227) return null
        val start = res.second.indexOf('(')
        val end = res.second.indexOf(')', start + 1)
        if (start < 0 || end <= start) return null
        val nums = res.second.substring(start + 1, end).split(',').mapNotNull { it.trim().toIntOrNull() }
        if (nums.size < 6) return null
        val ip = "${nums[0]}.${nums[1]}.${nums[2]}.${nums[3]}"
        val port = (nums[4] shl 8) + nums[5]
        return Socket().apply {
            connect(InetSocketAddress(ip, port), 10_000)
            soTimeout = 20_000
        }
    }

    companion object {
        fun parseListLine(parentDir: String, rawLine: String): FtpEntry? {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("total ")) return null
            val parts = line.split(Regex("\\s+"), limit = 9)
            if (parts.size < 9) return null
            val perms = parts[0]
            val name = parts[8].trim()
            if (name == "." || name == "..") return null
            val isDir = perms.startsWith("d")
            val size = parts[4].toLongOrNull() ?: 0L
            val normalizedParent = if (parentDir.endsWith("/")) parentDir else "$parentDir/"
            return FtpEntry(
                name = name,
                path = "$normalizedParent$name",
                isDirectory = isDir,
                sizeBytes = size
            )
        }
    }
}
