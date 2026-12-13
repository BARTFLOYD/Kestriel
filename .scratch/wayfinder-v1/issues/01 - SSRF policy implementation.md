# SSRF policy implementation

Labels: `wayfinder:task`
Parent: wayfinder-v1 map
Status: closed
Blocked by: (none — product policy locked in chart)

## Question

Implement the locked SSRF policy for download and Cobalt media fetches:

- Media / resolved download URLs: `https` only; after DNS resolve, reject non-global addresses (loopback, RFC1918, link-local, etc.); on every redirect, re-validate the next URL the same way before following.
- Cobalt **base** URL: allow user-typed host that may be LAN; still require `https` and no userinfo; media URLs returned by Cobalt still go through the strict public check.
- Do not enqueue a Cobalt `url` until the check passes.
- Show Cobalt media URL and require a confirm tap before enqueue (per security findings).

Where should the check live (OkHttp interceptor vs `DownloadEngine` / `CobaltClient` call sites)? Prefer the smallest change that cannot be bypassed by a new caller.

## Answer

**Decision / implementation (2026-12-13)**

Checks live in three reinforcing layers (smallest set that a new caller cannot easily bypass):

1. **`com.kestriel.net.UrlSafety`** — pure helpers: `checkMediaUrl` / `checkCobaltBaseUrl` (scheme https, no userinfo; media rejects non-global literals and optional DNS; cobalt base allows LAN).
2. **Strict media `OkHttpClient`** in `DefaultAppContainer`: `followRedirects(false)` + network interceptor that aborts if the connected peer is non-global. Cobalt uses a separate client without that interceptor so LAN bases work.
3. **Call sites:** `DownloadEngine` validates URL and each redirect hop; `DownloadCoordinator.enqueueAndPump` refuses unsafe media; `CobaltClient` validates base and gates returned tunnel/redirect/picker URLs; Settings rejects bad cobalt bases on save; Browser requires confirm tap showing the Cobalt media URL before enqueue.

Unit tests: `UrlSafetyTest` (http/userinfo/localhost/RFC1918 reject; public https ok without DNS; cobalt LAN base ok).
