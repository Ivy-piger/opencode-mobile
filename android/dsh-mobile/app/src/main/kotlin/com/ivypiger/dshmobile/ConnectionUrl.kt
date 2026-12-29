package com.ivypiger.dshmobile

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/** Validates and normalizes the address used to open the DSH web client. */
object ConnectionUrl {
    const val DEEP_LINK_SCHEME = "dshmobile"

    fun normalize(raw: String): String? {
        val input = raw.trim().trim('"', '\'', '<', '>')
        if (input.isEmpty() || input.any { it.isWhitespace() }) return null

        val candidate = if ("://" in input) input else "https://$input"
        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (!uri.rawUserInfo.isNullOrEmpty()) return null

        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host.isBlank()) return null
        if (scheme == "http" && !isPrivateHost(host)) return null

        val port = uri.port
        if (port != -1 && port !in 1..65535) return null

        val path = uri.rawPath?.takeIf { it.isNotBlank() }?.trimEnd('/') ?: ""
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        val authorityHost = when {
            host.startsWith("[") -> host
            ':' in host -> "[$host]"
            else -> host
        }
        val authorityPort = if (port == -1) "" else ":$port"
        return "$scheme://$authorityHost$authorityPort${path.ifEmpty { "/" }}$query"
    }

    /** Accepts either a dshmobile:// deep link or a URL (or text containing one). */
    fun fromIncoming(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim()
        val deepLink = try {
            URI(trimmed)
        } catch (_: Exception) {
            null
        }
        if (
            deepLink?.scheme?.lowercase(Locale.ROOT) == DEEP_LINK_SCHEME &&
            deepLink.host.equals("connect", ignoreCase = true)
        ) {
            val encoded = deepLink.rawQuery
                ?.split('&')
                ?.mapNotNull { part ->
                    val pieces = part.split('=', limit = 2)
                    if (pieces.size == 2) pieces else null
                }
                ?.firstOrNull { it[0] == "url" }
                ?.get(1)
                ?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }
                ?: return null
            return normalize(encoded)
        }

        val match = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(trimmed)
        val extracted = match?.value?.trimEnd('.', ',', ';', '!', '?', '，', '。', '；', '！', '？', ')', '）')
        return normalize(extracted ?: trimmed)
    }

    fun isPrivateHost(host: String): Boolean {
        val normalized = host.lowercase(Locale.ROOT).trimEnd('.')
        if (normalized == "localhost" || normalized == "127.0.0.1" || normalized == "::1" || normalized == "[::1]") {
            return true
        }
        val octets = parseIpv4(normalized) ?: return false
        return octets[0] == 10 ||
            octets[0] == 127 ||
            (octets[0] == 192 && octets[1] == 168) ||
            (octets[0] == 172 && octets[1] in 16..31)
    }

    /** Parses a strict dotted-decimal IPv4 address without resolving hostnames. */
    private fun parseIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for (index in parts.indices) {
            val part = parts[index]
            if (part.isEmpty() || part.length > 3 || (part.length > 1 && part.startsWith('0'))) return null
            if (part.any { it !in '0'..'9' }) return null
            val value = part.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
            octets[index] = value
        }
        return octets
    }
}
