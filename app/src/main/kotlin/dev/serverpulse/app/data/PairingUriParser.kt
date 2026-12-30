package dev.serverpulse.app.data

import androidx.core.net.toUri

data class ParsedPairingLink(
    val name: String,
    val primaryUrl: String,
    val fallbackUrl: String,
    val token: String
)

sealed class PairingParseResult {
    data class Success(val link: ParsedPairingLink) : PairingParseResult()
    data class Error(val message: String) : PairingParseResult()
}

/**
 * Parses ServerPulse pairing URIs of the form:
 * serverpulse://add?name=Home%20NAS&primary=http://100.x.x.x:8787&fallback=http://192.168.0.x:8787&token=...
 */
object PairingUriParser {

    fun parse(rawInput: String): PairingParseResult {
        val raw = rawInput.trim()
        if (raw.isEmpty()) {
            return PairingParseResult.Error("Pairing link is empty.")
        }
        val uri = runCatching { raw.toUri() }.getOrNull()
            ?: return PairingParseResult.Error("Malformed URI syntax.")

        if (!uri.scheme.equals("serverpulse", ignoreCase = true)) {
            return PairingParseResult.Error("Invalid scheme: expected serverpulse://add?...")
        }
        val host = uri.host.orEmpty()
        val path = uri.path.orEmpty()
        if (!host.equals("add", ignoreCase = true) && !path.equals("/add", ignoreCase = true)) {
            return PairingParseResult.Error("Unsupported pairing action: expected serverpulse://add?...")
        }

        val primary = ServerRepository.normalizeUrl(uri.getQueryParameter("primary").orEmpty())
        val fallback = ServerRepository.normalizeUrl(uri.getQueryParameter("fallback").orEmpty())
        val token = uri.getQueryParameter("token").orEmpty().trim()
        val name = uri.getQueryParameter("name").orEmpty().trim()

        if (primary.isBlank() && fallback.isBlank()) {
            return PairingParseResult.Error("Pairing link is missing a 'primary' server URL.")
        }
        val effectivePrimary = if (primary.isNotBlank()) primary else fallback
        val effectiveFallback = if (primary.isNotBlank() && fallback != primary) fallback else ""

        if (!effectivePrimary.startsWith("http://") && !effectivePrimary.startsWith("https://")) {
            return PairingParseResult.Error("Primary URL must use http:// or https://.")
        }
        if (token.isBlank()) {
            return PairingParseResult.Error("Pairing link is missing the required 'token' parameter.")
        }
        if (token.length < 8) {
            return PairingParseResult.Error("Token in pairing link looks too short.")
        }

        return PairingParseResult.Success(
            ParsedPairingLink(
                name = name.ifBlank { "My Server" },
                primaryUrl = effectivePrimary,
                fallbackUrl = effectiveFallback,
                token = token
            )
        )
    }
}
