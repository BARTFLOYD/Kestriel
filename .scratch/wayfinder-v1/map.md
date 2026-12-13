# Wayfinder map: Kestriel v1.0.0
Labels: wayfinder:map

## Destination
Ship-ready Kestriel v1.0.0 (SPEC met or deferred; security/ANR bar; CI APK).

## Notes
Local-markdown tracker. Mixed decision/task. Architecture locked.

## Decisions so far
- Chart product choices (SSRF, vault gate, player bar, SAF, UI floor).
- 01 SSRF implementation closed.
- 02 Vault KST2 closed.
- 03 Vault destination wired closed.
- 04 PBKDF2 600k + iters closed.
- 05 Cobalt key EncryptedSharedPreferences closed.
- 06 Download durability = partials+resume closed.
- 07 SAF folder scan closed.
- 08 Player core+chrome closed.
- 09 UI craft floor closed.
- 10 RELEASE_NOTES.md closed.

## Not yet specified
(empty)

## Out of scope
Multi-user, DRM, Hilt, theme redesign, Rust JNI, public Cobalt hard-dep, PWA.
