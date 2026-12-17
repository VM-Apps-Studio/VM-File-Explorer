package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.media.MediaScannerConnection
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultItem(
    val id: String,
    val originalPath: String,
    val originalName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val hiddenAtMs: Long,
    val vaultRelPath: String
)

class PrivacyVaultManager(private val context: Context) {

    private val vaultRoot: File
        get() = File(context.filesDir, ".vm_vault").apply { mkdirs() }

    private val vaultDataDir: File
        get() = File(vaultRoot, "data").apply { mkdirs() }

    private val indexFile: File
        get() = File(vaultRoot, "index.json")

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptFile(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        val key = getOrCreateMasterKey()
        val buffer = ByteArray(CHUNK_SIZE)
        BufferedInputStream(FileInputStream(src)).use { input ->
            DataOutputStream(BufferedOutputStream(FileOutputStream(dst))).use { output ->
                output.write(MAGIC_HEADER)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, key)
                    val iv = cipher.iv
                    val encrypted = cipher.doFinal(buffer, 0, read)
                    output.writeByte(iv.size)
                    output.write(iv)
                    output.writeInt(encrypted.size)
                    output.write(encrypted)
                }
            }
        }
    }

    private fun decryptFile(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        val key = getOrCreateMasterKey()
        DataInputStream(BufferedInputStream(FileInputStream(src))).use { input ->
            val header = ByteArray(MAGIC_HEADER.size)
            input.readFully(header)
            require(header.contentEquals(MAGIC_HEADER)) { "Invalid encrypted file format" }
            BufferedOutputStream(FileOutputStream(dst)).use { output ->
                while (input.available() > 0) {
                    val ivLen = input.readUnsignedByte()
                    val iv = ByteArray(ivLen)
                    input.readFully(iv)
                    val encLen = input.readInt()
                    val encrypted = ByteArray(encLen)
                    input.readFully(encrypted)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                    val plain = cipher.doFinal(encrypted)
                    output.write(plain)
                }
            }
        }
    }

    private fun readIndex(): MutableList<VaultItem> {
        if (!indexFile.exists()) return mutableListOf()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        VaultItem(
                            id = obj.getString("id"),
                            originalPath = obj.getString("originalPath"),
                            originalName = obj.getString("originalName"),
                            isDirectory = obj.getBoolean("isDirectory"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            itemCount = obj.optInt("itemCount", 1),
                            hiddenAtMs = obj.optLong("hiddenAtMs", 0L),
                            vaultRelPath = obj.getString("vaultRelPath")
                        )
                    )
                }
            }.toMutableList()
        }.getOrDefault(mutableListOf())
    }

    private fun writeIndex(items: List<VaultItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("originalPath", item.originalPath)
                    put("originalName", item.originalName)
                    put("isDirectory", item.isDirectory)
                    put("sizeBytes", item.sizeBytes)
                    put("itemCount", item.itemCount)
                    put("hiddenAtMs", item.hiddenAtMs)
                    put("vaultRelPath", item.vaultRelPath)
                }
            )
        }
        indexFile.writeText(arr.toString())
    }

    private fun notifyMediaScanner(paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }

    private inline fun <T> runCatchingResult(block: () -> T): AppResult<T> = try {
        AppResult.Success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        AppResult.Failure(ErrorReason.IO_ERROR, e.message)
    }

    suspend fun listVaultItems(): AppResult<List<VaultItem>> = withContext(Dispatchers.IO) {
        runCatchingResult {
            readIndex().sortedByDescending { it.hiddenAtMs }
        }
    }

    suspend fun hideItems(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            val index = readIndex()
            val scannedPaths = mutableListOf<String>()
            var hiddenCount = 0
            val total = paths.size

            paths.forEachIndexed { idx, path ->
                val src = File(path)
                if (!src.exists()) return@forEachIndexed
                onProgress(FileOperationProgress(src.name, idx, total))

                val id = UUID.randomUUID().toString()
                if (src.isDirectory) {
                    val destDir = File(vaultDataDir, id).apply { mkdirs() }
                    var totalBytes = 0L
                    var fileCount = 0
                    val emptyDirs = JSONArray()

                    var allEncrypted = true
                    src.walkTopDown().forEach { entry ->
                        val rel = entry.relativeTo(src).path
                        if (entry.isDirectory) {
                            if (rel.isNotEmpty() && (entry.list()?.isEmpty() == true)) {
                                emptyDirs.put(rel)
                            }
                        } else {
                            totalBytes += entry.length()
                            fileCount++
                            scannedPaths.add(entry.absolutePath)
                            val outEnc = File(destDir, "$rel.vmv")
                            encryptFile(entry, outEnc)
                            if (!outEnc.exists() || outEnc.length() < MAGIC_HEADER.size) {
                                allEncrypted = false
                            }
                        }
                    }
                    if (!allEncrypted) {
                        destDir.deleteRecursively()
                        throw IllegalStateException("Encryption verification failed for ${src.name}")
                    }
                    if (emptyDirs.length() > 0) {
                        File(destDir, ".empty_dirs.json").writeText(emptyDirs.toString())
                    }
                    src.deleteRecursively()
                    index.add(
                        VaultItem(
                            id = id,
                            originalPath = src.absolutePath,
                            originalName = src.name,
                            isDirectory = true,
                            sizeBytes = totalBytes,
                            itemCount = fileCount,
                            hiddenAtMs = System.currentTimeMillis(),
                            vaultRelPath = id
                        )
                    )
                    hiddenCount++
                } else {
                    val relName = "$id.vmv"
                    val destFile = File(vaultDataDir, relName)
                    val size = src.length()
                    encryptFile(src, destFile)
                    if (!destFile.exists() || destFile.length() < MAGIC_HEADER.size) {
                        destFile.delete()
                        throw IllegalStateException("Encryption verification failed for ${src.name}")
                    }
                    scannedPaths.add(src.absolutePath)
                    src.delete()
                    index.add(
                        VaultItem(
                            id = id,
                            originalPath = src.absolutePath,
                            originalName = src.name,
                            isDirectory = false,
                            sizeBytes = size,
                            itemCount = 1,
                            hiddenAtMs = System.currentTimeMillis(),
                            vaultRelPath = relName
                        )
                    )
                    hiddenCount++
                }
                onProgress(FileOperationProgress(src.name, idx + 1, total))
            }

            writeIndex(index)
            notifyMediaScanner(scannedPaths)
            hiddenCount
        }
    }

    suspend fun unhideItems(
        items: List<VaultItem>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            val index = readIndex()
            val scannedPaths = mutableListOf<String>()
            var restored = 0
            val total = items.size

            items.forEachIndexed { idx, item ->
                onProgress(FileOperationProgress(item.originalName, idx, total))
                val stored = File(vaultDataDir, item.vaultRelPath)
                if (!stored.exists()) {
                    index.removeAll { it.id == item.id }
                    return@forEachIndexed
                }

                val targetBase = resolveUniqueTarget(File(item.originalPath), item.isDirectory)
                if (item.isDirectory) {
                    targetBase.mkdirs()
                    val emptyDirsFile = File(stored, ".empty_dirs.json")
                    if (emptyDirsFile.exists()) {
                        runCatching {
                            val arr = JSONArray(emptyDirsFile.readText())
                            for (i in 0 until arr.length()) {
                                File(targetBase, arr.getString(i)).mkdirs()
                            }
                        }
                    }
                    var allDecrypted = true
                    stored.walkTopDown()
                        .filter { it.isFile && it.name != ".empty_dirs.json" && it.name.endsWith(".vmv") }
                        .forEach { encFile ->
                            val rel = encFile.relativeTo(stored).path.removeSuffix(".vmv")
                            val outFile = File(targetBase, rel)
                            decryptFile(encFile, outFile)
                            if (!outFile.exists()) allDecrypted = false
                            scannedPaths.add(outFile.absolutePath)
                        }
                    if (!allDecrypted) throw IllegalStateException("Decryption verification failed for ${item.originalName}")
                    stored.deleteRecursively()
                } else {
                    targetBase.parentFile?.mkdirs()
                    decryptFile(stored, targetBase)
                    if (!targetBase.exists()) throw IllegalStateException("Decryption verification failed for ${item.originalName}")
                    scannedPaths.add(targetBase.absolutePath)
                    stored.delete()
                }

                index.removeAll { it.id == item.id }
                restored++
                onProgress(FileOperationProgress(item.originalName, idx + 1, total))
            }

            writeIndex(index)
            notifyMediaScanner(scannedPaths)
            restored
        }
    }

    suspend fun deleteVaultItemsPermanently(items: List<VaultItem>): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            val index = readIndex()
            var deleted = 0
            items.forEach { item ->
                val stored = File(vaultDataDir, item.vaultRelPath)
                if (stored.exists()) {
                    if (stored.isDirectory) stored.deleteRecursively() else stored.delete()
                }
                if (index.removeAll { it.id == item.id }) deleted++
            }
            writeIndex(index)
            deleted
        }
    }

    suspend fun decryptToCacheForPreview(item: VaultItem, cacheDir: File): AppResult<File> = withContext(Dispatchers.IO) {
        runCatchingResult {
            require(!item.isDirectory) { "Cannot preview a directory directly" }
            val previewDir = File(cacheDir, "vm_vault_preview").apply { mkdirs() }
            val outFile = File(previewDir, "${item.id}_${item.originalName}")
            val stored = File(vaultDataDir, item.vaultRelPath)
            decryptFile(stored, outFile)
            outFile
        }
    }

    fun clearPreviewCache(cacheDir: File) {
        runCatching {
            File(cacheDir, "vm_vault_preview").deleteRecursively()
        }
    }

    suspend fun lockFolders(
        folderPaths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            var lockedCount = 0
            val scannedPaths = mutableListOf<String>()
            val total = folderPaths.size

            folderPaths.forEachIndexed { idx, path ->
                val dir = File(path)
                if (!dir.exists() || !dir.isDirectory || isFolderLocked(dir)) return@forEachIndexed
                onProgress(FileOperationProgress(dir.name, idx, total))

                val files = dir.walkTopDown()
                    .filter { it.isFile && it.name != LOCK_META_FILE && it.name != ".nomedia" }
                    .toList()
                val emptyDirs = dir.walkTopDown()
                    .filter { it.isDirectory && it != dir && (it.list()?.isEmpty() == true) }
                    .map { it.relativeTo(dir).path }
                    .toList()

                val entriesJson = JSONArray()
                files.forEach { file ->
                    val rel = file.relativeTo(dir).path
                    val blobName = "${UUID.randomUUID()}.vmlock"
                    val blobFile = File(dir, blobName)
                    encryptFile(file, blobFile)
                    scannedPaths.add(file.absolutePath)
                    file.delete()
                    entriesJson.put(
                        JSONObject().apply {
                            put("relPath", rel)
                            put("blobName", blobName)
                        }
                    )
                }

                // Clean up now-empty subdirectories so original folder structure stays private
                dir.listFiles()?.forEach { child ->
                    if (child.isDirectory) child.deleteRecursively()
                }

                val emptyDirsJson = JSONArray().apply { emptyDirs.forEach { put(it) } }
                val meta = JSONObject().apply {
                    put("version", 1)
                    put("lockedAtMs", System.currentTimeMillis())
                    put("entries", entriesJson)
                    put("emptyDirs", emptyDirsJson)
                }
                File(dir, LOCK_META_FILE).writeText(meta.toString())
                File(dir, ".nomedia").apply { if (!exists()) createNewFile() }

                lockedCount++
                onProgress(FileOperationProgress(dir.name, idx + 1, total))
            }

            notifyMediaScanner(scannedPaths)
            lockedCount
        }
    }

    suspend fun unlockFolder(
        folderPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            val dir = File(folderPath)
            val metaFile = File(dir, LOCK_META_FILE)
            require(dir.isDirectory && metaFile.exists()) { "Folder is not locked" }

            val meta = JSONObject(metaFile.readText())
            val entries = meta.optJSONArray("entries") ?: JSONArray()
            val emptyDirs = meta.optJSONArray("emptyDirs") ?: JSONArray()
            val scannedPaths = mutableListOf<String>()

            for (i in 0 until emptyDirs.length()) {
                File(dir, emptyDirs.getString(i)).mkdirs()
            }

            val total = entries.length().coerceAtLeast(1)
            var restored = 0
            for (i in 0 until entries.length()) {
                val obj = entries.getJSONObject(i)
                val relPath = obj.getString("relPath")
                val blobName = obj.getString("blobName")
                val blobFile = File(dir, blobName)
                val outFile = File(dir, relPath)
                onProgress(FileOperationProgress(outFile.name, i, total))
                if (blobFile.exists()) {
                    decryptFile(blobFile, outFile)
                    blobFile.delete()
                    scannedPaths.add(outFile.absolutePath)
                    restored++
                }
                onProgress(FileOperationProgress(outFile.name, i + 1, total))
            }

            metaFile.delete()
            File(dir, ".nomedia").delete()
            notifyMediaScanner(scannedPaths)
            restored
        }
    }


    suspend fun exportEncryptedBackup(
        password: String,
        destDir: File,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = withContext(Dispatchers.IO) {
        runCatchingResult {
            require(password.length >= 4) { "Password must be at least 4 characters" }
            val items = readIndex()
            require(items.isNotEmpty()) { "Privacy Vault is empty" }
            if (!destDir.exists()) destDir.mkdirs()

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outZip = File(destDir, "VM_Vault_Backup_$stamp.zip")
            val stageDir = File(context.cacheDir, "vm_vault_export_${System.nanoTime()}").apply { mkdirs() }
            try {
                items.forEachIndexed { idx, item ->
                    onProgress(FileOperationProgress(item.originalName, idx, items.size))
                    val stored = File(vaultDataDir, item.vaultRelPath)
                    if (!stored.exists()) return@forEachIndexed
                    val target = resolveUniqueTarget(File(stageDir, item.originalName), item.isDirectory)
                    if (item.isDirectory) {
                        target.mkdirs()
                        stored.walkTopDown()
                            .filter { it.isFile && it.name != ".empty_dirs.json" && it.name.endsWith(".vmv") }
                            .forEach { encFile ->
                                val rel = encFile.relativeTo(stored).path.removeSuffix(".vmv")
                                decryptFile(encFile, File(target, rel))
                            }
                    } else {
                        decryptFile(stored, target)
                    }
                    onProgress(FileOperationProgress(item.originalName, idx + 1, items.size))
                }

                val params = ZipParameters().apply {
                    compressionLevel = CompressionLevel.NORMAL
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                }
                val zip = ZipFile(outZip, password.toCharArray())
                stageDir.listFiles()?.forEach { child ->
                    if (child.isDirectory) zip.addFolder(child, params)
                    else zip.addFile(child, params)
                }
                require(outZip.exists() && outZip.length() > 0L) { "Backup ZIP creation failed" }
                outZip
            } finally {
                stageDir.deleteRecursively()
            }
        }
    }

    suspend fun importEncryptedBackupFromUri(
        uri: Uri,
        password: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        val tempZip = File(context.cacheDir, "vm_vault_import_zip_${System.nanoTime()}.zip")
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Cannot open backup file")
            stream.use { input ->
                FileOutputStream(tempZip).use { output -> input.copyTo(output) }
            }
            importEncryptedBackup(tempZip, password, onProgress)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        } finally {
            tempZip.delete()
        }
    }

    suspend fun importEncryptedBackup(
        backupZip: File,
        password: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatchingResult {
            require(backupZip.exists() && backupZip.length() > 0L) { "Backup file is empty or missing" }
            val zip = ZipFile(backupZip, password.toCharArray())
            require(zip.isValidZipFile) { "Invalid ZIP backup file" }
            if (zip.isEncrypted) {
                require(password.isNotEmpty()) { "Password required for encrypted backup" }
            }

            val stageDir = File(context.cacheDir, "vm_vault_import_${System.nanoTime()}").apply { mkdirs() }
            try {
                zip.extractAll(stageDir.absolutePath)
                val children = stageDir.listFiles()?.toList().orEmpty()
                require(children.isNotEmpty()) { "Backup archive is empty" }

                val index = readIndex()
                val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                var imported = 0
                val total = children.size

                children.forEachIndexed { idx, child ->
                    onProgress(FileOperationProgress(child.name, idx, total))
                    val id = UUID.randomUUID().toString()
                    val defaultRestorePath = File(dlDir, child.name).absolutePath

                    if (child.isDirectory) {
                        val destDir = File(vaultDataDir, id).apply { mkdirs() }
                        var totalBytes = 0L
                        var fileCount = 0
                        val emptyDirs = JSONArray()
                        var allEncrypted = true

                        child.walkTopDown().forEach { entry ->
                            val rel = entry.relativeTo(child).path
                            if (entry.isDirectory) {
                                if (rel.isNotEmpty() && (entry.list()?.isEmpty() == true)) {
                                    emptyDirs.put(rel)
                                }
                            } else {
                                totalBytes += entry.length()
                                fileCount++
                                val outEnc = File(destDir, "$rel.vmv")
                                encryptFile(entry, outEnc)
                                if (!outEnc.exists() || outEnc.length() < MAGIC_HEADER.size) {
                                    allEncrypted = false
                                }
                            }
                        }
                        if (!allEncrypted) {
                            destDir.deleteRecursively()
                            throw IllegalStateException("Encryption verification failed for ${child.name}")
                        }
                        if (emptyDirs.length() > 0) {
                            File(destDir, ".empty_dirs.json").writeText(emptyDirs.toString())
                        }
                        index.add(
                            VaultItem(
                                id = id,
                                originalPath = defaultRestorePath,
                                originalName = child.name,
                                isDirectory = true,
                                sizeBytes = totalBytes,
                                itemCount = fileCount,
                                hiddenAtMs = System.currentTimeMillis(),
                                vaultRelPath = id
                            )
                        )
                        imported++
                    } else {
                        val relName = "$id.vmv"
                        val destFile = File(vaultDataDir, relName)
                        val size = child.length()
                        encryptFile(child, destFile)
                        if (!destFile.exists() || destFile.length() < MAGIC_HEADER.size) {
                            destFile.delete()
                            throw IllegalStateException("Encryption verification failed for ${child.name}")
                        }
                        index.add(
                            VaultItem(
                                id = id,
                                originalPath = defaultRestorePath,
                                originalName = child.name,
                                isDirectory = false,
                                sizeBytes = size,
                                itemCount = 1,
                                hiddenAtMs = System.currentTimeMillis(),
                                vaultRelPath = relName
                            )
                        )
                        imported++
                    }
                    onProgress(FileOperationProgress(child.name, idx + 1, total))
                }
                writeIndex(index)
                imported
            } finally {
                stageDir.deleteRecursively()
            }
        }
    }

    private fun resolveUniqueTarget(desired: File, isDir: Boolean): File {
        if (!desired.exists()) return desired
        val parent = desired.parentFile ?: return desired
        val base = if (isDir) desired.name else desired.nameWithoutExtension
        val ext = if (isDir || desired.extension.isEmpty()) "" else ".${desired.extension}"
        var n = 1
        while (true) {
            val candidate = File(parent, "$base ($n)$ext")
            if (!candidate.exists()) return candidate
            n++
        }
    }

    companion object {
        const val VAULT_VIRTUAL_PATH = "vm://vault"
        const val LOCK_META_FILE = ".vmlock_meta.json"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vm_privacy_vault_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val CHUNK_SIZE = 64 * 1024
        private val MAGIC_HEADER = "VMENC1".toByteArray(Charsets.US_ASCII)

        fun isFolderLocked(dir: File): Boolean =
            dir.isDirectory && File(dir, LOCK_META_FILE).exists()
    }
}
