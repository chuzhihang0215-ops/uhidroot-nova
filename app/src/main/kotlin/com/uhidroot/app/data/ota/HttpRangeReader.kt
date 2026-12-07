package com.uhidroot.app.data.ota

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads byte ranges of a remote file over HTTP Range requests using standard HttpURLConnection.
 *
 * 所有网络异常、非 2xx 状态码和短读都以 IOException 抛给调用方：
 * 以前静默返回 null/截断数组，会让上层把损坏的 boot.img 当成完整镜像继续解析。
 */
class HttpRangeReader(
    private val connectTimeoutMs: Int = 15000,
    private val readTimeoutMs: Int = 30000,
    private val userAgent: String = "Dalvik/2.1.0 (Linux; W; Android 17; Android Build/CP2A.260605.016)"
) {

    private fun openConnectionWithRedirects(
        urlStr: String, headers: Map<String, String>
    ): HttpURLConnection {
        var currentUrl = urlStr
        var redirects = 0
        while (redirects < 6) {
            val url = URL(currentUrl)
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", userAgent)
            /* 一加/OPPO 的 downloadCheck 只有在带 OTA 客户端头时才 302 到签名直链，
             * 否则回 200 + {"responseCode":2306}。带上它，downloadCheck 长链接可直接用。 */
            val host = url.host?.lowercase().orEmpty()
            if (host.endsWith("allawntech.com")) {
                conn.setRequestProperty("userId", "oplus-ota|16002018")
                conn.setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; Android 16)")
            }
            for ((k, v) in headers) {
                conn.setRequestProperty(k, v)
            }
            conn.connect()
            val code = conn.responseCode
            if (code in 301..303 || code in 307..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrBlank()) {
                    currentUrl = if (location.startsWith(
                            "http://", ignoreCase = true
                        ) || location.startsWith("https://", ignoreCase = true)
                    ) {
                        location
                    } else {
                        URL(url, location).toString()
                    }
                    redirects++
                    continue
                }
            }
            return conn
        }
        throw IOException("Too many redirects: $urlStr")
    }

    suspend fun fileLength(url: String): Long = withContext(Dispatchers.IO) {
        val conn = try {
            openConnectionWithRedirects(url, mapOf("Range" to "bytes=0-0"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IOException("无法连接 OTA 链接：" + (e.message ?: url), e)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code（无法读取 OTA 文件长度）")
            val contentRange = conn.getHeaderField("Content-Range")
            if (contentRange != null) {
                val slash = contentRange.lastIndexOf('/')
                if (slash != -1) {
                    contentRange.substring(slash + 1).trim().toLongOrNull()
                        ?.takeIf { it > 0 }?.let { return@withContext it }
                }
            }
            val length = conn.contentLengthLong
            if (length > 0) length
            else throw IOException("服务器未返回有效的文件长度（Content-Length/Content-Range 缺失）")
        } finally {
            conn.disconnect()
        }
    }

    private val contentRangeRegex = Regex(
        """^bytes\s+(\d+)-(\d+)/(\d+|\*)$""",
        RegexOption.IGNORE_CASE,
    )

    suspend fun read(url: String, start: Long, size: Int): ByteArray = withContext(Dispatchers.IO) {
        if (size == 0) return@withContext ByteArray(0)
        if (size < 0 || start < 0) throw IOException("非法 Range：start=$start size=$size")

        val conn = try {
            val end = start + size - 1
            openConnectionWithRedirects(url, mapOf("Range" to "bytes=$start-$end"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IOException("HTTP Range 连接失败：start=$start size=$size", e)
        }
        try {
            val code = conn.responseCode
            if (code == 416) throw IOException("服务器拒绝了 Range bytes=$start-${start + size - 1}")
            if (start > 0 && code == 200) {
                throw IOException("服务器忽略 Range 头并从文件头返回 200（请求 offset=$start）")
            }
            if (code !in 200..299) throw IOException("HTTP $code（Range bytes=$start-${start + size - 1}）")
            if (code == 206) {
                /* 206 必须带回正确的 Content-Range，否则「字节数够」也可能是错段。 */
                val contentRange = conn.getHeaderField("Content-Range")?.trim()
                    ?: throw IOException("206 缺少 Content-Range（请求 offset=$start）")
                val match = contentRangeRegex.find(contentRange)
                    ?: throw IOException("无法解析 Content-Range：$contentRange")
                val rangeStart = match.groupValues[1].toLongOrNull()
                val rangeEnd = match.groupValues[2].toLongOrNull()
                val totalRaw = match.groupValues[3]
                val requestedEnd = start + size - 1
                if (rangeStart != start || rangeEnd != requestedEnd) {
                    throw IOException(
                        "Content-Range 与请求不一致：请求 bytes=$start-$requestedEnd，返回 $contentRange",
                    )
                }
                if (totalRaw != "*") {
                    val total = totalRaw.toLongOrNull()
                    if (total == null || total <= rangeEnd) {
                        throw IOException("Content-Range 总长度非法：$contentRange")
                    }
                }
            }
            val stream = conn.inputStream
            val buffer = ByteArray(size)
            var totalRead = 0
            while (totalRead < size) {
                val count = stream.read(buffer, totalRead, size - totalRead)
                if (count == -1) break
                totalRead += count
            }
            if (totalRead != size) {
                throw IOException("短读：请求 $size 字节，实际只收到 $totalRead 字节（start=$start）")
            }
            buffer
        } finally {
            conn.disconnect()
        }
    }
}
