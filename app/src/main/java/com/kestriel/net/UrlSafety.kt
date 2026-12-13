package com.kestriel.net

import java.net.InetAddress
import java.net.URI
import java.net.URL

/**
 * SSRF guards for outbound HTTP.
 *
 * Media / download URLs: https, no userinfo, host must resolve to a global unicast address.
 * Cobalt base URL: https, no userinfo; private/LAN hosts allowed (self-hosted instance).
 */
object UrlSafety {

    sealed class Check {
        data object Ok : Check()
        data class Reject(val reason: String) : Check()
    }

    /** Media and Cobalt-returned tunnel/redirect/picker URLs. */
    fun checkMediaUrl(raw: String, resolveDns: Boolean = true): Check {
        val uri = parseHttpsNoUserinfo(raw) ?: return Check.Reject("URL must be https without userinfo")
        val host = uri.host?.takeIf { it.isNotBlank() }
            ?: return Check.Reject("Missing host")
        if (isLiteralNonGlobalHost(host)) {
            return Check.Reject("Host is not a public address")
        }
        if (resolveDns) {
            val addrs = try {
                InetAddress.getAllByName(host)
            } catch (_: Exception) {
                return Check.Reject("Host could not be resolved")
            }
            if (addrs.isEmpty()) return Check.Reject("Host could not be resolved")
            if (addrs.any { isNonGlobal(it) }) {
                return Check.Reject("Host resolves to a non-public address")
            }
        }
        return Check.Ok
    }

    /** User-configured Cobalt API base (LAN allowed). */
    fun checkCobaltBaseUrl(raw: String): Check {
        val uri = parseHttpsNoUserinfo(raw) ?: return Check.Reject("Cobalt URL must be https without userinfo")
        if (uri.host.isNullOrBlank()) return Check.Reject("Missing host")
        return Check.Ok
    }

    fun requireMediaUrl(raw: String, resolveDns: Boolean = true) {
        when (val c = checkMediaUrl(raw, resolveDns)) {
            is Check.Reject -> throw UnsafeUrlException(c.reason)
            Check.Ok -> Unit
        }
    }

    fun requireCobaltBaseUrl(raw: String) {
        when (val c = checkCobaltBaseUrl(raw)) {
            is Check.Reject -> throw UnsafeUrlException(c.reason)
            Check.Ok -> Unit
        }
    }

    private fun parseHttpsNoUserinfo(raw: String): URI? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        if (!uri.isAbsolute) return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (!uri.userInfo.isNullOrEmpty()) return null
        // Reject weird hierarchical forms
        if (uri.host == null && uri.authority == null) return null
        return uri
    }

    /** Host string that is clearly a non-global literal (no DNS needed). */
    fun isLiteralNonGlobalHost(host: String): Boolean {
        val h = host.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (h == "localhost" || h.endsWith(".localhost")) return true
        return try {
            isNonGlobal(InetAddress.getByName(h))
        } catch (_: Exception) {
            // Not a literal IP — DNS path will decide.
            false
        }
    }

    fun isNonGlobal(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress) return true
        if (addr.isLoopbackAddress) return true
        if (addr.isLinkLocalAddress) return true
        if (addr.isSiteLocalAddress) return true // RFC1918 + IPv6 site-local
        if (addr.isMulticastAddress) return true
        // IPv4 CGNAT / specials often classified as site-local; also block 169.254.0.0/16 already link-local
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xff
            val b1 = bytes[1].toInt() and 0xff
            // 100.64.0.0/10 CGNAT
            if (b0 == 100 && b1 in 64..127) return true
            // 0.0.0.0/8
            if (b0 == 0) return true
        }
        return false
    }

    /** OkHttp network interceptor: reject if the established route is non-global. */
    fun assertConnectedAddressPublic(address: InetAddress?) {
        if (address == null) return
        if (isNonGlobal(address)) {
            throw UnsafeUrlException("Connected to non-public address ${address.hostAddress}")
        }
    }
}

class UnsafeUrlException(message: String) : Exception(message)
