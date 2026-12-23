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

Pass baseline: no purple gradient, no emoji icons, sentence-case chips, CMYK roles, bottom nav primary 4.

### UI ergonomics pass (2026-12-23)

Applied Master Rulebook adaptations across screens:

- **Shell** — MoreRow minTouch 48.dp
- **Downloads** — 4 status filters (All/Active/Done/Failed); conditional Pause/Resume/Cancel; EmptyHint for empty + no-match; Enqueue primary
- **Vault** — Create progressive; Unlock primary when locked; Lock when unlocked; Delete confirm dialog
- **Playlists** — EmptyHint; Delete confirm; Move up/down sentence labels; minTouch rows
- **Library** — Favorite primary; Seal only when vault unlocked (≤2 row actions)
- **Browser** — Close-tab hit ≥ minTouch; Address label; Download primary + Page URL secondary; Lists toggle
- **Settings** — Extractor copy one line
- **MediaListRow** — only render non-null actions; action row minTouch

Residual (tablet smoke): Browser density on phone still high; Playlists “add from library” still first-16 list (search sheet later if needed).

---

## Master AI Design & Ergonomics Rulebook (adopted 2026-12-23)

Source: hardened production specification (Hick / Fitts / Miller / Doherty + 30 anti-slop tells + Human Craft Index).  
Web/Tailwind/Framer originals are **translated** to Compose + Material 3 + Kestriel tokens. Do not paste Tailwind classes or Framer primitives into this codebase.

### Cognitive & ergonomic hard floors (Compose)

| Rule | Kestriel translation |
|------|----------------------|
| **Hick's Law** (`n ≤ 4` primary) | Bottom nav keeps 4 primaries (Files · Web · DL · Vault). Settings / Playlists stay in More. Never put 5+ competing primary CTAs on one surface. |
| **Fitts's Law** | `MaterialTheme.spacing.minTouch` = **48.dp**. All interactive targets (icon buttons, rows, chips) must meet or exceed this via `Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)` or padded hit area. Spacing between targets ≥ 8.dp. |
| **Miller / chunking** | Lists and choice groups stay under ~7±2 without section breaks or progressive disclosure. |
| **Doherty** | Visual feedback < 100 ms (press scale / state). Network > 400 ms → skeleton or progress, never empty unstyled layout. |
| **8pt spatial scale** | Use only `KestrielSpacing` tokens (`xxs` 4 → `xl` 32). No arbitrary `17.dp`. Label-to-control ~6–8.dp, field-to-field 16–20.dp, section 32+. |
| **Sentence case** | All labels, buttons, chips, nav: "Save changes", not "Save Changes". Already house rule. |
| **One primary CTA** | Matches Taste + existing EmptyHint pattern. Secondary actions go to overflow / More. |
| **Progressive disclosure** | Forms / settings with >6 fields: collapse advanced into expandable sections. |
| **Recognition over recall** | Recent, tags, clear recovery text on empty / error / permission. |
| **Peak-End / empty states** | EmptyHint is the standard: short title + one line + one primary action. |

### Motion (Compose Animation)

- Prefer `spring(stiffness = 400–500, damping = 28–30)` or short tween 150–250 ms.
- Micro (press, toggle): 150–200 ms.
- Component (sheet, dropdown): 200–250 ms.
- Modal / screen: 250–300 ms max.
- Always respect `LocalAccessibilityManager` / reduced-motion: fall back to near-instant or no scale/opacity theatre.
- No scroll-driven fade-in on static text. Motion only on interactive or state change.

### Anti-slop (Kestriel-specific)

Already banned and reinforced by this rulebook:

- No purple→blue gradients or gradient text
- No glassmorphism overuse / floating sparkles / emoji-as-icon
- No eyebrow / tracked-uppercase kickers
- No card-in-card as structure
- No generic marketing copy ("supercharge", "quiet revolution")
- No Inter / Space Grotesk default stacks (we use Fraunces + Source Sans 3)
- No left-border accent cards as decoration
- Destructive actions spatially separated from primary confirm

Human Craft Index target for any UI change: **≥ 90** before merge. Score drops on high-severity slop, math violations (touch < 48.dp, >4 primary CTAs), or missing reduced-motion / contrast.

### Enforcement for agents

When generating or refactoring Compose UI for Kestriel:

1. Prefer existing tokens (`MaterialTheme.spacing`, `KestrielTypography`, `KestrielShapes`, CMYK worlds).
2. Run mental checklist: Hick ≤4, Fitts ≥48.dp, sentence case, one primary, empty has recovery, no banned tells.
3. Do not introduce Framer / Tailwind / shadcn patterns. Translate intent only.
4. After edit, verify Screens / components still compile and respect high-risk import hygiene (see project memory).

This layer sits on top of Taste + Hallmark + Impeccable. When conflict, Kestriel product truth (offline player, theatre-dark, single-user) wins.
