package com.liteserve.http.server

import com.liteserve.http.model.IpFilterMode
import java.net.InetAddress

object IpFilter {

    fun isAllowed(clientIp: String, mode: IpFilterMode, rules: List<String>): Boolean {
        val normalizedIp = normalizeIp(clientIp)
        return when (mode) {
            IpFilterMode.ALLOW_ALL -> true
            IpFilterMode.WHITELIST -> {
                if (rules.isEmpty()) return false
                rules.any { matchesRule(normalizedIp, it) }
            }
            IpFilterMode.BLACKLIST -> {
                rules.none { matchesRule(normalizedIp, it) }
            }
        }
    }

    private fun normalizeIp(ip: String): String {
        val trimmed = ip.trim()
        return when {
            trimmed.startsWith("::ffff:", ignoreCase = true) -> trimmed.substring(7)
            trimmed == "0:0:0:0:0:0:0:1" -> "::1"
            else -> trimmed
        }
    }

    fun matchesRule(clientIp: String, rawRule: String): Boolean {
        val rule = rawRule.trim()
        if (rule.isEmpty()) return false
        if (rule == "*") return true
        if (rule.equals(clientIp, ignoreCase = true)) return true

        // Wildcard matching (e.g., 192.168.1.*)
        if (rule.contains('*')) {
            val pattern = "^" + rule.split('*').joinToString(".*") { Regex.escape(it) } + "$"
            val regex = Regex(pattern, RegexOption.IGNORE_CASE)
            return regex.matches(clientIp)
        }

        // CIDR matching (e.g., 192.168.1.0/24)
        if (rule.contains('/')) {
            val parts = rule.split('/', limit = 2)
            val prefixLen = parts[1].toIntOrNull() ?: return false
            return matchesCidr(clientIp, parts[0], prefixLen)
        }

        return false
    }

    private fun matchesCidr(clientIp: String, networkIp: String, prefixLen: Int): Boolean {
        return try {
            val clientBytes = InetAddress.getByName(clientIp).address
            val netBytes = InetAddress.getByName(networkIp).address
            if (clientBytes.size != netBytes.size) return false
            val maxBits = clientBytes.size * 8
            if (prefixLen < 0 || prefixLen > maxBits) return false

            var remaining = prefixLen
            for (i in clientBytes.indices) {
                if (remaining <= 0) break
                val mask = if (remaining >= 8) 0xFF else (0xFF shl (8 - remaining)) and 0xFF
                if ((clientBytes[i].toInt() and mask) != (netBytes[i].toInt() and mask)) {
                    return false
                }
                remaining -= 8
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
