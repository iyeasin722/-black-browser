package com.example.blackbrowser.system

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.blackbrowser.data.local.entity.DownloadMetadataEntity
import com.example.blackbrowser.data.local.entity.DownloadStatus
import com.example.blackbrowser.data.repository.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface DownloadStartResult {
    data class Started(val metadataId: Long, val fileName: String) : DownloadStartResult
    data class Failed(val reason: String) : DownloadStartResult
}

class BrowserDownloadManager(
    private val context: Context,
    private val downloadRepository: DownloadRepository,
    private val scope: CoroutineScope,
) {
    private val systemDownloadManager: DownloadManager? =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    private var pollingJob: Job? = null

    fun startWatchingActiveDownloads() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val active = downloadRepository.getActiveDownloads()
                if (active.isEmpty()) {
                    delay(2000L)
                    continue
                }
                for (item in active) {
                    syncSingleDownload(item)
                }
                delay(1000L)
            }
        }
    }

    suspend fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        subFolder: String = "BlackBrowser",
    ): DownloadStartResult = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext DownloadStartResult.Failed(
                "Only HTTP/HTTPS downloadable links are supported by the download manager.",
            )
        }

        val dm = systemDownloadManager
            ?: return@withContext DownloadStartResult.Failed("Android DownloadManager service is unavailable.")

        val availableBytes = getAvailableStorageBytes()
        if (contentLength > 0 && availableBytes > 0 && contentLength > availableBytes) {
            val failedEntity = DownloadMetadataEntity(
                fileName = resolveUniqueFileName(url, contentDisposition, mimeType, subFolder),
                url = url,
                mimeType = normalizeMimeType(url, mimeType),
                totalBytes = contentLength,
                status = DownloadStatus.FAILED.name,
                errorMessage = "Insufficient device storage space available.",
            )
            downloadRepository.insert(failedEntity)
            return@withContext DownloadStartResult.Failed("Insufficient storage space to download this file.")
        }

        val resolvedMime = normalizeMimeType(url, mimeType)
        val fileName = resolveUniqueFileName(url, contentDisposition, resolvedMime, subFolder)
        val relativePath = if (subFolder.isNotBlank()) "$subFolder/$fileName" else fileName

        return@withContext try {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Black Browser Download")
                setMimeType(resolvedMime)
                if (userAgent.isNotBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, relativePath)
            }

            val downloadId = dm.enqueue(request)
            val entity = DownloadMetadataEntity(
                systemDownloadId = downloadId,
                fileName = fileName,
                url = url,
                mimeType = resolvedMime,
                totalBytes = contentLength,
                status = DownloadStatus.RUNNING.name,
            )
            val metadataId = downloadRepository.insert(entity)
            startWatchingActiveDownloads()
            DownloadStartResult.Started(metadataId = metadataId, fileName = fileName)
        } catch (e: Exception) {
            val entity = DownloadMetadataEntity(
                fileName = fileName,
                url = url,
                mimeType = resolvedMime,
                totalBytes = contentLength,
                status = DownloadStatus.FAILED.name,
                errorMessage = e.localizedMessage ?: "Download could not be started.",
            )
            downloadRepository.insert(entity)
            DownloadStartResult.Failed(entity.errorMessage ?: "Download failed.")
        }
    }

    suspend fun cancelDownload(entity: DownloadMetadataEntity) = withContext(Dispatchers.IO) {
        if (entity.systemDownloadId > 0) {
            runCatching { systemDownloadManager?.remove(entity.systemDownloadId) }
        }
        downloadRepository.update(
            entity.copy(
                status = DownloadStatus.CANCELLED.name,
                errorMessage = "Cancelled by user",
            ),
        )
    }

    suspend fun deleteDownload(entity: DownloadMetadataEntity, deleteFileFromDisk: Boolean) =
        withContext(Dispatchers.IO) {
            if (deleteFileFromDisk && entity.systemDownloadId > 0) {
                runCatching { systemDownloadManager?.remove(entity.systemDownloadId) }
            }
            downloadRepository.deleteById(entity.id)
        }

    fun openDownloadedFile(entity: DownloadMetadataEntity): Result<Unit> {
        val dm = systemDownloadManager
        val rawUri = if (entity.systemDownloadId > 0 && dm != null) {
            dm.getUriForDownloadedFile(entity.systemDownloadId)
                ?: entity.localUri?.let { Uri.parse(it) }
        } else {
            entity.localUri?.let { Uri.parse(it) }
        } ?: return Result.failure(IllegalStateException("Downloaded file URI could not be located."))

        val launchUri = if (rawUri.scheme.equals("file", ignoreCase = true)) {
            val filePath = rawUri.path
                ?: return Result.failure(IllegalStateException("Downloaded file path is unavailable."))
            val targetFile = File(filePath)
            if (!targetFile.exists()) {
                return Result.failure(IllegalStateException("Downloaded file no longer exists on device."))
            }
            runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
            }.getOrElse { err ->
                return Result.failure(IllegalStateException("Unable to share file URI safely: ${err.localizedMessage}"))
            }
        } else {
            rawUri
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(launchUri, entity.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No installed app can open files of type ${entity.mimeType}."))
        }
    }

    private suspend fun syncSingleDownload(item: DownloadMetadataEntity) {
        val dm = systemDownloadManager ?: return
        if (item.systemDownloadId <= 0) return

        val query = DownloadManager.Query().setFilterById(item.systemDownloadId)
        var cursor: Cursor? = null
        try {
            cursor = dm.query(query)
            if (cursor != null && cursor.moveToFirst()) {
                val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                val bytesCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                val sysStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_RUNNING
                val reason = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0
                val downloaded = if (bytesCol >= 0) cursor.getLong(bytesCol) else item.downloadedBytes
                val total = if (totalCol >= 0) cursor.getLong(totalCol) else item.totalBytes
                val localUri = if (localUriCol >= 0) cursor.getString(localUriCol) else item.localUri

                val mappedStatus = when (sysStatus) {
                    DownloadManager.STATUS_PENDING -> DownloadStatus.PENDING
                    DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
                    DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
                    DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                    else -> DownloadStatus.RUNNING
                }

                val errorMsg = if (mappedStatus == DownloadStatus.FAILED) {
                    mapDownloadErrorReason(reason)
                } else if (mappedStatus == DownloadStatus.PAUSED) {
                    "Paused (${mapPauseReason(reason)})"
                } else {
                    null
                }

                downloadRepository.update(
                    item.copy(
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        localUri = localUri,
                        status = mappedStatus.name,
                        errorMessage = errorMsg,
                    ),
                )
            }
        } finally {
            cursor?.close()
        }
    }

    fun resolveUniqueFileName(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        subFolder: String,
    ): String {
        val guessed = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "download_${System.currentTimeMillis()}" }

        val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = if (subFolder.isNotBlank()) File(downloadsRoot, subFolder) else downloadsRoot
        val dotIndex = guessed.lastIndexOf('.')
        val base = if (dotIndex > 0) guessed.substring(0, dotIndex) else guessed
        val ext = if (dotIndex > 0) guessed.substring(dotIndex) else ""

        var candidate = guessed
        var counter = 1
        while (File(targetDir, candidate).exists() && counter < 100) {
            candidate = "$base ($counter)$ext"
            counter++
        }
        return candidate
    }

    private fun normalizeMimeType(url: String, mimeType: String?): String {
        if (!mimeType.isNullOrBlank() && mimeType != "application/octet-stream") {
            return mimeType
        }
        val ext = MimeTypeMap.getFileExtensionFromUrl(url)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: mimeType
            ?: "application/octet-stream"
    }

    private fun getAvailableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBlocksLong * stat.blockSizeLong
        }.getOrDefault(-1L)
    }

    companion object {
        fun mapDownloadErrorReason(reason: Int): String = when (reason) {
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Insufficient storage space on device."
            DownloadManager.ERROR_CANNOT_RESUME -> "Interrupted download could not be resumed."
            DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Storage volume unavailable."
            DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "A file with this name already exists."
            DownloadManager.ERROR_FILE_ERROR -> "Storage write error occurred."
            DownloadManager.ERROR_HTTP_DATA_ERROR -> "Network transfer interrupted."
            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many server redirects."
            DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Server declined download or requires authentication."
            else -> "Download failed (code $reason)."
        }

        private fun mapPauseReason(reason: Int): String = when (reason) {
            DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "waiting for network"
            DownloadManager.PAUSED_WAITING_TO_RETRY -> "retrying connection"
            DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "waiting for Wi-Fi"
            else -> "paused"
        }
    }
}
