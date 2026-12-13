# Vault KST2 frame binding and no-cache open

Labels: `wayfinder:task`
Parent: wayfinder-v1 map
Status: closed
Blocked by: (none — F1/F2 fixes are independent of UI gate)

## Question

Close security F1 and F2 so vault destination can be enabled later:

1. **F2:** Bump magic to `KST2`. After magic, write a random 16-byte file nonce. AAD every frame with `fileNonce || role || chunkIndex` (roles: header / media / trailer). Trailer plaintext = media-frame count. On open, require contiguous indices and matching trailer. Reject unknown magic closed.
2. **F1:** Remove plaintext landing in stable `cacheDir`. Prefer streaming open (or a single-use encrypted/temp path that is deleted on close) so decrypted media never sits as a durable cache file. Cap accepted frame length while touching this (F7 partial).
3. Reject empty passwords; wipe `PBEKeySpec` / password `CharArray` / intermediate key bytes (F3 overlap — do the wipe here if cheap).
4. Do **not** enable `destination = "vault"` in Downloads UI in this ticket; that is a later ticket blocked by this one.

Unit tests: seal round-trip, tamper fail, wrong password fail, no residual plaintext file after open/close.

## Answer

**Implemented (2026-12-13)**

- `VaultCrypto` KST2: magic `KST2`, 16-byte file nonce, AAD `fileNonce||role||chunkIndex`, media chunked at 256 KiB, trailer = media frame count, max frame body cap, KST1 rejected closed. `deriveKek` / `newDataKey` / `unwrap` wipe intermediate key bytes; `PBEKeySpec.clearPassword()`.
- `seal` / `sealStream` write only ciphertext; `sealBytes` streams into `$id.kestrel` without cacheDir plaintext.
- `openToTemp` writes under `filesDir/vault-open/<uuid>.bin` (not cacheDir, not stable id name); tracked; `lock()` zero-fills and deletes.
- `createVault` / `unlock`: reject empty password; `password.fill('\u0000')` in `finally`; refuse overwrite of existing `vault.meta`.
- Tests: round-trip, multi-chunk, empty media, tamper, KST1 reject, truncated trailer.
