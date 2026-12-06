# Slushie Dash - 16-Bit ICEE Slush Rush Spiritual Successor Design & Implementation Plan

## 1. *ICEE Slush Rush* (Bay Tek Entertainment) Research Summary & Mobile Adaptation

### 1.1 Original Arcade Heritage & Core Mechanics
*ICEE Slush Rush*, developed and manufactured by **Bay Tek Entertainment**, is a fast-paced video ticket-redemption ("videmption") arcade cabinet styled after a commercial convenience-store frozen beverage machine. Released in both 2-player competitive 65-inch HD cabinet configurations and compact single-player (1P) footprints (some with an optional integrated thermal voucher printer for snack-bar coupons), it became a staple at IAAPA, movie theaters, and Dave & Buster's arcades:
- **Core 50-Cup Clock Challenge:** Players step up to a virtual beverage counter and race against a strict countdown clock (typically ~35-40 seconds on tight Dave & Buster's settings; ~20-45 seconds operator-configurable) to successfully fill **50 virtual cups** of varying sizes and flavor requests before time expires.
- **Five Physical Flavor Levers / Nozzles:** Each player station has **five oversized pull-down levers** corresponding directly to five color-coded dispenser lanes on screen:
  1. **Cherry** (Red)
  2. **Blue Raspberry** (Blue)
  3. **Green Apple** (Green)
  4. **Orange** (Orange)
  5. **Banana / Lemonade** (Yellow)
- **Precision Hold-and-Release Pouring:** Pulling down a lever triggers an optical/Hall sensor that dispenses a live stream of slush into that lane's cup. Players watch the liquid rise toward a marked target fill line near the rim and must release the lever at the exact moment the fill hits the target zone.
- **Underfill vs. Overflow / Clean-Up Lockout Penalty:**
  - Releasing early leaves the cup underfilled, requiring a follow-up pour that costs precious rhythm and seconds.
  - Holding too long pushes slush past the rim, causing a **spill/overflow** onto the drip grate. An overflow forces a mandatory virtual **Clean-Up lockout delay** that eats critical seconds off the countdown timer. On strict arcade settings, even a single spill makes clearing 50 cups virtually impossible.
- **Multi-Lane / Two-Handed Rhythm Mastery:** Multiple cups populate across the 5 lanes simultaneously. Top advantage players treat the machine like a rhythm game - watching the next lane light up before the current cup finishes, overlapping two-handed pulls across neighboring levers, and bursting multiple handles together when late-round cups line up.
- **Progressive Ticket Jackpot:** Clearing all 50 cups before `0:00` awards the major ticket jackpot (commonly starting around 250 tickets and climbing by +10 per missed attempt up to a 500-ticket cap, resetting after a win). Runs that fall short of 50 still pay standard tickets proportional to cups served.

### 1.2 Mobile Touch UX Challenges & Concrete Solutions

| Mobile UX Friction Point | Root Cause on Phones | Slushie Dash Mobile Solution |
|---|---|---|
| **Physical Pull-Levers vs. Flat Glass** | Arcade cabinets rely on tactile spring-loaded levers that players yank and release by muscle memory. | **5-Station Spring-Animated Counter (`sensorLandscape`):** `ExtendViewport(960f, 540f)` lays out 5 crisp `176 u` wide stations (`10 u` dividers) with bottom-anchored pull-handle pads (`156 x 116 u`, far above the `>= 48 u` floor) that visibly tilt down, vibrate lightly on pull, and snap back on release. |
| **Thumb/Finger Occlusion of Rising Fill Line** | On touchscreen pouring games, tapping directly on the cup hides the rising slush level and target fill marker beneath the thumb. | **Strict 3-Band Vertical Separation:** Top band (`y = 356..478`) holds translucent swirling Slush Tanks & Chrome Nozzles; Middle band (`y = 146..344`) showcases Cups & Glowing Target Fill Bands completely unobstructed; Bottom band (`y = 14..130`) hosts dedicated Pull-Handle Hold Zones (plus optional tap-on-cup column support). |
| **Two-Handed Simultaneous Pouring** | Single-pointer touch handlers block multi-cup overlap and break expert two-handed rhythm play. | **5-Pointer Isolated Multi-Touch + Drip Guard:** Tracks each active `pointerId` independently to its station (`0..4`), enabling smooth 2-to-5-finger overlapping pours. An empty-lane `EMPTY_DRIP_WARN` (`0.45 s` grate rinse lockout) prevents blind 5-finger mashing when no cup sits on a grate. |
| **Release Precision on 60-120 Hz Glass** | Glass release has no mechanical lever travel, so pure binary stops can feel sterile or overly twitchy. | **`0 ms` Start + Tunable Drip Inertia:** Pour begins instantly on touch down, with subtle drip-tail settling on release (`0.02 s` in `CASUAL`, `0.05 s` in `ARCADE`, `0.07 s` in `D&B PRO`) paired with an ascending pitch-bend audio cue as fill enters the target zone. |
| **Colorblind Ambiguity Across 5 Flavors** | Red/Green/Orange/Yellow flavor lanes can blur together for color-vision-deficient players under time pressure. | **Shape-Coded Flavor Emblems:** Every tank, nozzle knob, cup band, and handle badge carries a distinct geometric emblem (Cherry Pair, Frost Star, Leaf, Citrus Slice, Sunburst), plus a dedicated high-contrast **Colorblind Emblems** toggle in Settings. |
| **Replay Depth Beyond One 40-Second Round** | A single arcade redemption loop wears thin on mobile without structured progression or meta-goals. | **3 Modes + Offline Prize Counter:** Combines authentic **50-Cup Rush** (3 difficulty presets + offline progressive ticket jackpot), a **12-Shift Campaign** across 4 themed venues introducing Double-Layer Swirl Cups & VIP Golden Cups, **Endless Freeze**, and an offline **Prize Counter** for cosmetics (zero IAP/ads). |

---

## 2. Project Identity, Recommended Decisions, Engine Rationale & Toolchain

- **Title:** `Slushie Dash` (alternate candidate names if renamed before implementation: `Frosty Pour`, `Arctic Slush`, `Glacier Fizz`)
- **Repository Directory:** `/Users/guy/dev/android/games/slushie-dash/`
- **Package ID:** `com.happypuppy.slushiedash` (`cicd/apps.json` alias: `slushiedash`)
- **Engine & Language Selection:** **libGDX `1.14.2` (Kotlin, JVM `17`)**
  - *Why libGDX over Godot 4 / Flutter + Flame (per `games/AGENTS.md`):* `Slushie Dash` is a high-responsiveness, multi-touch 2D counter reflex game with sub-frame pour precision, procedural particle fizz, and lightweight custom 16-bit sprites. libGDX delivers sub-5-to-10 MB R8 APKs, instant cold starts, 100% pure-Kotlin deterministic JVM unit tests (`< 1 s`), and drop-in parity with our 16 shipped HappyPuppyApps libGDX repos and `cicd/` Play pipeline. Godot 4 adds larger export/template overhead for a non-physics-engine counter game, while Flutter + Flame is better suited to card/board/menu-heavy apps.
- **Recommended Design & IP Decisions (Play-Safe `E` Everyone):**
  1. **Original Studio Mascot (Zero ICEE IP Overlap):** **Frosty the Husky Pup**, an expressive 16-bit sled-dog mascot wearing a bright teal arcade visor, cheering clean pours and wiping spilled counters (explicitly avoids ICEE's polar bear, trademarks, and brand trade dress).
  2. **5 Chroma-Key Safe Flavors (Zero `#FF00FF` Pink/Magenta Anywhere on Sprites):**
     - Station `0` - `CRIMSON_BERRY`: Deep Scarlet (`#D91E36` / `#FF4D4D`), **Cherry Pair** emblem
     - Station `1` - `GLACIER_BLUE`: Electric Cyan-Blue (`#0EA5E9` / `#38BDF8`), **Frost Star** emblem
     - Station `2` - `ZESTY_LIME`: Vibrant Green (`#22C55E` / `#4ADE80`), **Leaf** emblem
     - Station `3` - `TANGERINE_ZING`: Bright Orange (`#F97316` / `#FB923C`), **Citrus Slice** emblem
     - Station `4` - `SUNNY_MANGO`: Golden Yellow (`#EAB308` / `#FACC15`), **Sunburst** emblem
  3. **3 Core Modes + Offline Ticket Jackpot & Prize Counter:** Authentic `50-CUP RUSH` (`CASUAL` / `ARCADE` / `D&B PRO` presets + progressive `250..500` offline ticket jackpot), `SHIFT CAMPAIGN` (4 venues x 3 shifts = 12 shifts with stars, Swirl Cups, and VIP Golden Cups), and `ENDLESS FREEZE` score attack.
  4. **Landscape Counter Layout (`sensorLandscape`):** `ExtendViewport(960f, 540f)` Y-up with cover-aspect venue backdrops, `52 u` Option A Top HUD Bar (`y = 488..540`), 3-band counter stage (`y = 14..478`), and zero thumb occlusion.
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, AGP `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no IAP, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via `bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/slushie-dash`.
- **Reference Templates:**
  - `/Users/guy/dev/android/games/root-beer-rush/` (beverage counter UX, 16-bit `#FF00FF` sprite alpha-cut, normalized `.wav` audio pipeline)
  - `/Users/guy/dev/android/games/paint-panic/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 / `libGDX 1.14.2` / R8 / splash / Option A UI patterns)
  - `/Users/guy/dev/android/games/carrier-fury/` (multi-touch pointer isolation + HUD/modal templates)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Pure-Kotlin Simulation Architecture (`sim/`)

All station states, pour physics, drip inertia, target zones, spill cleanups, swirl transfers, order pacing, 12-shift campaign tables, ticket jackpot math, prize catalog, and save serialization live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/slushiedash/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Loop & Pour Physics (`SlushEngine.kt`, `PourAndSpillSystem.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, max `4` substeps per frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` for order lane selection, cup size rolls, and VIP/Swirl spawns.
- **5 Station Slots (`0..4`) State Machine (`StationState`):**
  `IDLE` -> `CUP_ENTERING` (`0.18 s` slide-in) -> `WAITING` <-> `POURING` -> `DRIP_SETTLING` -> `SERVED_ANIM` (`0.20 s` dome lid pop) / `SWIRL_TRANSFER` (`0.22 s` cross-lane zip) / `CLEANUP_LOCKED` (`1.2-2.0 s` sponge wipe) / `EMPTY_DRIP_WARN` (`0.45 s` grate rinse).
- **Cup Sizes & Base Fill Parameters:**

| CupSize | Fill Duration | Fill Rate (`/s`) | Base Target Band | Bullseye (`PERFECT`) | Base Score |
|---|---|---|---|---|---|
| `SMALL` | `0.65 s` | `1.54` | `0.80 .. 0.96` | `0.85 .. 0.91` | `100` |
| `MEDIUM` | `1.05 s` | `0.95` | `0.82 .. 0.96` | `0.86 .. 0.92` | `125` |
| `LARGE` | `1.45 s` | `0.69` | `0.84 .. 0.96` | `0.875 .. 0.925` | `150` |
| `MEGA` | `1.80 s` | `0.555` | `0.85 .. 0.96` | `0.88 .. 0.93` | `200` |

- **Difficulty Presets (`RushDifficulty`):**
  - `CASUAL`: `55.0 s` clock, `18%` target zone width, `0.02 s` drip inertia, `1.20 s` spill cleanup lockout.
  - `ARCADE` (Default): `45.0 s` clock, `14%` target zone width, `0.05 s` drip inertia, `1.60 s` spill cleanup lockout.
  - `D&B PRO`: `38.0 s` clock, `11%` target zone width, `0.07 s` drip inertia, `2.00 s` spill cleanup lockout + `0.60 s` adjacent-lane splash stun on neighboring stations.
- **Pour Resolution Rules:**
  1. **Active Hold (`POURING`):** While a station lever is held and a cup is in `WAITING`/`POURING`, `fillLevel += fillRate * flowMultiplier * STEP`. If `fillLevel > 1.00f` during a hold, trigger `OVERFLOW` immediately without waiting for finger release!
  2. **Lever Release (`DRIP_SETTLING`):** Releasing adds residual `dripTail = fillRate * dripInertiaSeconds` smoothly over `dripInertiaSeconds`.
     - If settled `fillLevel > 1.00f`: `OVERFLOW` spill! Resets `comboCount = 0`, increments `spillCount`, transitions station to `CLEANUP_LOCKED`, and wipes the ruined cup.
     - If settled `fillLevel < targetMin`: `UNDERFILLED`! Cup stays in `WAITING`, pulsing a crisp `"TOP OFF!"` hint so the player can hold the lever again to finish without penalty.
     - If settled `fillLevel in targetMin..targetMax`: `SERVED`! Increments `cupsServed`, snaps dome lid (`SERVED_ANIM`), and checks `bullseyeMin..bullseyeMax` for `PERFECT` (`2x` base score, increments `comboCount`, scales `FrostCombo` multiplier: `x1` at `0-4`, `x2` at `5-9`, `x3` at `10-19`, `x4` at `20+`).
  3. **Empty-Lane Drip Guard:** Holding a lever when `state == IDLE` triggers `EMPTY_DRIP_WARN` (`0.45 s` grate rinse) after `0.12 s` grace so accidental taps do not punish, while blind 5-finger holding cannot exploit incoming cups.
- **Special Orders (`OrderDirector.kt`):**
  - **Double-Layer Swirl Cup (Campaign Shifts 7-12 & toggleable in `ARCADE`):** Bottom flavor targets `[0.44, 0.56]` at Station A; once settled inside the midpoint band, the half-filled cup zips smoothly (`0.22 s` `SWIRL_TRANSFER`) to an open Station B to receive its second flavor up to `[0.84, 0.96]`. Awards `+250` base points.
  - **VIP Golden Cup:** Highlighted with a gold crown rim; serving without spill awards `3x` score + `+2.5 s` clock bonus (`ENDLESS` and `SHIFT CAMPAIGN`).
  - **Concurrent Station Occupancy:** `OrderDirector` maintains `2` simultaneous cups early, ramping to `3-4` active stations during the final 15 cups so players naturally flow into two-handed multi-station pouring.

### 3.2 Game Modes, 12-Shift Campaign & Progressive Ticket Jackpot (`ModeAndShiftCatalog.kt`, `PrizeCatalog.kt`)
- **Mode 1: `50-CUP RUSH` (Signature Arcade Mode):**
  - Clear `50` cups before the countdown reaches `0.0 s`.
  - **Offline Progressive Ticket Jackpot:** Starts at `250` tickets. Every failed `50-CUP RUSH` attempt adds `+10` tickets to the jackpot pool (up to `500` max) while still paying `cupsServed * 2` consolation tickets (`+1` per `PERFECT`). Winning all `50` cups awards the full accumulated jackpot (`250..500` + time-remaining bonus) and resets the pool to `250`.
- **Mode 2: `SHIFT CAMPAIGN` (4 Venues x 3 Shifts = 12 Shifts, 1-3 Stars Each):**

| Venue | Shifts | Active Nozzles | Cup Quotas | Mechanics Introduced |
|---|---|---|---|---|
| **1. Boardwalk Slush Stand** | `1 - 3` | `3 -> 4 -> 5` | `15 / 22 / 30` | Small & Medium cups, generous clock, learns multi-lane release |
| **2. Neon Arcade Counter** | `4 - 6` | `5` | `30 / 35 / 40` | Large cups + overlapping Rush Hour multi-cup waves |
| **3. Stadium Concession Blitz** | `7 - 9` | `5` | `35 / 42 / 45` | Introduces **Double-Layer Swirl Cups** & **VIP Golden Cups** |
| **4. Glacier Championship Arena** | `10 - 12` | `5` | `45 / 48 / 50` | Mega cups, `1.15x` Frost Surge flow, and 50-Cup Championship Finals |

- **Mode 3: `ENDLESS FREEZE`:**
  - Starts with `30.0 s` on the clock. Every `GOOD` cup adds `+0.55 s`; every `PERFECT` cup adds `+0.85 s` (capped at `45.0 s`). Flow speed and concurrent cup cadence scale smoothly every `15` cups served.
- **Offline Prize Counter (`PrizeCatalog.kt`):**
  - Spend earned virtual tickets on **9 offline cosmetic unlocks** across 3 slots (zero IAP/ads):
    - *Cup Styles (3):* `Classic Clear` (free default), `Neon Stripes` (`150` tickets), `Frost Crystal` (`350` tickets).
    - *Counter Trims (3):* `Chrome Diner` (free default), `Synthwave Neon` (`200` tickets), `Glacier Ice` (`400` tickets).
    - *Frosty Pup Hats (3):* `Teal Arcade Visor` (free default), `Captain Cap` (`180` tickets), `Jackpot Crown` (`500` tickets).

### 3.3 Canonical `GamePhase` State Machine & Persistence (`SlushSaveCodec.kt`)

```text
INTRO ---> READY ---> MODE_SELECT / SHIFT_SELECT / PRIZE_COUNTER
             |                         |
             v                         v
         COUNTDOWN (3-2-1-GO) ---> PLAYING <---> PAUSED
                                      |            |
                                      v            v
                      (SHIFT_COMPLETE / JACKPOT_WIN / TIME_UP)
```

- **Auto-Pause & Lifecycle Safety:** `onPause()` or Android `BACK` transitions `PLAYING -> PAUSED` cleanly and silences `slush_pour_loop.wav` + active music.
- **Corruption-Safe Persistence (`SlushSaveCodec.kt`):** Atomic local serialization of best scores & fastest clear times per mode/difficulty, 12 shift star ratings (`0..3`), virtual ticket balance, progressive jackpot pool (`250..500`), unlocked & equipped Prize Counter cosmetics, Colorblind Emblems toggle, Sound/Music/Haptics/Reduced Motion flags, with safe defaults on missing or corrupt strings.

---

## 4. 16-Bit Art Direction, Visual Asset Manifest & Synthesized Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so every visual and audio asset is original, cohesive, license-safe, and verified before integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit Neo-Geo/SNES arcade pixel art, crisp dark outlines, glossy chilled glass and chrome reflections, vibrant saturated fruit-slush palette, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero ground shadows, and **strictly no pink or magenta anywhere on characters, cups, nozzles, or flavors** (Crimson Berry uses deep scarlet `#D91E36`..`#FF4D4D`; customer outfits use cobalt, teal, amber, emerald, and warm denim).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` for corner-seeded 4-neighbor BFS alpha-cut, enclosed interior cutout pass (critical for transparent cup interiors, chrome nozzle brackets, and Frosty Pup paw gaps), 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet QA.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)
- **4 Widescreen Counter Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.72x` brightness + vignette, cover-aspect scaled):**
  - `bg_boardwalk.png` (Venue 1: sunlit pier wooden awning & ocean horizon)
  - `bg_neon_arcade.png` (Venue 2: warm retro-neon arcade counter wall)
  - `bg_stadium_blitz.png` (Venue 3: illuminated night-game concession stand)
  - `bg_glacier_arena.png` (Venue 4: frosty crystal championship stage)
- **34 Alpha-Cut Sprites (`sprites/`):**
  - **Dispenser Machine & Pull Handles (12):** `tank_glass_body.png` (`96px`), `nozzle_chrome_idle.png`, `nozzle_chrome_open.png` (`44px`), `lever_shaft_up.png`, `lever_shaft_down.png` (`54px`), `knob_cherry.png`, `knob_blue_razz.png`, `knob_lime.png`, `knob_orange.png`, `knob_mango.png` (`42px`), `drip_grate_clean.png`, `drip_grate_spill.png` (`40px`)
  - **Cups & Lids (6):** `cup_small_shell.png` (`86px`), `cup_medium_shell.png` (`104px`), `cup_large_shell.png` (`122px`), `cup_mega_shell.png` (`138px`), `cup_dome_lid.png` (`48px`), `cup_vip_crown_ring.png` (`46px`)
  - **Mascot Frosty the Husky Pup & Customers (7):** `frosty_idle.png`, `frosty_cheer.png`, `frosty_oops.png` (`96px`), `customer_1.png`, `customer_2.png`, `customer_3.png`, `customer_4.png` (`92px`)
  - **Flavor Emblems, Cleanup & FX (9):** `emblem_cherry.png`, `emblem_blue_razz.png`, `emblem_lime.png`, `emblem_orange.png`, `emblem_mango.png` (`32px`), `prop_sponge_mop.png` (`56px`), `fx_slush_splat.png` (`44px`), `fx_frost_sparkle.png` (`28px`), `hud_ticket_strip.png` (`32px`)
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace digits + crisp HUD/modal glyph set)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector slush-cup launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Synthesized 16-Bit Music & Punchy Arcade SFX (`scripts/generate_audio.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (100% original compositions, zero licensing risk, instant `SoundPool` load, verified via `ffmpeg -af volumedetect`):
- **4 Original 16-Bit Arcade Music Tracks (`-6.0 dB` peak):**
  1. `music/slush_title.wav` - Upbeat 128 BPM retro boardwalk synth-brass & marimba groove
  2. `music/slush_rush_main.wav` - Energetic 142 BPM arcade slap-bass & lead synth loop
  3. `music/slush_rush_final10.wav` - High-urgency 168 BPM double-time arpeggio crunch (triggers automatically when `< 10.0 s` remain)
  4. `music/slush_jackpot_fanfare.wav` - Triumphant 16-bit brass & bell jackpot cascade
- **20 Punchy Arcade SFX (`-0.7 dB` peak, cooldown-throttled `>= 45 ms`):**
  - *Lever & Pour (6):* `lever_pull.wav`, `lever_release.wav`, `cup_slide_in.wav`, `fill_zone_cue.wav` (bright harmonic chime as fill enters target zone), `underfill_bump.wav`, `empty_drip_warn.wav`
  - *Serve, Combos & Specials (7):* `cup_served.wav`, `perfect_dome_chime.wav`, `combo_tier_up.wav`, `swirl_zip.wav`, `vip_cup_chime.wav`, `lane_ready_ding.wav`, `ticket_clatter.wav`
  - *Hazards, Clock & UI (7):* `overflow_splat.wav`, `sponge_wipe.wav`, `countdown_beep.wav`, `countdown_go.wav`, `clock_urgent_tick.wav`, `shift_complete.wav`, `ui_click.wav`
- **1 Managed Mechanical Loop (`-4.0 dB` peak, stopped cleanly on `PAUSED`, `TIME_UP`, `JACKPOT_WIN`, and `onPause()`):**
  - `sfx/slush_pour_loop.wav` (fizzy crushed-ice slush dispensing churn active whenever `>= 1` nozzle is pouring; live pitch modulates upward slightly from `0.94x` to `1.18x` as the fullest active cup nears its target line).

---

## 5. Multi-Touch 5-Station Controls, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch Counter Input (`SlushInputController.kt`)
- **Pointer-Isolated 5-Station Mapping:** Tracks up to 10 simultaneous pointers (`IntArray(10)` mapping `pointerId -> stationIndex 0..4`) with zero per-frame allocations.
- **Unobstructed Ergonomic Hit Zones:**
  - Each of the 5 stations spans `176 u` wide (`x = 24 + i * 184 .. 200 + i * 184`).
  - Both the bottom **Pull-Handle Pad** (`y = 14..130`, `156 x 116 u`) and the **Cup Column** (`y = 130..350`) trigger the station's lever hold cleanly, keeping fingers below the rising fill line (`y = 160..320`) by default while accommodating players who instinctively tap a cup.
  - Supports simultaneous 2-to-5-finger holds and independent per-finger releases (`touchUp(pointerId)` stops only that pointer's station).
- **Hardware Keyboard & Emulator Testing Bindings:** Number keys `1`/`2`/`3`/`4`/`5` (or home-row `A`/`S`/`D`/`F`/`G`) hold nozzles `0..4`; `P`/`Esc`/Android `BACK` pause cleanly.

### 5.2 Option A Dark-First HUD & Modals (`SlushHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:** `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `ThemeContrastTest.kt` asserts `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accents.
- **Top HUD Bar (`52 u` tall, `y = 488..540`, cutout safe):**
  - Left: Tabular Cups Progress (`24 / 50`), Spill Counter badge, and active Mode/Difficulty pill (`ARCADE` / `D&B PRO` / `SHIFT 7`).
  - Center: Large tabular countdown `TIMER` (`00:42.8`, amber `< 10 s`, rose `< 5 s`) + `FrostCombo` chip (`x3 FROST`).
  - Right: Tabular `SCORE` + Ticket Jackpot badge (`JP 280`) + `>= 48 u` `PAUSE` button.
- **Screens & Modals:**
  - **Title (`READY`):** Mode cards (`50-CUP RUSH` with `CASUAL`/`ARCADE`/`D&B PRO` selector + live Jackpot ticker, `SHIFT CAMPAIGN`, `ENDLESS FREEZE`), **`PRIZE COUNTER`**, **`SETTINGS`**, and **`ABOUT`**.
  - **Shift Select (`SHIFT_SELECT`):** 4 venue chapters x 3 shift cards showing nozzle count, special order icons (Swirl/VIP), best times, and 0-3 stars.
  - **Prize Counter (`PRIZE_COUNTER`):** Virtual ticket wallet balance + 9 cosmetic cards (`Classic`/`Neon Stripes`/`Frost Crystal` cups, `Chrome`/`Synthwave`/`Glacier` counter trims, `Visor`/`Captain`/`Crown` Frosty Pup hats).
  - **Results (`JACKPOT_WIN` / `SHIFT_COMPLETE` / `TIME_UP`):** Cups served, `PERFECT` %, spills, combo peak, tickets earned, jackpot reset/increment animation, and **`PLAY AGAIN`** / **`NEXT SHIFT`** / **`MAIN MENU`**.
  - **Settings (Option A Grouped Cards - Every Toggle Wired):**
    1. **Audio & Feedback:** Music (`On/Off`), Sound Effects (`On/Off`), Haptics (`On/Off`).
    2. **Accessibility & Visuals:** Colorblind Flavor Emblems (`Auto/Always Large`), Reduced Motion (`Off/On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
    3. **Data & About:** Reset Progress (confirmation dialog with **`Cancel`** safe default) and **About Slushie Dash** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link, MIT License).
  - **Splash & Studio Intro (`StartupSplashController.kt`):** Android 12+ system splash (`#0B1020`, slush-cup emblem, `splash_branding_happy_puppy.webp`), handing over seamlessly into the `~1.1 s` tap-to-skip Happy Puppy Presents + Frosty Pup intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/slushie-dash/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── DESIGN_PLAN.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_audio.py                    # 4 synth music tracks + 20 SFX + 1 pour loop
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # 4 synthesized 16-bit WAV tracks
        │   │   ├── sfx/                     # 20 normalized SFX + slush_pour_loop.wav
        │   │   └── sprites/                 # 4 counter backdrops + 34 alpha-cut sprites
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/slushiedash/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── SlushieDashGdxGame.kt    # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── SlushModels.kt       # FlavorId, CupSize, RushDifficulty, StationSlot, OrderSpec, GamePhase
        │       │   ├── ModeAndShiftCatalog.kt # 50-Cup Rush presets, 12 Campaign Shifts, Endless config
        │       │   ├── PrizeCatalog.kt      # 9 offline ticket cosmetics (cups, counter trims, Frosty hats)
        │       │   ├── PourAndSpillSystem.kt# Pour rates, drip inertia, target/bullseye check, overflow cleanup
        │       │   ├── OrderDirector.kt     # Wave pacing, multi-cup concurrency, Swirl transfers, VIP cups
        │       │   ├── SlushEngine.kt       # 60 Hz fixed-step accumulator, jackpot updates, combo & scoring
        │       │   └── SlushSaveCodec.kt    # Corruption-safe high scores, 12 shift stars, tickets & settings
        │       ├── render/
        │       │   ├── SlushSprites.kt      # Texture loader & centralized dispose()
        │       │   ├── CounterBackdropRenderer.kt # Cover-aspect venue art + counter trim & Frosty Pup
        │       │   └── StationAndCupRenderer.kt # Painter's order, rising slush fill, target line, GL_BLEND
        │       ├── input/
        │       │   └── SlushInputController.kt # 5-pointer isolated multi-touch + 1-5/ASDFG keyboard
        │       ├── audio/
        │       │   └── SlushAudioController.kt # Dynamic pour loop pitch, reactive Final-10s music, SFX pool
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── SlushHudAndModals.kt # HUD, Title, Shift Select, Prize Counter, Pause, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (tickets, jackpot, shift stars, cosmetics, audio)
        └── test/java/com/happypuppy/slushiedash/sim/
            ├── PourPhysicsAndAccuracyTest.kt # Pour rates, drip inertia, underfill, GOOD/PERFECT, overflow
            ├── MultiLaneAndSwirlTest.kt     # Simultaneous 5-lane pouring, empty drip guard, Swirl transfer
            ├── RushAndCampaignModeTest.kt   # 50-Cup Rush presets, all 12 Shifts, VIP bonus, Endless Freeze
            ├── JackpotAndPrizeTest.kt       # Progressive 250..500 jackpot climb/reset + Prize Counter unlocks
            ├── SaveCodecTest.kt             # Round-trip scores, shift stars, tickets & corrupt-string fallback
            └── ThemeContrastTest.kt         # WCAG >= 4.5:1 text & >= 3.0:1 UI accent contrast assertions
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & Deterministic Test Suite
1. Scaffold `/Users/guy/dev/android/games/slushie-dash/` (`com.happypuppy.slushiedash`, Gradle `9.9.2`, AGP `9.5.2`, libGDX `1.14.2`, `targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, R8 + `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21, zero `INTERNET` permission, `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, synced skills).
2. Implement all `sim/` modules (`SlushModels.kt`, `ModeAndShiftCatalog.kt`, `PrizeCatalog.kt`, `PourAndSpillSystem.kt`, `OrderDirector.kt`, `SlushEngine.kt`, `SlushSaveCodec.kt`) with zero Android or libGDX imports.
3. Write `>= 45` deterministic JVM unit tests across all 6 test classes covering cup fill durations, drip inertia, `UNDERFILLED` / `GOOD` / `PERFECT` / `OVERFLOW`, spill cleanup lockouts, empty-lane drip guard, simultaneous 5-station multi-touch pouring, Double-Layer Swirl cup rail transfers, VIP Golden Cup bonuses, all 12 Shifts, `50-CUP RUSH` presets, `ENDLESS FREEZE`, progressive jackpot (`250..500`), Prize Counter unlocks, save codec corruption fallbacks, and WCAG contrast (`>= 4.5:1` text / `>= 3.0:1` UI).

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Synthesized Arcade Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit Neo-Geo/SNES pixel-art prefix to generate all `4` venue backdrops and `34` sprites on flat `#FF00FF` magenta (zero pink/magenta on subjects).
2. Run `scripts/process_sprites.py` via `uv` for BFS alpha-cut, enclosed interior cutout pass, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet QA; visually inspect and regenerate any asset with uncut pockets or fringe halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png`, `#0B1020` system splash, and adaptive vector slush-cup launcher icon.
4. Run `scripts/generate_audio.py` to synthesize all `4` music tracks (`-6.0 dB` peak), `20` SFX (`-0.7 dB` peak), and `1` pour loop (`-4.0 dB` peak), and verify every `.wav` file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Multi-Touch Controls, Dynamic Audio & Option A UI
1. Implement `SlushSprites.kt`, `CounterBackdropRenderer.kt`, and `StationAndCupRenderer.kt` (strict painter's order, swirling translucent glass tanks, lever tilt animations, rising clipped slush levels with animated frost bubbles, glowing target fill lines, Swirl cup rail slide, sponge cleanup animation, pooled splash/sparkle VFX, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `SlushInputController.kt` (5-pointer isolated multi-touch + `1-5`/`ASDFG` keyboard) and `SlushAudioController.kt` (live pour-loop pitch modulation, reactive Final-10s music transition, cooldown SFX pool, clean loop lifecycle, haptics, `reducedMotion`).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `SlushHudAndModals.kt`, `GameRepository.kt`, `SlushieDashGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`) exercising `50-CUP RUSH` (`CASUAL`, `ARCADE`, `D&B PRO`), `SHIFT CAMPAIGN` (Double-Layer Swirl Cups & VIP Golden Cups), `ENDLESS FREEZE`, simultaneous multi-lane pouring, overflow cleanup lockout, Prize Counter cosmetic equips, Colorblind Emblems toggle, Pause/Resume + `HOME` auto-pause, Settings, and About with clean `logcat` and verified screenshots in `screenshots/`.
4. Write `README.md` with screenshot gallery, *ICEE Slush Rush* arcade inspiration notes, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
