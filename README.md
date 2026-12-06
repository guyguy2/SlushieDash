# Slushie Dash

A 16-bit Neo-Geo/SNES-inspired libGDX (Kotlin) frozen-beverage counter arcade game, built as a mobile spiritual successor to Bay Tek Entertainment's *ICEE Slush Rush* ticket-redemption cabinet.

Licensed under the [MIT](LICENSE) License.

## Screenshots

| Title & Modes | 50-Cup Rush Pouring | Spill Cleanup Lockout |
|---|---|---|
| ![Title Screen](screenshots/title.png) | ![50-Cup Rush](screenshots/rush_gameplay.png) | ![Spill Cleanup](screenshots/spill_cleanup.png) |

| Shift Campaign | Endless Freeze (VIP Crown) | Offline Prize Counter |
|---|---|---|
| ![Shift Select](screenshots/shift_select.png) | ![Endless Freeze](screenshots/endless_freeze.png) | ![Prize Counter](screenshots/prize_counter.png) |

| Colorblind & Accessibility Settings | About Slushie Dash |
|---|---|
| ![Settings](screenshots/settings_colorblind.png) | ![About](screenshots/about.png) |

## Arcade Heritage & Mobile Adaptation

*ICEE Slush Rush* challenges players to pull five color-coded dispenser levers and release at the exact moment rising slush hits a target fill line across 50 cups against a tight clock. **Slushie Dash** translates that physical cabinet loop to mobile landscape touchscreens:

- **Zero Thumb Occlusion (3-Band Layout):** Dispenser tanks and chrome nozzles occupy the top band, cups and glowing target fill lines occupy the middle band, and bottom-anchored `156 x 116` pull-handle pads sit at the bottom (`sensorLandscape`, `ExtendViewport(960f, 540f)`).
- **5-Pointer Isolated Multi-Touch:** Tracks up to 10 simultaneous pointers independently per station (`0..4`), enabling true two-handed overlapping pours across neighboring lanes, plus an empty-lane `0.45 s` grate-rinse guard after `0.12 s` grace.
- **Tunable Drip Inertia & 3 Modes:**
  - **50-Cup Rush:** `CASUAL` (`55 s`, `0.02 s` drip), `ARCADE` (`45 s`, `0.05 s` drip), and `D&B PRO` (`38 s`, `0.07 s` drip + adjacent-lane splash stun), paired with an offline progressive `250..500` ticket jackpot (`+10` per missed run, resets on `50/50` win).
  - **Shift Campaign:** 12 shifts across 4 themed venues (`Boardwalk Slush Stand`, `Neon Arcade Counter`, `Stadium Concession Blitz`, `Glacier Championship Arena`) introducing **Double-Layer Swirl Cups** (rail transfer between two flavor stations) and **VIP Golden Cups** (`3x` score + `+2.5 s` clock bonus).
  - **Endless Freeze:** `30 s` start clock with `+0.55 s` (`GOOD`) / `+0.85 s` (`PERFECT`) time extensions capped at `45 s` and progressive speed ramps every 15 cups.
- **Original Mascot & Accessibility:** Stars **Frosty the Husky Pup**, 5 chroma-key-safe flavors with distinct geometric emblems and a dedicated **Colorblind Emblems** mode, Reduced Motion support (honoring system `ANIMATOR_DURATION_SCALE`), an offline **9-item Prize Counter**, and zero `INTERNET` permission.

## Architecture

```text
slushie-dash/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   ├── libs.versions.toml                   # AGP 9.5.2, libGDX 1.14.2, SplashScreen 1.2.0
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── scripts/
│   ├── process_sprites.py                   # #FF00FF BFS alpha-cut, interior cutouts, 2px despill
│   └── generate_audio.py                    # 4 synth music tracks, 20 SFX, 1 pour loop (.wav)
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml              # sensorLandscape, zero INTERNET permission
    │   ├── assets/                          # fonts/, images/, music/, sfx/, sprites/
    │   └── java/com/happypuppy/slushiedash/
    │       ├── AndroidLauncher.kt           # Android 12+ splash hold, immersive bars, system reducedMotion
    │       ├── SlushieDashGdxGame.kt        # Thin ApplicationAdapter, lifecycle auto-pause & dispose()
    │       ├── sim/                         # 100% pure Kotlin (zero android.* / gdx.* imports)
    │       │   ├── SlushModels.kt
    │       │   ├── ModeAndShiftCatalog.kt
    │       │   ├── PrizeCatalog.kt
    │       │   ├── PourAndSpillSystem.kt
    │       │   ├── OrderDirector.kt
    │       │   ├── SlushEngine.kt
    │       │   └── SlushSaveCodec.kt
    │       ├── render/                      # Zero-GC painter's-order rendering + GL_BLEND hygiene
    │       ├── input/                       # 5-pointer isolated multi-touch + 1-5 / ASDFG keys
    │       ├── audio/                       # Pour-loop pitch bend, Final-10s music, cooldown SFX
    │       ├── ui/                          # Option A dark-first HUD, modals & WCAG SlushTheme
    │       └── data/                        # GameRepository local Preferences persistence
    └── test/java/com/happypuppy/slushiedash/sim/
        ├── PourPhysicsAndAccuracyTest.kt
        ├── MultiLaneAndSwirlTest.kt
        ├── RushAndCampaignModeTest.kt
        ├── JackpotAndPrizeTest.kt
        ├── SaveCodecTest.kt
        └── ThemeContrastTest.kt
```

## Build & Verification

Run the full JVM unit test suite (`48` tests), Android Lint, and R8 release APK build with Android Studio's JBR:

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Install and launch on `Pixel_10` (`emulator-5564`):

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.slushiedash/.AndroidLauncher
```
