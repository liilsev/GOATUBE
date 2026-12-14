package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class PlaybackCandidate(
    val videoUrl: String,
    val audioUrl: String? = null,
    val userAgent: String? = null
)

data class ResolvedStream(
    val playbackUrl: String?,
    val playbackCandidates: List<PlaybackCandidate> = emptyList(),
    val downloadableMp4Url: String?,
    val candidateDownloadUrls: List<String> = emptyList(),
    val isHls: Boolean = false
)

private data class EndpointResolution(
    val sourcePriority: Int,
    val playbackCandidates: List<PlaybackCandidate>,
    val downloadCandidates: List<String>
)

private data class InnerTubeProfile(
    val name: String,
    val clientIdHeader: String,
    val clientVersion: String,
    val userAgent: String,
    val host: String = "https://www.youtube.com",
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val androidSdkVersion: Int? = null,
    val embedThirdParty: Boolean = false,
    val priority: Int = 1
)

class StreamResolver(
    baseClient: OkHttpClient,
    moshi: Moshi
) {
    private val client = baseClient.newBuilder()
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        })
        .connectTimeout(6000, TimeUnit.MILLISECONDS)
        .readTimeout(6000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    private val pipedAdapter = moshi.adapter(PipedStreamsResponse::class.java)
    private val invidiousAdapter = moshi.adapter(InvidiousVideoResponse::class.java)
    private val innerTubeAdapter = moshi.adapter(InnerTubePlayerResponse::class.java)

    private val curatedPiped = listOf(
        "https://api.piped.private.coffee",
        "https://pipedapi.kavin.rocks",
        "https://pipedapi-libre.kavin.rocks",
        "https://pipedapi.ducks.party",
        "https://pipedapi.leptons.xyz",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.darkness.services",
        "https://pipedapi.orangenet.cc",
        "https://pipedapi.reallyaweso.me",
        "https://piped-api.codespace.cz",
        "https://pipedapi.owo.si",
        "https://api.piped.yt"
    )

    private val curatedInvidious = listOf(
        "https://invidious.darkness.services",
        "https://invidious.private.coffee",
        "https://inv.nadeko.net",
        "https://yewtu.be",
        "https://invidious.nerdvpn.de",
        "https://invidious.tiekoetter.com",
        "https://invidious.f5.si",
        "https://yt.artemislena.eu",
        "https://invidious.perennialte.ch",
        "https://inv.tux.pizza",
        "https://invidious.jing.rocks",
        "https://iv.melmac.space"
    )

    private val innerTubeProfiles = listOf(
        InnerTubeProfile(
            name = "ANDROID_VR",
            clientIdHeader = "28",
            clientVersion = "1.71.26",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 14; eureka-user Build/UQ1A.240105.004) gzip",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34,
            priority = 0
        ),
        InnerTubeProfile(
            name = "IOS",
            clientIdHeader = "5",
            clientVersion = "20.10.4",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            priority = 0
        ),
        InnerTubeProfile(
            name = "IOS_MUSIC",
            clientIdHeader = "26",
            clientVersion = "8.05",
            userAgent = "com.google.ios.youtubemusic/8.05 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            host = "https://music.youtube.com",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            priority = 1
        ),
        InnerTubeProfile(
            name = "ANDROID_MUSIC",
            clientIdHeader = "21",
            clientVersion = "7.29.52",
            userAgent = "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14) gzip",
            host = "https://music.youtube.com",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34,
            priority = 1
        ),
        InnerTubeProfile(
            name = "ANDROID_TESTSUITE",
            clientIdHeader = "30",
            clientVersion = "1.9",
            userAgent = "com.google.android.youtube/1.9 (Linux; U; Android 14; en_US) gzip",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34,
            priority = 2
        ),
        InnerTubeProfile(
            name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientIdHeader = "85",
            clientVersion = "2.0",
            userAgent = ANDROID_USER_AGENT,
            embedThirdParty = true,
            priority = 2
        ),
        InnerTubeProfile(
            name = "TVHTML5",
            clientIdHeader = "7",
            clientVersion = "7.20250319.10.00",
            userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            priority = 2
        ),
        InnerTubeProfile(
            name = "WEB_EMBEDDED_PLAYER",
            clientIdHeader = "56",
            clientVersion = "1.20250319.01.00",
            userAgent = ANDROID_USER_AGENT,
            embedThirdParty = true,
            priority = 3
        )
    )

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val discoveryMutex = Mutex()
    private val visitorMutex = Mutex()

    @Volatile
    private var cachedInvidious: List<String> = curatedInvidious

    @Volatile
    private var cachedPiped: List<String> = curatedPiped

    @Volatile
    private var lastDiscoveryMs: Long = 0L

    @Volatile
    private var cachedVisitorData: String? = null

    @Volatile
    private var lastVisitorDataMs: Long = 0L

    private sealed interface WorkerResult {
        data class Found(val resolution: EndpointResolution) : WorkerResult
        data object Empty : WorkerResult
    }

    suspend fun resolveForVideo(videoId: String): ResolvedStream? = withContext(Dispatchers.IO) {
        if (videoId.startsWith("direct_")) return@withContext null

        val initialPiped = cachedPiped.distinct().take(12)
        val initialInvidious = cachedInvidious.distinct().take(12)
        val launchedPiped = initialPiped.toMutableSet()
        val launchedInvidious = initialInvidious.toMutableSet()

        val collected = mutableListOf<EndpointResolution>()
        val resultsChannel = Channel<WorkerResult>(capacity = Channel.UNLIMITED)
        val pendingWorkers = java.util.concurrent.atomic.AtomicInteger(0)

        withTimeoutOrNull(10_500L) {
            coroutineScope {
                val workerJobs = mutableListOf<Job>()
                var discoveryJob: Job? = null

                fun launchWorker(block: suspend () -> EndpointResolution?) {
                    pendingWorkers.incrementAndGet()
                    workerJobs += launch {
                        val res = try {
                            block()
                        } catch (_: Exception) {
                            null
                        }
                        resultsChannel.send(
                            if (res != null && res.playbackCandidates.isNotEmpty()) {
                                WorkerResult.Found(res)
                            } else {
                                WorkerResult.Empty
                            }
                        )
                    }
                }

                // Shared visitorData fetch capped quickly so InnerTube never stalls
                val visitorDeferred = async {
                    withTimeoutOrNull(1400L) { getOrFetchVisitorData() }
                }

                // 1. Immediate Piped workers
                initialPiped.forEach { base ->
                    launchWorker { fetchFromPiped(base, videoId) }
                }

                // 2. Immediate Invidious workers
                initialInvidious.forEach { base ->
                    launchWorker { fetchFromInvidious(base, videoId) }
                }

                // 3. Immediate InnerTube workers (across Android VR, iOS, Music Art-Track clients, TV, Embed)
                innerTubeProfiles.forEach { profile ->
                    launchWorker {
                        val visitorData = visitorDeferred.await()
                        fetchFromInnerTube(videoId, profile, visitorData)
                    }
                }

                // 4. Watch-page HTML fallback for direct unencrypted streams / manifests
                launchWorker { fetchFromWatchHtml(videoId) }

                // 5. Non-blocking instance discovery in parallel; any newly found hosts join immediately
                if (System.currentTimeMillis() - lastDiscoveryMs >= 15 * 60 * 1000L) {
                    discoveryJob = launch {
                        val (newInv, newPiped) = refreshInstanceLists()
                        newInv.filter { launchedInvidious.add(it) }.take(6).forEach { host ->
                            launchWorker { fetchFromInvidious(host, videoId) }
                        }
                        newPiped.filter { launchedPiped.add(it) }.take(6).forEach { host ->
                            launchWorker { fetchFromPiped(host, videoId) }
                        }
                    }
                }

                var received = 0
                var firstSuccessTimeMs: Long? = null
                while (true) {
                    val remainingWait = if (firstSuccessTimeMs == null) {
                        9500L
                    } else {
                        val elapsed = System.currentTimeMillis() - firstSuccessTimeMs
                        (1200L - elapsed).coerceAtLeast(1L)
                    }
                    val outcome = withTimeoutOrNull(remainingWait) {
                        resultsChannel.receive()
                    } ?: break

                    received++
                    if (outcome is WorkerResult.Found) {
                        collected.add(outcome.resolution)
                        if (firstSuccessTimeMs == null) {
                            firstSuccessTimeMs = System.currentTimeMillis()
                        }
                        if (collected.size >= 6) {
                            break
                        }
                    }
                    val discoveryDone = discoveryJob == null || discoveryJob.isCompleted
                    if (received >= pendingWorkers.get() && discoveryDone) {
                        break
                    }
                }
                discoveryJob?.cancel()
                workerJobs.forEach { it.cancel() }
            }
        }

        if (collected.isEmpty()) return@withContext null

        // Sort sources by priority and interleave candidates round-robin so ExoPlayer fallback
        // quickly hops across different backends instead of retrying 8 links from one broken host.
        val sortedSources = collected.sortedBy { it.sourcePriority }
        val maxLen = sortedSources.maxOfOrNull { it.playbackCandidates.size } ?: 0
        val interleaved = mutableListOf<PlaybackCandidate>()
        for (i in 0 until maxLen) {
            for (source in sortedSources) {
                source.playbackCandidates.getOrNull(i)?.let { candidate ->
                    if (candidate.videoUrl.isNotBlank()) {
                        interleaved.add(candidate)
                    }
                }
            }
        }

        val rawCandidates = interleaved
            .distinctBy { Triple(it.videoUrl, it.audioUrl, it.userAgent) }
            .take(20)

        val rawDownloads = sortedSources
            .flatMap { it.downloadCandidates }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val allCandidates = verifyAndRankCandidates(rawCandidates)
        val allDownloads = verifyAndRankUrls(rawDownloads)

        val primary = allCandidates.firstOrNull()?.videoUrl
        val isHlsOnly = allDownloads.isEmpty() && primary?.contains(".m3u8", ignoreCase = true) == true

        ResolvedStream(
            playbackUrl = primary,
            playbackCandidates = allCandidates,
            downloadableMp4Url = allDownloads.firstOrNull(),
            candidateDownloadUrls = allDownloads,
            isHls = isHlsOnly
        )
    }

    private suspend fun verifyAndRankCandidates(
        candidates: List<PlaybackCandidate>
    ): List<PlaybackCandidate> {
        if (candidates.size <= 1) return candidates
        val toProbe = candidates.take(10)
        val rest = candidates.drop(10)
        val statuses = withTimeoutOrNull(1800L) {
            coroutineScope {
                toProbe.map { c ->
                    async {
                        val vStatus = probeStreamUrl(c.videoUrl, c.userAgent)
                        val aStatus = if (vStatus == true && !c.audioUrl.isNullOrBlank()) {
                            probeStreamUrl(c.audioUrl, c.userAgent)
                        } else {
                            vStatus
                        }
                        when {
                            vStatus == true && aStatus != false -> 0 // Confirmed 2xx
                            vStatus == false || aStatus == false -> 2 // Confirmed 4xx/5xx
                            else -> 1 // Unknown / timed out
                        }
                    }
                }.map { it.await() }
            }
        } ?: return candidates

        val verified = mutableListOf<PlaybackCandidate>()
        val unknown = mutableListOf<PlaybackCandidate>()
        val failed = mutableListOf<PlaybackCandidate>()
        toProbe.forEachIndexed { idx, candidate ->
            when (statuses.getOrNull(idx)) {
                0 -> verified.add(candidate)
                2 -> failed.add(candidate)
                else -> unknown.add(candidate)
            }
        }
        return (verified + unknown + rest).ifEmpty { failed }
    }

    private suspend fun verifyAndRankUrls(urls: List<String>): List<String> {
        if (urls.size <= 1) return urls
        val toProbe = urls.take(6)
        val rest = urls.drop(6)
        val statuses = withTimeoutOrNull(1500L) {
            coroutineScope {
                toProbe.map { u -> async { probeStreamUrl(u, null) } }.map { it.await() }
            }
        } ?: return urls

        val verified = mutableListOf<String>()
        val unknown = mutableListOf<String>()
        val failed = mutableListOf<String>()
        toProbe.forEachIndexed { idx, u ->
            when (statuses.getOrNull(idx)) {
                true -> verified.add(u)
                false -> failed.add(u)
                null -> unknown.add(u)
            }
        }
        return (verified + unknown + rest).ifEmpty { failed }
    }

    private suspend fun probeStreamUrl(url: String, userAgent: String?): Boolean? = suspendCancellableCoroutine { cont ->
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent ?: ANDROID_USER_AGENT)
            .header("Range", "bytes=0-1023")
            .build()
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val ok = resp.code in 200..299
                    if (cont.isActive) cont.resume(ok)
                }
            }
        })
    }

    private suspend fun refreshInstanceLists(): Pair<List<String>, List<String>> {
        if (System.currentTimeMillis() - lastDiscoveryMs < 15 * 60 * 1000L) {
            return cachedInvidious to cachedPiped
        }
        return discoveryMutex.withLock {
            if (System.currentTimeMillis() - lastDiscoveryMs < 15 * 60 * 1000L) {
                return@withLock cachedInvidious to cachedPiped
            }
            var discoveredInv: List<String> = emptyList()
            var discoveredPiped: List<String> = emptyList()
            withTimeoutOrNull(4000L) {
                coroutineScope {
                    val invDef = async { discoverInvidiousInstances() }
                    val pipedDef = async { discoverPipedInstances() }
                    discoveredInv = invDef.await()
                    discoveredPiped = pipedDef.await()
                }
            }
            if (discoveredInv.isNotEmpty()) {
                cachedInvidious = (discoveredInv + curatedInvidious).distinct()
            }
            if (discoveredPiped.isNotEmpty()) {
                cachedPiped = (discoveredPiped + curatedPiped).distinct()
            }
            lastDiscoveryMs = System.currentTimeMillis()
            discoveredInv to discoveredPiped
        }
    }

    private suspend fun discoverInvidiousInstances(): List<String> {
        val req = Request.Builder()
            .url("https://api.invidious.io/instances.json?sort_by=health")
            .header("User-Agent", ANDROID_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val body = executeCancelable(req) ?: return emptyList()
        return parseInvidiousInstancesJson(body)
    }

    private suspend fun discoverPipedInstances(): List<String> {
        val jsonReq = Request.Builder()
            .url("https://piped-instances.kavin.rocks/")
            .header("User-Agent", ANDROID_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val jsonBody = executeCancelable(jsonReq)
        val fromJson = if (!jsonBody.isNullOrBlank()) parsePipedInstancesJson(jsonBody) else emptyList()
        if (fromJson.isNotEmpty()) return fromJson

        val mdReq = Request.Builder()
            .url("https://raw.githubusercontent.com/TeamPiped/documentation/main/content/docs/public-instances/index.md")
            .header("User-Agent", ANDROID_USER_AGENT)
            .build()
        val mdBody = executeCancelable(mdReq) ?: return emptyList()
        return parseTeamPipedMarkdown(mdBody)
    }

    private suspend fun getOrFetchVisitorData(): String? {
        val now = System.currentTimeMillis()
        val current = cachedVisitorData
        if (!current.isNullOrBlank() && now - lastVisitorDataMs < 30 * 60 * 1000L) {
            return current
        }
        return visitorMutex.withLock {
            val recheck = cachedVisitorData
            if (!recheck.isNullOrBlank() && System.currentTimeMillis() - lastVisitorDataMs < 30 * 60 * 1000L) {
                return@withLock recheck
            }
            val visitorPayload = """{"context":{"client":{"clientName":"WEB","clientVersion":"2.20250319.01.00","hl":"en","gl":"US"}}}"""
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                .header("Content-Type", "application/json")
                .header("User-Agent", ANDROID_USER_AGENT)
                .header("Origin", "https://www.youtube.com")
                .post(visitorPayload.toRequestBody("application/json".toMediaType()))
                .build()
            val extracted = executeCancelable(req)?.let { extractVisitorDataFromText(it) }
                ?: run {
                    val swReq = Request.Builder()
                        .url("https://www.youtube.com/sw.js_data")
                        .header("User-Agent", ANDROID_USER_AGENT)
                        .build()
                    executeCancelable(swReq)?.let { extractVisitorDataFromText(it) }
                }
            if (!extracted.isNullOrBlank()) {
                cachedVisitorData = extracted
                lastVisitorDataMs = System.currentTimeMillis()
            }
            cachedVisitorData
        }
    }

    private suspend fun fetchFromInvidious(base: String, videoId: String): EndpointResolution? {
        val cleanBase = base.trimEnd('/')
        val body = fetchInvidiousJson("$cleanBase/api/v1/videos/$videoId?local=true")
            ?: fetchInvidiousJson("$cleanBase/api/v1/videos/$videoId")
            ?: return null

        val parsed = try {
            invidiousAdapter.fromJson(body)
        } catch (_: Exception) {
            null
        } ?: return null

        if (!parsed.error.isNullOrBlank()) return null

        val mp4Muxed = parsed.formatStreams
            .filter { stream ->
                val type = stream.type.orEmpty()
                val container = stream.container.orEmpty()
                type.contains("mp4", ignoreCase = true) || container.equals("mp4", ignoreCase = true) || stream.itag in setOf("18", "22")
            }
            .sortedByDescending { parseQualityHeight(it.qualityLabel ?: it.quality) }

        val orderedMuxed = (mp4Muxed.filter { parseQualityHeight(it.qualityLabel ?: it.quality) <= 720 } +
            mp4Muxed +
            parsed.formatStreams).distinct()

        val proxiedMuxed = mutableListOf<String>()
        val directMuxed = mutableListOf<String>()

        for (stream in orderedMuxed) {
            val normalizedUrl = normalizeRelativeUrl(cleanBase, stream.url)
            val itag = stream.itag?.takeIf { it.isNotBlank() }
            if (!normalizedUrl.isNullOrBlank()) {
                if (normalizedUrl.startsWith(cleanBase) || !normalizedUrl.contains("googlevideo.com")) {
                    proxiedMuxed.add(normalizedUrl)
                } else {
                    directMuxed.add(normalizedUrl)
                }
            }
            if (itag != null) {
                proxiedMuxed.add("$cleanBase/latest_version?id=$videoId&itag=$itag&local=true")
            }
        }

        val hlsUrl = normalizeRelativeUrl(cleanBase, parsed.hlsUrl)
        val dashUrl = normalizeRelativeUrl(cleanBase, parsed.dashUrl)

        val mp4Audio = parsed.adaptiveFormats
            .firstOrNull { (it.type ?: "").contains("audio/mp4", ignoreCase = true) }
        val webmAudio = parsed.adaptiveFormats
            .firstOrNull { (it.type ?: "").contains("audio/webm", ignoreCase = true) }
        val fallbackAudio = parsed.adaptiveFormats
            .firstOrNull { (it.type ?: "").startsWith("audio/", ignoreCase = true) }

        fun audioUrlsFor(stream: InvidiousFormatStream?): List<String> {
            if (stream == null) return emptyList()
            return buildList {
                normalizeRelativeUrl(cleanBase, stream.url)?.let { add(it) }
                stream.itag?.takeIf { it.isNotBlank() }?.let { itag ->
                    add("$cleanBase/latest_version?id=$videoId&itag=$itag&local=true")
                }
            }
        }

        val adaptiveVideos = parsed.adaptiveFormats
            .filter {
                val type = it.type ?: ""
                type.contains("video/mp4", ignoreCase = true) || type.contains("video/webm", ignoreCase = true)
            }
            .sortedByDescending {
                val isMp4Bonus = if ((it.type ?: "").contains("mp4", ignoreCase = true)) 10_000 else 0
                val h = parseQualityHeight(it.qualityLabel ?: it.quality)
                isMp4Bonus + if (h <= 720) h else 720 - h
            }
            .take(3)

        val adaptiveMerged = buildList {
            for (v in adaptiveVideos) {
                val isWebm = (v.type ?: "").contains("webm", ignoreCase = true)
                val matchedAudio = if (isWebm) (webmAudio ?: fallbackAudio ?: mp4Audio) else (mp4Audio ?: fallbackAudio ?: webmAudio)
                val aUrls = audioUrlsFor(matchedAudio)
                if (aUrls.isEmpty()) continue
                val directV = normalizeRelativeUrl(cleanBase, v.url)
                val proxiedV = v.itag?.takeIf { it.isNotBlank() }?.let { "$cleanBase/latest_version?id=$videoId&itag=$it&local=true" }
                if (!directV.isNullOrBlank()) {
                    add(PlaybackCandidate(directV, aUrls.first()))
                }
                if (!proxiedV.isNullOrBlank()) {
                    add(PlaybackCandidate(proxiedV, aUrls.last()))
                }
            }
        }

        val allDownloads = (proxiedMuxed + directMuxed).distinct()
        val allPlayback = buildList {
            if (!hlsUrl.isNullOrBlank()) add(PlaybackCandidate(hlsUrl))
            proxiedMuxed.forEach { add(PlaybackCandidate(it)) }
            if (!dashUrl.isNullOrBlank()) add(PlaybackCandidate(dashUrl))
            addAll(adaptiveMerged)
            directMuxed.forEach { add(PlaybackCandidate(it)) }
        }.distinct()

        if (allPlayback.isEmpty()) return null
        return EndpointResolution(
            sourcePriority = 1,
            playbackCandidates = allPlayback,
            downloadCandidates = allDownloads
        )
    }

    private suspend fun fetchInvidiousJson(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", ANDROID_USER_AGENT)
            .build()
        val body = executeCancelable(request) ?: return null
        return if (body.trimStart().startsWith("{")) body else null
    }

    private suspend fun fetchFromPiped(base: String, videoId: String): EndpointResolution? {
        return try {
            val cleanBase = base.trimEnd('/')
            val request = Request.Builder()
                .url("$cleanBase/streams/$videoId")
                .header("Accept", "application/json")
                .header("User-Agent", ANDROID_USER_AGENT)
                .build()
            val body = executeCancelable(request) ?: return null
            if (!body.trimStart().startsWith("{")) return null
            val parsed = pipedAdapter.fromJson(body) ?: return null

            val muxedStreams = parsed.videoStreams
                .filter { it.videoOnly == false && !it.url.isNullOrBlank() }
                .sortedByDescending {
                    val isMp4 = it.mimeType?.contains("mp4", ignoreCase = true) == true || it.format.equals("MPEG_4", ignoreCase = true)
                    val h = parseQualityHeight(it.quality)
                    (if (isMp4) 10_000 else 0) + if (h <= 720) h else 720 - h
                }

            val sortedMuxedUrls = muxedStreams
                .mapNotNull { it.url?.takeIf { u -> u.isNotBlank() } }
                .distinct()

            val mp4DownloadUrls = muxedStreams
                .filter { it.mimeType?.contains("mp4", ignoreCase = true) == true || it.format.equals("MPEG_4", ignoreCase = true) }
                .mapNotNull { it.url?.takeIf { u -> u.isNotBlank() } }
                .distinct()

            val proxiedMuxed = sortedMuxedUrls.filter { !it.contains("googlevideo.com") }
            val directMuxed = sortedMuxedUrls.filter { it.contains("googlevideo.com") }
            val hlsUrl = parsed.hls?.takeIf { it.isNotBlank() }
            val dashUrl = parsed.dash?.takeIf { it.isNotBlank() }

            val mp4AudioUrl = parsed.audioStreams
                .filter { !it.url.isNullOrBlank() }
                .sortedByDescending { it.bitrate ?: 0L }
                .firstOrNull { it.mimeType?.contains("mp4", ignoreCase = true) == true || it.format.equals("M4A", ignoreCase = true) }
                ?.url
            val webmAudioUrl = parsed.audioStreams
                .filter { !it.url.isNullOrBlank() }
                .sortedByDescending { it.bitrate ?: 0L }
                .firstOrNull { it.mimeType?.contains("webm", ignoreCase = true) == true || it.format.equals("WEBMA", ignoreCase = true) }
                ?.url
            val anyAudioUrl = mp4AudioUrl ?: webmAudioUrl ?: parsed.audioStreams.firstOrNull { !it.url.isNullOrBlank() }?.url

            val adaptiveVideos = parsed.videoStreams
                .filter { !it.url.isNullOrBlank() }
                .sortedByDescending {
                    val isMp4 = it.mimeType?.contains("mp4", ignoreCase = true) == true || it.format.equals("MPEG_4", ignoreCase = true)
                    val h = parseQualityHeight(it.quality)
                    (if (isMp4) 10_000 else 0) + if (h <= 720) h else 720 - h
                }
                .take(4)
                .mapNotNull { v ->
                    val vUrl = v.url ?: return@mapNotNull null
                    if (v.videoOnly == false) {
                        PlaybackCandidate(vUrl)
                    } else {
                        val isWebm = v.mimeType?.contains("webm", ignoreCase = true) == true || v.format.equals("WEBM", ignoreCase = true)
                        val aUrl = if (isWebm) (webmAudioUrl ?: anyAudioUrl) else (mp4AudioUrl ?: anyAudioUrl)
                        if (!aUrl.isNullOrBlank()) PlaybackCandidate(vUrl, aUrl) else null
                    }
                }

            val allDownloads = (mp4DownloadUrls + proxiedMuxed + directMuxed).distinct()
            val allPlayback = buildList {
                if (!hlsUrl.isNullOrBlank()) add(PlaybackCandidate(hlsUrl))
                proxiedMuxed.forEach { add(PlaybackCandidate(it)) }
                if (!dashUrl.isNullOrBlank()) add(PlaybackCandidate(dashUrl))
                addAll(adaptiveVideos)
                directMuxed.forEach { add(PlaybackCandidate(it)) }
            }.distinct()

            if (allPlayback.isEmpty()) return null
            EndpointResolution(
                sourcePriority = 1,
                playbackCandidates = allPlayback,
                downloadCandidates = allDownloads
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchFromInnerTube(
        videoId: String,
        profile: InnerTubeProfile,
        visitorData: String?
    ): EndpointResolution? {
        return try {
            val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
            val clientFields = buildList {
                add(""""clientName":"${profile.name}"""")
                add(""""clientVersion":"${profile.clientVersion}"""")
                add(""""hl":"en"""")
                add(""""gl":"US"""")
                profile.deviceMake?.let { add(""""deviceMake":"$it"""") }
                profile.deviceModel?.let { add(""""deviceModel":"$it"""") }
                profile.osName?.let { add(""""osName":"$it"""") }
                profile.osVersion?.let { add(""""osVersion":"$it"""") }
                profile.androidSdkVersion?.let { add(""""androidSdkVersion":$it""") }
                if (!visitorData.isNullOrBlank()) {
                    add(""""visitorData":"$visitorData"""")
                }
            }.joinToString(",")

            val thirdPartyBlock = if (profile.embedThirdParty) {
                ""","thirdParty":{"embedUrl":"https://www.youtube.com/"}"""
            } else ""

            val payloadJson =
                """{"context":{"client":{$clientFields}$thirdPartyBlock,"user":{"lockedSafetyMode":false}},"videoId":"$safeId","contentCheckOk":true,"racyCheckOk":true}"""

            val reqBuilder = Request.Builder()
                .url("${profile.host}/youtubei/v1/player?prettyPrint=false")
                .header("Content-Type", "application/json")
                .header("User-Agent", profile.userAgent)
                .header("X-YouTube-Client-Name", profile.clientIdHeader)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Origin", profile.host)
                .header("Referer", "${profile.host}/")
                .post(payloadJson.toRequestBody("application/json".toMediaType()))

            if (!visitorData.isNullOrBlank()) {
                reqBuilder.header("X-Goog-Visitor-Id", visitorData)
            }

            val body = executeCancelable(reqBuilder.build()) ?: return null
            val parsed = innerTubeAdapter.fromJson(body) ?: return null
            extractInnerTubeResolution(parsed, userAgent = profile.userAgent, priority = profile.priority)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchFromWatchHtml(videoId: String): EndpointResolution? {
        return try {
            val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
            val req = Request.Builder()
                .url("https://www.youtube.com/watch?v=$safeId&bpctr=9999999999&has_verified=1")
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Cookie", "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            val html = executeCancelable(req) ?: return null
            val json = extractWatchHtmlPlayerJson(html) ?: return null
            val parsed = innerTubeAdapter.fromJson(json) ?: return null
            extractInnerTubeResolution(parsed, userAgent = DESKTOP_USER_AGENT, priority = 2)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractInnerTubeResolution(
        parsed: InnerTubePlayerResponse,
        userAgent: String?,
        priority: Int
    ): EndpointResolution? {
        if (parsed.playabilityStatus?.status != "OK") return null
        val streamingData = parsed.streamingData ?: return null

        val hlsUrl = streamingData.hlsManifestUrl?.takeIf { it.isNotBlank() }
        val dashUrl = streamingData.dashManifestUrl?.takeIf { it.isNotBlank() }

        val muxedStreams = streamingData.formats
            .filter { !it.url.isNullOrBlank() }
            .sortedByDescending {
                val isMp4 = it.mimeType.isNullOrBlank() || it.mimeType.contains("mp4", ignoreCase = true)
                val h = it.height ?: 360
                (if (isMp4) 10_000 else 0) + if (h <= 720) h else 720 - h
            }

        val muxedUrls = muxedStreams.mapNotNull { it.url }.distinct()
        val muxedMp4Urls = muxedStreams
            .filter { it.mimeType.isNullOrBlank() || it.mimeType.contains("mp4", ignoreCase = true) }
            .mapNotNull { it.url }
            .distinct()

        val mp4Audio = streamingData.adaptiveFormats
            .filter { !it.url.isNullOrBlank() && (it.mimeType ?: "").contains("audio/mp4", ignoreCase = true) }
            .maxByOrNull { it.bitrate ?: 0L }?.url
        val webmAudio = streamingData.adaptiveFormats
            .filter { !it.url.isNullOrBlank() && (it.mimeType ?: "").contains("audio/webm", ignoreCase = true) }
            .maxByOrNull { it.bitrate ?: 0L }?.url
        val anyAudio = mp4Audio ?: webmAudio

        val adaptiveHd = streamingData.adaptiveFormats
            .filter {
                !it.url.isNullOrBlank() &&
                    ((it.mimeType ?: "").contains("video/mp4", ignoreCase = true) ||
                        (it.mimeType ?: "").contains("video/webm", ignoreCase = true))
            }
            .sortedByDescending {
                val isMp4 = (it.mimeType ?: "").contains("mp4", ignoreCase = true)
                val h = it.height ?: 360
                (if (isMp4) 10_000 else 0) + if (h <= 720) h else 720 - h
            }
            .take(4)
            .mapNotNull { fmt ->
                val vUrl = fmt.url ?: return@mapNotNull null
                val isWebm = (fmt.mimeType ?: "").contains("webm", ignoreCase = true)
                val aUrl = if (isWebm) (webmAudio ?: anyAudio) else (mp4Audio ?: anyAudio)
                if (!aUrl.isNullOrBlank()) PlaybackCandidate(vUrl, aUrl, userAgent) else null
            }

        // Audio-only fallback for Music Art Tracks if only audio adaptive formats exist
        val audioOnlyFallback = if (muxedUrls.isEmpty() && hlsUrl.isNullOrBlank() && adaptiveHd.isEmpty() && !anyAudio.isNullOrBlank()) {
            listOf(PlaybackCandidate(anyAudio, null, userAgent))
        } else emptyList()

        val allPlayback = buildList {
            muxedUrls.forEach { add(PlaybackCandidate(it, null, userAgent)) }
            if (!hlsUrl.isNullOrBlank()) add(PlaybackCandidate(hlsUrl, null, userAgent))
            if (!dashUrl.isNullOrBlank()) add(PlaybackCandidate(dashUrl, null, userAgent))
            addAll(adaptiveHd)
            addAll(audioOnlyFallback)
        }.distinct()

        if (allPlayback.isEmpty()) return null
        return EndpointResolution(
            sourcePriority = priority,
            playbackCandidates = allPlayback,
            downloadCandidates = muxedMp4Urls.ifEmpty { muxedUrls }
        )
    }

    private suspend fun executeCancelable(request: Request): String? = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val text = if (resp.isSuccessful) {
                        try {
                            resp.body?.string()
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                    if (cont.isActive) cont.resume(text)
                }
            }
        })
    }

    companion object {
        const val ANDROID_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        private val sharedMoshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        private val genericListAdapter = sharedMoshi.adapter<List<Any>>(
            Types.newParameterizedType(List::class.java, Any::class.java)
        )
        private val pipedInstancesAdapter = sharedMoshi.adapter<List<PipedInstanceEntry>>(
            Types.newParameterizedType(List::class.java, PipedInstanceEntry::class.java)
        )

        fun normalizeRelativeUrl(base: String, rawUrl: String?): String? {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isBlank()) return null
            val cleanBase = base.trimEnd('/')
            return when {
                trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
                trimmed.startsWith("/") -> "$cleanBase$trimmed"
                else -> "$cleanBase/$trimmed"
            }
        }

        fun parseQualityHeight(quality: String?): Int {
            if (quality == null) return 0
            val digits = quality.takeWhile { it.isDigit() }
            return digits.toIntOrNull() ?: 0
        }

        fun parseInvidiousInstancesJson(json: String): List<String> {
            return try {
                val root = genericListAdapter.fromJson(json) ?: return emptyList()
                val urls = mutableListOf<String>()
                for (entry in root) {
                    val pair = entry as? List<*> ?: continue
                    val meta = pair.getOrNull(1) as? Map<*, *> ?: continue
                    val type = meta["type"] as? String
                    val apiEnabled = meta["api"] as? Boolean ?: false
                    val uri = meta["uri"] as? String ?: continue
                    val monitor = meta["monitor"] as? Map<*, *>
                    val monitorDown = monitor?.get("down") as? Boolean ?: false
                    val usesCloudflare = (meta["cloudflare"] as? Boolean) == true
                    if (type == "https" && apiEnabled && !monitorDown && !usesCloudflare && uri.startsWith("https://")) {
                        urls.add(uri.trimEnd('/'))
                    }
                    if (urls.size >= 12) break
                }
                urls
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parsePipedInstancesJson(json: String): List<String> {
            return try {
                val entries = pipedInstancesAdapter.fromJson(json) ?: return emptyList()
                entries
                    .mapNotNull { it.apiUrl?.trimEnd('/') }
                    .filter { it.startsWith("https://") }
                    .take(12)
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseTeamPipedMarkdown(markdown: String): List<String> {
            val urlRegex = Regex("""https://[^\s|)"'<>]+""")
            return urlRegex.findAll(markdown)
                .map { it.value.trimEnd('/') }
                .filter { url ->
                    url.startsWith("https://") &&
                        !url.contains("github.com") &&
                        !url.contains("uptime") &&
                        !url.contains("/registered/badge") &&
                        !url.endsWith("piped.video")
                }
                .distinct()
                .take(12)
                .toList()
        }

        fun extractVisitorDataFromText(raw: String): String? {
            val jsonMatch = Regex(""""visitorData"\s*:\s*"([^"]+)"""").find(raw)
            if (jsonMatch != null) return jsonMatch.groupValues[1]
            val tokenMatch = Regex(""""(Cg[a-zA-Z0-9_%-]{16,})"""").find(raw)
            return tokenMatch?.groupValues?.getOrNull(1)
        }

        fun extractWatchHtmlPlayerJson(html: String): String? {
            val markers = listOf(
                "var ytInitialPlayerResponse = ",
                "ytInitialPlayerResponse = ",
                """"playerResponse":"""
            )
            var braceStart = -1
            for (marker in markers) {
                val idx = html.indexOf(marker)
                if (idx >= 0) {
                    val after = idx + marker.length
                    val openIdx = html.indexOf('{', after)
                    if (openIdx >= 0 && openIdx - after < 32) {
                        braceStart = openIdx
                        break
                    }
                }
            }
            if (braceStart < 0) return null

            var depth = 0
            var inString = false
            var escaped = false
            for (i in braceStart until html.length) {
                val ch = html[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\' && inString) {
                    escaped = true
                    continue
                }
                if (ch == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) {
                            return html.substring(braceStart, i + 1)
                        }
                    }
                }
            }
            return null
        }
    }
}
