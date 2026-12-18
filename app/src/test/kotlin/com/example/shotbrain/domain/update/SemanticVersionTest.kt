package com.example.shotbrain.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun comparesSemanticVersionsCorrectly() {
        assertTrue(SemanticVersion.isNewer("v0.2.0", "0.1.0"))
        assertTrue(SemanticVersion.isNewer("0.10.0", "0.2.9"))
        assertTrue(SemanticVersion.isNewer("v1.0.0", "0.99.99"))
        assertFalse(SemanticVersion.isNewer("v0.2.0", "0.2.0"))
        assertFalse(SemanticVersion.isNewer("0.1.9", "0.2.0"))
    }

    @Test
    fun selectsBestMatchingAbiApkAsset() {
        val arm64 = ReleaseAsset("app-arm64-v8a-release.apk", "https://example.com/arm64.apk", 80_000_000L)
        val x86 = ReleaseAsset("app-x86_64-release.apk", "https://example.com/x86.apk", 88_000_000L)
        val checksums = ReleaseAsset("checksums.txt", "https://example.com/sha256.txt", 256L)
        val assets = listOf(checksums, x86, arm64)

        assertEquals(arm64, SemanticVersion.selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals(x86, SemanticVersion.selectBestApkAsset(assets, listOf("x86_64", "x86")))

        val universal = ReleaseAsset("shotbrain-release.apk", "https://example.com/univ.apk", 90_000_000L)
        assertEquals(universal, SemanticVersion.selectBestApkAsset(listOf(checksums, universal), listOf("arm64-v8a")))
        assertNull(SemanticVersion.selectBestApkAsset(listOf(checksums), listOf("arm64-v8a")))
    }
}
