package org.openreader.feature.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    @Test
    fun comparesSemanticVersionsWithoutLexicographicOrdering() {
        assertTrue(UpdatePolicy.isNewer("v1.10.0", "1.9.9"))
        assertTrue(UpdatePolicy.isNewer("2.0.0", "1.99.99"))
        assertFalse(UpdatePolicy.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdatePolicy.isNewer("1.0.1", "1.0.2"))
    }

    @Test
    fun rejectsInvalidVersions() {
        assertNull(UpdatePolicy.versionFromTag("release-1.2.3"))
        assertNull(UpdatePolicy.versionFromTag("v1.2"))
        assertFalse(UpdatePolicy.isNewer("v2.0.0", "development"))
    }

    @Test
    fun acceptsOnlyTheRepositoryReleaseHost() {
        assertTrue(
            UpdatePolicy.isAllowedDownload(
                "https://github.com/neri-gut/Ereader/releases/download/v1.1.0/openreader-release.apk"
            )
        )
        assertFalse(
            UpdatePolicy.isAllowedDownload(
                "https://github.com.evil.example/neri-gut/Ereader/releases/download/v1.1.0/openreader-release.apk"
            )
        )
        assertFalse(
            UpdatePolicy.isAllowedDownload(
                "http://github.com/neri-gut/Ereader/releases/download/v1.1.0/openreader-release.apk"
            )
        )
    }

    @Test
    fun validatesGitHubAssetDigest() {
        val hash = "a".repeat(64)
        assertEquals(hash, UpdatePolicy.normalizeSha256("sha256:${hash.uppercase()}"))
        assertNull(UpdatePolicy.normalizeSha256(hash.take(63)))
        assertNull(UpdatePolicy.normalizeSha256("md5:$hash"))
    }
}
