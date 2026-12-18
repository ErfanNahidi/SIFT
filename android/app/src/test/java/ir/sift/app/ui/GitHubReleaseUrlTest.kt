package ir.sift.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubReleaseUrlTest {
    @Test
    fun acceptsSecureGitHubReleaseLinks() {
        val url = "https://github.com/owner/repo/releases/download/v1.0/app.apk"

        assertEquals(url, trustedGitHubReleaseUrl(url))
    }

    @Test
    fun rejectsUntrustedOrInsecureReleaseLinks() {
        listOf(
            "http://github.com/owner/repo/releases",
            "https://github.com.attacker.example/owner/repo",
            "https://attacker.example/github.com",
            "https://user@github.com/owner/repo"
        ).forEach { url ->
            assertNull(trustedGitHubReleaseUrl(url))
        }
    }
}
