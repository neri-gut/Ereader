package org.openreader.feature.updater

data class ReleaseInfo(
    val version: String,
    val downloadUrl: String,
    val expectedSha256: String,
    val sizeBytes: Long
)

object UpdatePolicy {
    const val APK_ASSET_NAME = "openreader-release.apk"
    private const val DOWNLOAD_PREFIX =
        "https://github.com/neri-gut/Ereader/releases/download/"
    private val VERSION = Regex("^[0-9]+\\.[0-9]+\\.[0-9]+$")
    private val SHA256 = Regex("^[0-9a-f]{64}$")

    fun versionFromTag(tag: String): String? =
        tag.removePrefix("v").takeIf { VERSION.matches(it) }

    fun isNewer(candidate: String, current: String): Boolean {
        val left = versionFromTag(candidate) ?: return false
        val right = versionFromTag(current) ?: return false
        val leftParts = left.split('.').map(String::toLong)
        val rightParts = right.split('.').map(String::toLong)
        return leftParts.zip(rightParts).fold(0) { result, (a, b) ->
            if (result == 0) a.compareTo(b) else result
        } > 0
    }

    fun isAllowedDownload(url: String): Boolean = url.startsWith(DOWNLOAD_PREFIX)

    fun normalizeSha256(value: String): String? =
        value.removePrefix("sha256:").lowercase().takeIf { SHA256.matches(it) }
}

enum class UpdateStage {
    IDLE,
    CHECKING,
    CURRENT,
    AVAILABLE,
    DOWNLOADING,
    READY,
    INSTALLING
}

data class UpdateUiState(
    val currentVersion: String,
    val stage: UpdateStage = UpdateStage.IDLE,
    val release: ReleaseInfo? = null,
    val progress: Int = 0,
    val message: String? = null,
    val error: String? = null
)
