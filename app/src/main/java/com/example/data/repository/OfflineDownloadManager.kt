package com.example.data.repository

import android.content.Context
import com.example.data.local.DownloadedVideoDao
import com.example.data.local.DownloadedVideoEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class OfflineDownloadManager(
    private val context: Context,
    private val downloadedVideoDao: DownloadedVideoDao,
    baseClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val downloadClient = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val downloadsDir: File by lazy {
        File(context.filesDir, "offline_videos").apply { mkdirs() }
    }

    val allDownloads: Flow<List<DownloadedVideoEntity>> = downloadedVideoDao.observeAllDownloads()

    val completedDownloads: Flow<List<DownloadedVideoEntity>> = downloadedVideoDao.observeCompletedDownloads()

    val totalStorageBytes: Flow<Long> = completedDownloads.map { list ->
        list.sumOf { it.fileSizeBytes }
    }

    fun observeDownload(videoId: String): Flow<DownloadedVideoEntity?> =
        downloadedVideoDao.observeDownload(videoId)

    suspend fun getCompletedDownload(videoId: String): DownloadedVideoEntity? {
        val item = downloadedVideoDao.getDownload(videoId) ?: return null
        return if (item.status == DownloadStatus.COMPLETED.value && File(item.localFilePath).exists()) {
            item
        } else {
            null
        }
    }

    fun enqueueDownload(
        video: VideoItem,
        streamUrl: String,
        fallbackUrls: List<String> = emptyList()
    ) {
        if (activeJobs.containsKey(video.id)) return

        val safeId = video.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val finalFile = File(downloadsDir, "$safeId.mp4")
        val tempFile = File(downloadsDir, "$safeId.tmp")
        val candidateUrls = (listOf(streamUrl) + fallbackUrls).filter { it.isNotBlank() }.distinct()

        val job = scope.launch {
            try {
                downloadedVideoDao.upsertDownload(
                    DownloadedVideoEntity(
                        videoId = video.id,
                        title = video.title,
                        channelTitle = video.channelTitle,
                        channelId = video.channelId,
                        thumbnailUrl = video.thumbnailUrl,
                        durationFormatted = video.durationFormatted,
                        viewCount = video.viewCount,
                        localFilePath = finalFile.absolutePath,
                        sourceStreamUrl = streamUrl,
                        fileSizeBytes = 0L,
                        downloadedBytes = 0L,
                        status = DownloadStatus.DOWNLOADING.value,
                        errorMessage = null
                    )
                )

                var lastException: Exception? = null
                var succeeded = false

                for (candidateUrl in candidateUrls) {
                    try {
                        tempFile.delete()
                        val request = Request.Builder()
                            .url(candidateUrl)
                            .header(
                                "User-Agent",
                                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                            )
                            .build()

                        downloadClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                throw IllegalStateException("HTTP ${response.code}")
                            }
                            val body = response.body ?: throw IllegalStateException("Empty stream body")
                            val totalBytes = body.contentLength().coerceAtLeast(0L)
                            var downloaded = 0L
                            var lastReportTime = 0L

                            body.byteStream().use { input ->
                                FileOutputStream(tempFile).use { output ->
                                    val buffer = ByteArray(16 * 1024)
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        output.write(buffer, 0, read)
                                        downloaded += read

                                        val now = System.currentTimeMillis()
                                        if (now - lastReportTime >= 250L) {
                                            lastReportTime = now
                                            downloadedVideoDao.updateProgress(
                                                videoId = video.id,
                                                downloadedBytes = downloaded,
                                                totalBytes = totalBytes,
                                                status = DownloadStatus.DOWNLOADING.value
                                            )
                                        }
                                    }
                                    output.flush()
                                }
                            }

                            if (finalFile.exists()) finalFile.delete()
                            if (!tempFile.renameTo(finalFile)) {
                                tempFile.copyTo(finalFile, overwrite = true)
                                tempFile.delete()
                            }

                            val actualSize = finalFile.length()
                            downloadedVideoDao.updateProgress(
                                videoId = video.id,
                                downloadedBytes = actualSize,
                                totalBytes = actualSize,
                                status = DownloadStatus.COMPLETED.value,
                                errorMessage = null
                            )
                            succeeded = true
                        }
                        if (succeeded) break
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastException = e
                    }
                }

                if (!succeeded) {
                    throw lastException ?: IllegalStateException("Download failed")
                }
            } catch (ce: CancellationException) {
                tempFile.delete()
                throw ce
            } catch (e: Exception) {
                tempFile.delete()
                downloadedVideoDao.updateProgress(
                    videoId = video.id,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    status = DownloadStatus.FAILED.value,
                    errorMessage = e.localizedMessage ?: "Download failed"
                )
            } finally {
                activeJobs.remove(video.id)
            }
        }
        activeJobs[video.id] = job
    }

    fun addDirectStreamDownload(title: String, streamUrl: String): VideoItem {
        val cleanTitle = title.trim().ifBlank { "Offline Stream" }
        val cleanUrl = streamUrl.trim()
        val id = "direct_${abs(cleanUrl.hashCode())}"
        val video = VideoItem(
            id = id,
            title = cleanTitle,
            channelId = "direct_stream",
            channelTitle = "Direct Stream",
            thumbnailUrl = "",
            durationFormatted = "MP4",
            directStreamUrl = cleanUrl
        )
        enqueueDownload(video, cleanUrl)
        return video
    }

    fun deleteDownload(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        scope.launch {
            val existing = downloadedVideoDao.getDownload(videoId)
            if (existing != null) {
                File(existing.localFilePath).delete()
                File("${existing.localFilePath.removeSuffix(".mp4")}.tmp").delete()
            }
            downloadedVideoDao.deleteDownload(videoId)
        }
    }
}
