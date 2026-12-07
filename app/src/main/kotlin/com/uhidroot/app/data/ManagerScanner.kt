package com.uhidroot.app.data

import android.content.pm.ApplicationInfo
import com.uhidroot.app.domain.model.ManagerCandidate
import android.content.pm.PackageManager
import java.io.File

/** Finds root-manager candidates and orders them for ksud resolution. */
object ManagerScanner {
    /** Built-in KernelSU-family and APatch managers, priority order. */
    val BUILTIN = listOf(
        "me.weishu.kernelsu.pr",
        "me.weishu.kernelsu",
        "com.sukisu.nova.pr",
        "com.sukisu.nova",
        "com.sukisu.ultra.pr",
        "com.sukisu.ultra",
        "com.resukisu.resukisu",
        "org.bakasu.bakasu",
        "com.kowx712.supermanager",
        "me.bmax.apatch",
    )

    private val DAEMON_LIBS = listOf("libksud.so", "libapd.so")

    /**
     * SukiSU Nova 的构建会随机化 native 库名（libksud.so → liblaapkjdiji.so 之类），
     * 因此固定文件名不再是可靠判据。随机化只改名字，ksud 里的 late-load 帮助文本和
     * 内嵌的 *_kernelsu.ko 资源名仍在，按内容识别即可。
     *
     * 只对“像随机化库名”的文件做内容扫描，避免遍历/读取游戏等无关 App 的大 .so。
     */
    private val RANDOMIZED_DAEMON_NAME = Regex("^lib[a-z]{8,}\\.so$")
    private val DAEMON_MARKERS = listOf("late-load", "_kernelsu.ko")
    private const val MIN_DAEMON_BYTES = 1L * 1024 * 1024
    private const val MAX_DAEMON_BYTES = 32L * 1024 * 1024
    private const val SCAN_CHUNK_BYTES = 256 * 1024

    /**
     * Returns the first supported manager daemon binary in [nativeLibDir], or null.
     * [packageName] lets a known manager scan every library in its own directory;
     * unrelated apps are limited to random-looking names so games are not read.
     */
    fun findDaemonBinary(nativeLibDir: String?, packageName: String? = null): File? {
        val dir = nativeLibDir
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf(File::isDirectory)
            ?: return null

        DAEMON_LIBS.forEach { name ->
            File(dir, name).takeIf(File::isFile)?.let { return it }
        }

        val knownManager = packageName != null &&
            (packageName in BUILTIN ||
                packageName.contains("sukisu", ignoreCase = true) ||
                packageName.contains("kernelsu", ignoreCase = true))
        return dir.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.startsWith("lib") && it.name.endsWith(".so") }
            ?.filter { knownManager || RANDOMIZED_DAEMON_NAME.matches(it.name) }
            ?.filter { it.length() in MIN_DAEMON_BYTES..MAX_DAEMON_BYTES }
            ?.firstOrNull(::containsDaemonMarkers)
    }

    /**
     * Byte-level marker search, used only for randomly renamed SukiSU Nova daemons.
     * All markers must be present: small JNI libraries also carry the string
     * "late-load" (Natives.isLateLoadMode), but only ksud embeds the module assets.
     */
    private fun containsDaemonMarkers(file: File): Boolean {
        val needles = DAEMON_MARKERS.map { it.toByteArray(Charsets.ISO_8859_1) }
        val found = BooleanArray(needles.size)
        val overlap = (needles.maxOf { it.size } - 1).coerceAtLeast(0)
        val buf = ByteArray(SCAN_CHUNK_BYTES)
        var carry = 0
        try {
            file.inputStream().buffered(1 shl 20).use { input ->
                while (true) {
                    val read = input.read(buf, carry, buf.size - carry)
                    if (read <= 0) break
                    val end = carry + read
                    for (i in needles.indices) {
                        if (!found[i] && indexOf(buf, needles[i], end) >= 0) found[i] = true
                    }
                    if (found.all { it }) return true
                    carry = minOf(overlap, end)
                    System.arraycopy(buf, end - carry, buf, 0, carry)
                }
            }
        } catch (_: Exception) {
            return false
        }
        return false
    }

    /** Index of [needle] in the first [end] bytes of [haystack], or -1. */
    private fun indexOf(haystack: ByteArray, needle: ByteArray, end: Int): Int {
        val last = end - needle.size
        var i = 0
        outer@ while (i <= last) {
            var j = 0
            while (j < needle.size) {
                if (haystack[i + j] != needle[j]) {
                    i++
                    continue@outer
                }
                j++
            }
            return i
        }
        return -1
    }

    /**
     * All non-system apps, compatible first. Relies on QUERY_ALL_PACKAGES;
     * if that permission is ever dropped, filter to BUILTIN here.
     */
    @Suppress("DEPRECATION")
    fun scan(pm: PackageManager, selfPackage: String): List<ManagerCandidate> =
        pm.getInstalledPackages(0)
            .asSequence()
            .mapNotNull { pi -> pi.applicationInfo?.let { pi to it } }
            .filter { (pi, _) -> pi.packageName != selfPackage }
            .filter { (_, ai) -> (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { (pi, ai) ->
                ManagerCandidate(
                    packageName = pi.packageName,
                    label = ai.loadLabel(pm).toString(),
                    hasKsud = findDaemonBinary(ai.nativeLibraryDir, pi.packageName) != null,
                    builtin = pi.packageName in BUILTIN,
                )
            }
            .sortedWith(sortComparator())
            .toList()

    /** Pure sort, extracted so it is testable without a PackageManager. */
    fun sortComparator() = compareByDescending<ManagerCandidate> { it.builtin && it.hasKsud }
        .thenByDescending { it.hasKsud }
        .thenBy { it.label.lowercase() }

    /** Chosen package first, then the rest of the built-ins in priority order。
     *  生产路径已不再调用（原调用者 resolveDaemonBinary 已删），保留给单测覆盖优先级逻辑。 */
    fun resolvePackages(chosen: String?): List<String> =
        if (chosen.isNullOrBlank()) BUILTIN
        else listOf(chosen) + BUILTIN.filter { it != chosen }
}
