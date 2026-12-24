# Room schema export

`exportSchema = true` writes versioned JSON under this directory via KSP:

```
app/schemas/com.kestriel.data.db.KestrielDatabase/3.json
```

After a local or CI `assembleDebug` / `kspDebugKotlin`, commit the generated JSON so migrations stay reviewable.

Do not hand-edit the JSON; regenerate from entity changes.
