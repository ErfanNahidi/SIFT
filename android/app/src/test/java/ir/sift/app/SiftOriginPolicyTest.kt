package ir.sift.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiftOriginPolicyTest {
    @Test
    fun onlyTheProductionWebOriginIsTrusted() {
        assertTrue(SiftOriginPolicy.isTrustedWebOrigin("https://web.siftapp.ir/"))
        assertTrue(SiftOriginPolicy.isTrustedWebOrigin("https://web.siftapp.ir:443/cve?cve=CVE-2026-1"))
        assertFalse(SiftOriginPolicy.isTrustedWebOrigin("http://web.siftapp.ir/"))
        assertFalse(SiftOriginPolicy.isTrustedWebOrigin("https://web.siftapp.ir.evil.example/"))
        assertFalse(SiftOriginPolicy.isTrustedWebOrigin("https://user@web.siftapp.ir/"))
        assertFalse(SiftOriginPolicy.isTrustedWebOrigin("https://web.siftapp.ir:444/"))
    }

    @Test
    fun externalNavigationRequiresHttpsAndNoUserInfo() {
        assertTrue(SiftOriginPolicy.isSafeExternalUrl("https://nvd.nist.gov/vuln/detail/CVE-2026-1"))
        assertFalse(SiftOriginPolicy.isSafeExternalUrl("http://nvd.nist.gov/"))
        assertFalse(SiftOriginPolicy.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(SiftOriginPolicy.isSafeExternalUrl("https://user@safe.example/"))
    }
}
