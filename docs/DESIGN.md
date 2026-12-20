# Kestriel visual system

Stack used for UI judgment:

| Skill | Role for Kestriel |
|-------|-------------------|
| **Taste Skill** ([Leonxlnx/taste-skill](https://github.com/Leonxlnx/taste-skill) · `design-taste-frontend`) | Art direction: one idea per surface, anti-slop bans, plain product language, deal a direction before polish |
| **Hallmark** | Hard floor: tokens only, no eyebrow/tracked caps, no purple–blue costume, focus-visible, reduced-motion |
| **Impeccable** | Product craft: contrast, spacing, states, type measure, polish on existing Compose screens |

Taste Skill is strongest on **websites / portfolios / dashboards**. Kestriel is a **native player app**. We take its *judgment* (direction before markup, ban generic AI chrome, real product UI not stock cards) and apply it through Compose + this file — not its HTML starter kit or browser checker.

## Product truth

Offline-first media player & downloader. Single user. Theatre-dark. No ads, no cast costume, no status-saver clone.

## Colour — CMYK source of truth

Authored in CMYK, converted to sRGB for Compose. Roles **60 / 30 / 10**:

| Role | Use |
|------|-----|
| 60% dominant | background, large surfaces |
| 30% secondary | surfaceVariant, meta, chrome |
| 10% accent | primary actions, selection |

### Worlds (`ThemeWorlds`)

| id | 60 | 30 | 10 |
|----|----|----|-----|
| `egg` | Navy | Egg shell | Blood |
| `lambo` | Charcoal | Metallic chrome | Gold |
| `obsidian` | Obsidian | Ice | Ember |
| `forest` | Forest | Mist | Amber |
| `custom` | user CMYK `C,M,Y,K` (0–100) or `#RRGGBB` | | |

## Type

- Display: Fraunces
- Body / UI: Source Sans 3
- Labels: sentence case, untracked (Hallmark #9)

## Layout density (XPlayer-informed, not clone)

- Bottom primary: Files · Web · DL · Vault
- Settings / Playlists in More sheet
- Empty: title + one line + one primary action
- Player: transport first; secondary behind More

## Taste Skill house rules we keep (native adaptation)

- One primary action per screen
- No purple–blue decorative gradients
- No card-in-card stacks as structure
- No eyebrow / kicker above headings
- No emoji-as-icon
- Copy names the action and the recovery (errors, empty, permission)
- Deal a world (palette + density) before adding decoration

## States required

empty · loading · error · permission denied · extract fail — each with recovery.

## Contrast

Body ≥ 4.5:1. Accent only on the 10% interactive layer.

## Install Taste Skill for agents (optional)

```bash
npx skills add https://github.com/Leonxlnx/taste-skill --skill "design-taste-frontend"
```

Website: https://www.tasteskill.dev  
Repo: https://github.com/Leonxlnx/taste-skill


## Taste deal (2026-12-19)

Ran `style.mjs software … --from viewport,script,courier,catalogue,stencil --start`.

**Primary direction for product chrome: `stencil`**
- Make one cut count; keep words outside it
- Center the name; balance secondary actions
- On phone/tablet: outline clear, words below the mark

**Tool surfaces lean `viewport`:** close view inside the tool (player, library row, download row) — not marketing sections.

Variance: low–medium (trust app). Motion: quiet (hover/press only; no scroll theatre). Density: medium (XPlayer-class lists).

## Critique (Taste + Hallmark + Impeccable)

Biggest issues first:

1. **Copy still mixed** — some screens explain too much in Settings body; prefer one line + control (Taste plain language).
2. **Probe line uses middle dots** (` · `) in PlayerChrome — Hallmark/Taste ration meta separators; prefer single thin meta line or separate labels.
3. **Theme chips long labels** — "Egg / Navy / Blood" is three ideas; shorten to one name (Egg, Lambo, Obsidian, Forest).
4. **Empty states** — Downloads has good action-first EmptyHint; confirm Library/Vault match the same pattern (title, one line, one button).
5. **No browser gate** — Taste gate is HTML/Chrome; for APK, tablet smoke + contrast check replaces it.

Pass: no purple gradient, no emoji icons, sentence-case chips, CMYK roles, bottom nav primary 4.

## Next polish (if shipping UI pass)

- Shorten theme chip labels
- Soften Settings intro to one sentence
- Replace stacked ` · ` probe with compact chips or two-line meta
