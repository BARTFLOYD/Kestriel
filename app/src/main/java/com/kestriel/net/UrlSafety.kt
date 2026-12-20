package com.kestriel.net

import java.net.InetAddress
import java.net.URI

/**
 * SSRF guards for outbound HTTP.
 *
 * Media / download / extractor-returned URLs: https, no userinfo,
 * host must resolve to a global unicast address.
 */
object UrlSafety {

    sealed class Check {
        data object Ok : Check()
        data class Reject(val reason: String) : Check()
    }

    /** Media URLs from yt-dlp, WebView sniffer, or direct enqueue. */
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

    fun requireMediaUrl(raw: String, resolveDns: Boolean = true) {
        when (val c = checkMediaUrl(raw, resolveDns)) {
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
            false
        }
    }

    fun isNonGlobal(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress) return true
        if (addr.isLoopbackAddress) return true
        if (addr.isLinkLocalAddress) return true
        if (addr.isSiteLocalAddress) return true
        if (addr.isMulticastAddress) return true
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xff
            val b1 = bytes[1].toInt() and 0xff
            if (b0 == 100 && b1 in 64..127) return true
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
