package dev.serverpulse.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerRepositoryTest {

    @Test
    fun normalizeUrl_addsHttpAndTrimsSlash() {
        assertEquals("http://192.168.1.5:8787", ServerRepository.normalizeUrl("192.168.1.5:8787/"))
        assertEquals("http://100.64.0.1:8787", ServerRepository.normalizeUrl("  http://100.64.0.1:8787/// "))
        assertEquals("https://nas.example.com", ServerRepository.normalizeUrl("https://nas.example.com/"))
        assertEquals("", ServerRepository.normalizeUrl("   "))
    }

    @Test
    fun orderCandidates_prefersLastWorkingEndpoint() {
        val defaultOrder = ServerRepository.orderCandidates(
            primaryUrl = "http://primary:8787",
            fallbackUrl = "http://fallback:8787",
            preferredLabel = null
        )
        assertEquals(listOf("Primary", "Fallback"), defaultOrder.map { it.second })

        val fallbackPreferred = ServerRepository.orderCandidates(
            primaryUrl = "http://primary:8787",
            fallbackUrl = "http://fallback:8787",
            preferredLabel = "Fallback"
        )
        assertEquals(listOf("Fallback", "Primary"), fallbackPreferred.map { it.second })
    }

    @Test
    fun orderCandidates_deduplicatesIdenticalUrls() {
        val order = ServerRepository.orderCandidates(
            primaryUrl = "192.168.1.10:8787/",
            fallbackUrl = "http://192.168.1.10:8787",
            preferredLabel = "Fallback"
        )
        assertEquals(1, order.size)
        assertEquals("Primary", order.first().second)
    }

    @Test
    fun orderCandidates_handlesEmptyFallbackAndBlankPrimary() {
        val primaryOnly = ServerRepository.orderCandidates(
            primaryUrl = "http://only:8787",
            fallbackUrl = "",
            preferredLabel = "Fallback"
        )
        assertEquals(listOf("http://only:8787" to "Primary"), primaryOnly)

        val empty = ServerRepository.orderCandidates(
            primaryUrl = "   ",
            fallbackUrl = "",
            preferredLabel = null
        )
        assertTrue(empty.isEmpty())
    }
}
