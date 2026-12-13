package com.kestriel.cobalt

import com.kestriel.net.UnsafeUrlException
import com.kestriel.net.UrlSafety
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

sealed class CobaltResult {
    data class Tunnel(val url: String, val filename: String?) : CobaltResult()
    data class Redirect(val url: String, val filename: String?) : CobaltResult()
    data class Picker(val items: List<CobaltPickerItem>) : CobaltResult()
    data class Error(val message: String) : CobaltResult()
}

data class CobaltPickerItem(
    val type: String,
    val url: String,
    val thumb: String?,
)

/**
 * Cobalt API client. Base URL may be LAN (validated with [UrlSafety.checkCobaltBaseUrl]).
 * Returned media URLs are checked as public media URLs before leaving this client.
 */
class CobaltClient(
    private val http: OkHttpClient,
) {
    fun request(
        baseUrl: String,
        apiKey: String?,
        pageUrl: String,
    ): CobaltResult {
        try {
            UrlSafety.requireCobaltBaseUrl(baseUrl)
        } catch (e: UnsafeUrlException) {
            return CobaltResult.Error(e.message ?: "Unsafe Cobalt base URL")
        }

        val endpoint = baseUrl.trim().trimEnd('/') + "/"
        val payload = JSONObject()
            .put("url", pageUrl)
            .toString()

        val builder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")

        if (!apiKey.isNullOrBlank()) {
            builder.header("Authorization", "Api-Key $apiKey")
        }

        return try {
            http.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return CobaltResult.Error("Cobalt HTTP ${response.code}")
                }
                gateMediaUrls(parseCobalt(body))
            }
        } catch (e: Exception) {
            CobaltResult.Error(e.message ?: "Cobalt request failed")
        }
    }

    /** Reject Cobalt media targets that fail the public media SSRF check. */
    private fun gateMediaUrls(result: CobaltResult): CobaltResult = when (result) {
        is CobaltResult.Tunnel -> {
            when (val c = UrlSafety.checkMediaUrl(result.url)) {
                is UrlSafety.Check.Reject -> CobaltResult.Error("Cobalt URL blocked: ${c.reason}")
                UrlSafety.Check.Ok -> result
            }
        }
        is CobaltResult.Redirect -> {
            when (val c = UrlSafety.checkMediaUrl(result.url)) {
                is UrlSafety.Check.Reject -> CobaltResult.Error("Cobalt URL blocked: ${c.reason}")
                UrlSafety.Check.Ok -> result
            }
        }
        is CobaltResult.Picker -> {
            val safe = result.items.filter {
                UrlSafety.checkMediaUrl(it.url) is UrlSafety.Check.Ok
            }
            when {
                safe.isEmpty() -> CobaltResult.Error("Cobalt picker had no public https URLs")
                else -> CobaltResult.Picker(safe)
            }
        }
        is CobaltResult.Error -> result
    }

    companion object {
        fun parseCobalt(body: String): CobaltResult {
            val json = try {
                JSONObject(body)
            } catch (_: Exception) {
                return CobaltResult.Error("Invalid Cobalt JSON")
            }
            return when (json.optString("status")) {
                "tunnel", "stream" -> CobaltResult.Tunnel(
                    url = json.optString("url"),
                    filename = json.optString("filename").ifBlank { null },
                )
                "redirect" -> CobaltResult.Redirect(
                    url = json.optString("url"),
                    filename = json.optString("filename").ifBlank { null },
                )
                "picker" -> {
                    val items = mutableListOf<CobaltPickerItem>()
                    val arr: JSONArray = json.optJSONArray("picker") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        items += CobaltPickerItem(
                            type = o.optString("type", "video"),
                            url = o.optString("url"),
                            thumb = o.optString("thumb").ifBlank { null },
                        )
                    }
                    if (items.isEmpty()) CobaltResult.Error("Empty picker")
                    else CobaltResult.Picker(items)
                }
                "error" -> CobaltResult.Error(
                    json.optJSONObject("error")?.optString("code")
                        ?: json.optString("text", "Cobalt error"),
                )
                "local-processing" -> CobaltResult.Error(
                    "Instance requires local processing; not supported in Kestriel yet",
                )
                else -> CobaltResult.Error("Unknown Cobalt status: ${json.optString("status")}")
            }
        }
    }
}
