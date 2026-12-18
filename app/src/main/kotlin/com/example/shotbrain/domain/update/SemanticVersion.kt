package com.example.shotbrain.domain.update

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class GitHubReleaseInfo(
    val tagName: String,
    val version: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkAsset: ReleaseAsset?,
)

object SemanticVersion {

    private val versionRegex = Regex("(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?")

    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    fun parseTriple(raw: String): Triple<Int, Int, Int>? {
        val cleaned = normalize(raw)
        val match = versionRegex.find(cleaned) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: 0
        val patch = match.groupValues[3].toIntOrNull() ?: 0
        return Triple(major, minor, patch)
    }

    fun isNewer(candidate: String, current: String): Boolean {
        val cand = parseTriple(candidate) ?: return false
        val curr = parseTriple(current) ?: return false
        if (cand.first != curr.first) return cand.first > curr.first
        if (cand.second != curr.second) return cand.second > curr.second
        return cand.third > curr.third
    }

    fun selectBestApkAsset(
        assets: List<ReleaseAsset>,
        supportedAbis: List<String>,
    ): ReleaseAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null

        for (abi in supportedAbis) {
            val match = apks.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (match != null) return match
        }

        val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        val universal = apks.firstOrNull { asset ->
            knownAbis.none { abi -> asset.name.contains(abi, ignoreCase = true) }
        }
        return universal ?: apks.singleOrNull()
    }
}
