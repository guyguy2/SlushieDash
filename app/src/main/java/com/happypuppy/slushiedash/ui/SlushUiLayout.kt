package com.happypuppy.slushiedash.ui

import com.happypuppy.slushiedash.sim.SlushWorld

/**
 * Axis-aligned rectangle in Y-up virtual world coordinates (ExtendViewport 960x540).
 * Pure Kotlin (zero android.* or com.badlogic.gdx.* imports) for deterministic JVM layout tests.
 */
data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun set(other: HitRect): HitRect = set(other.x, other.y, other.w, other.h)

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h

    val centerX: Float
        get() = x + w * 0.5f

    val centerY: Float
        get() = y + h * 0.5f

    val right: Float
        get() = x + w

    val top: Float
        get() = y + h
}

/**
 * Pure-Kotlin typography tokens for `arcade_ui.fnt` (size=36, 960x540 landscape, eqSp = 27.43 * scale).
 * Every token stays <= 1.00 to avoid upscaling blur while meeting legibility floors across all screens.
 */
object SlushTypography {
    const val ATLAS_FONT_SIZE: Float = 36f
    const val ATLAS_CELL_HEIGHT: Float = 48f
    const val MAX_CRISP_SCALE: Float = 1.00f
    const val BUTTON_ICON_W: Float = 20f
    const val BUTTON_ICON_GAP: Float = 8f

    /**
     * `arcade_ui.fnt` packs glyphs inside a 48px cell with capital ink sitting ~10*scale
     * below the cell midpoint. Shifting drawY up by this amount optically centers labels
     * inside buttons, pills, and rows.
     */
    const val CAP_OPTICAL_OFFSET: Float = 10f

    fun opticalCenterY(centerY: Float, scale: Float): Float = centerY + CAP_OPTICAL_OFFSET * scale

    // Hero / Splash / Countdown
    const val COUNTDOWN_NUMBER: Float = 0.92f
    const val SPLASH_TITLE: Float = 0.88f

    // Screen & modal titles (0.66 - 0.74)
    const val SCREEN_TITLE: Float = 0.72f
    const val MODAL_TITLE: Float = 0.68f
    const val ABOUT_APP_NAME: Float = 0.68f
    const val CONFIRM_TITLE: Float = 0.66f

    // Card titles & HUD timer
    const val CARD_TITLE: Float = 0.60f
    const val HUD_TIMER: Float = 0.62f

    // Primary CTAs (0.54 - 0.60)
    const val PRIMARY_CTA: Float = 0.56f

    // Settings / menu / button labels (0.50 - 0.56)
    const val BUTTON_LABEL: Float = 0.52f
    const val TOGGLE_LABEL: Float = 0.50f
    const val DIFFICULTY_LABEL: Float = 0.50f
    const val CARD_HIGHLIGHT: Float = 0.50f
    const val HUD_PAUSE: Float = 0.50f

    // HUD metrics & tags
    const val HUD_METRIC: Float = 0.46f
    const val HUD_TAG: Float = 0.44f

    // Subtitles / headers / tags / descriptions / About metadata (0.42 - 0.46)
    const val SHIFT_STARS: Float = 0.46f
    const val PRIZE_ITEM_NAME: Float = 0.46f
    const val SECTION_HEADER: Float = 0.44f
    const val BODY_SUBTITLE: Float = 0.44f
    const val ABOUT_VERSION: Float = 0.44f
    const val ABOUT_TRUST: Float = 0.44f
    const val ABOUT_FOOTER: Float = 0.42f
    const val CAPTION_TAG: Float = 0.42f

    // World badges & popups (0.38 - 0.42 for badges)
    const val WORLD_POPUP: Float = 0.48f
    const val WORLD_ALERT: Float = 0.42f
    const val WORLD_BADGE: Float = 0.40f
}

/**
 * Pure-Kotlin layout geometry for all Slushie Dash screens and modals (960x540 Y-up).
 * All interactive touch targets enforce >= 64 virtual units (>= 48.7dp on 411dp-tall landscape
 * phones such as Pixel 10) and zero overlap.
 */
object SlushUiLayout {
    const val MIN_TOUCH_TARGET: Float = 64f

    object Hud {
        const val BAR_CENTER_Y: Float = SlushWorld.HUD_BOTTOM + SlushWorld.HUD_H * 0.5f // 514f
        const val PILL_Y: Float = SlushWorld.HUD_BOTTOM + 7f
        const val PILL_H: Float = 38f

        const val MODE_PILL_OFFSET_X: Float = 12f
        const val MODE_PILL_W: Float = 114f

        const val CUPS_OFFSET_X: Float = 138f
        const val SPILLS_OFFSET_X: Float = 228f

        const val COMBO_CHIP_X: Float = 300f
        const val COMBO_CHIP_W: Float = 94f
        const val COMBO_MAX_X: Float = 338f

        const val TIMER_CENTER_X: Float = SlushWorld.WORLD_W * 0.5f

        const val SCORE_RIGHT_OFFSET: Float = 252f
        const val TICKET_ICON_RIGHT_OFFSET: Float = 240f
        const val TICKET_ICON_SIZE: Float = 24f
        const val TICKET_TEXT_RIGHT_OFFSET: Float = 212f

        const val PAUSE_RIGHT_OFFSET: Float = 76f
        const val PAUSE_W: Float = 64f
        const val PAUSE_VISUAL_H: Float = 48f
        const val PAUSE_HIT_H: Float = MIN_TOUCH_TARGET

        fun safeLeftX(leftX: Float, safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO): Float =
            (leftX + safeInsets.left.coerceAtLeast(0f)).coerceAtMost(36f)

        fun safeRightX(rightX: Float, safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO): Float =
            (rightX - safeInsets.right.coerceAtLeast(0f)).coerceAtLeast(SlushWorld.WORLD_W - 60f)

        fun modePillRect(
            leftX: Float,
            out: HitRect = HitRect(),
            safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
        ): HitRect {
            val sLeft = safeLeftX(leftX, safeInsets)
            return out.set(sLeft + MODE_PILL_OFFSET_X, PILL_Y, MODE_PILL_W, PILL_H)
        }

        fun comboChipRect(
            out: HitRect = HitRect(),
            leftX: Float = 0f,
            safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
        ): HitRect {
            val sLeft = safeLeftX(leftX, safeInsets)
            val minComboX = sLeft + SPILLS_OFFSET_X + 72f
            val x = maxOf(COMBO_CHIP_X, minComboX).coerceAtMost(COMBO_MAX_X)
            return out.set(x, PILL_Y, COMBO_CHIP_W, PILL_H)
        }

        /**
         * Visual Pause button inside the 52u top HUD bar (64u x 48u).
         */
        fun pauseButtonVisualRect(
            rightX: Float,
            out: HitRect = HitRect(),
            safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
        ): HitRect {
            val sRight = safeRightX(rightX, safeInsets)
            return out.set(sRight - PAUSE_RIGHT_OFFSET, SlushWorld.HUD_BOTTOM + 2f, PAUSE_W, PAUSE_VISUAL_H)
        }

        /**
         * Interactive Pause hit target (64u x 64u, extending downward into the non-input band
         * above y = 352 so gameplay taps are unaffected while meeting >= 48dp touch height).
         */
        fun pauseButtonRect(
            rightX: Float,
            out: HitRect = HitRect(),
            safeInsets: WorldSafeInsets = WorldSafeInsets.ZERO,
        ): HitRect {
            val sRight = safeRightX(rightX, safeInsets)
            return out.set(
                sRight - PAUSE_RIGHT_OFFSET,
                SlushWorld.WORLD_H - PAUSE_HIT_H,
                PAUSE_W,
                PAUSE_HIT_H,
            )
        }
    }

    object Countdown {
        val card: HitRect = HitRect(SlushWorld.WORLD_W * 0.5f - 108f, 212f, 216f, 116f)
        const val NUMBER_Y: Float = 286f
        const val READY_Y: Float = 234f
    }

    object Title {
        val headerCard: HitRect = HitRect(24f, 434f, 912f, 84f)
        const val FROSTY_X: Float = 34f
        const val FROSTY_Y: Float = 443f
        const val FROSTY_H: Float = 66f
        const val TITLE_X: Float = 104f
        const val TITLE_Y: Float = 492f
        const val SUBTITLE_X: Float = 104f
        const val SUBTITLE_Y: Float = 454f

        val btnPrize: HitRect = HitRect(570f, 444f, 208f, 64f)
        val btnSettings: HitRect = HitRect(788f, 444f, 64f, 64f)
        val btnAbout: HitRect = HitRect(862f, 444f, 64f, 64f)

        const val PRIZE_ICON_OFFSET_X: Float = 10f
        const val PRIZE_ICON_SIZE: Float = 26f
        const val PRIZE_TEXT_OFFSET_X: Float = 42f

        val rushCard: HitRect = HitRect(24f, 24f, 348f, 394f)
        val campaignCard: HitRect = HitRect(386f, 24f, 268f, 394f)
        val endlessCard: HitRect = HitRect(668f, 24f, 268f, 394f)

        const val CARD_TITLE_Y: Float = 384f
        const val CARD_SUBTITLE_Y: Float = 342f
        const val CARD_METRIC_Y: Float = 286f
        const val CARD_DETAIL1_Y: Float = 216f
        const val CARD_DETAIL2_Y: Float = 172f

        val btnDiffCasual: HitRect = HitRect(36f, 250f, 102f, 64f)
        val btnDiffArcade: HitRect = HitRect(147f, 250f, 102f, 64f)
        val btnDiffPro: HitRect = HitRect(258f, 250f, 102f, 64f)

        val btnPlayRush: HitRect = HitRect(44f, 42f, 308f, 64f)
        val btnPlayCampaign: HitRect = HitRect(404f, 42f, 232f, 64f)
        val btnPlayEndless: HitRect = HitRect(686f, 42f, 232f, 64f)

        val interactiveRects: List<HitRect> = listOf(
            btnPrize, btnSettings, btnAbout,
            btnDiffCasual, btnDiffArcade, btnDiffPro,
            btnPlayRush, btnPlayCampaign, btnPlayEndless,
        )
    }

    object ShiftSelect {
        val card: HitRect = HitRect(24f, 20f, 912f, 500f)
        const val TITLE_X: Float = 48f
        const val TITLE_Y: Float = 482f
        val btnBack: HitRect = HitRect(788f, 450f, 124f, 64f)

        const val COLS: Int = 3
        const val CARD_W: Float = 280f
        const val CARD_H: Float = 90f
        const val GAP_X: Float = 12f
        const val GAP_Y: Float = 12f
        const val GRID_LEFT: Float = 48f
        const val TOP_ROW_Y: Float = 352f
        const val TEXT_PAD_X: Float = 12f
        const val TITLE_OFFSET_FROM_TOP: Float = 24f
        const val BOTTOM_ROW_OFFSET_Y: Float = 24f

        val shiftCards: List<HitRect> = List(12) { i ->
            val col = i % COLS
            val row = i / COLS
            HitRect(
                x = GRID_LEFT + col * (CARD_W + GAP_X),
                y = TOP_ROW_Y - row * (CARD_H + GAP_Y),
                w = CARD_W,
                h = CARD_H,
            )
        }

        val interactiveRects: List<HitRect> = shiftCards + btnBack
    }

    object PrizeCounter {
        val card: HitRect = HitRect(24f, 20f, 912f, 500f)
        const val TITLE_X: Float = 48f
        const val TITLE_Y: Float = 482f
        const val TICKET_ICON_X: Float = 568f
        const val TICKET_ICON_Y: Float = 468f
        const val TICKET_ICON_SIZE: Float = 28f
        const val TICKET_TEXT_X: Float = 602f
        val btnBack: HitRect = HitRect(788f, 450f, 124f, 64f)

        const val COL_HEADER_Y: Float = 434f
        const val CARD_W: Float = 280f
        const val CARD_H: Float = 116f
        const val GAP_X: Float = 12f
        const val GAP_Y: Float = 14f
        const val GRID_LEFT: Float = 48f
        const val TOP_ROW_Y: Float = 298f

        const val TEXT_PAD_X: Float = 14f
        const val NAME_OFFSET_Y: Float = 92f
        const val DESC_OFFSET_Y: Float = 56f
        const val STATUS_OFFSET_Y: Float = 22f

        fun colHeaderCenterX(col: Int): Float = GRID_LEFT + col * (CARD_W + GAP_X) + CARD_W * 0.5f

        val prizeCards: List<HitRect> = List(9) { i ->
            val col = i / 3
            val row = i % 3
            HitRect(
                x = GRID_LEFT + col * (CARD_W + GAP_X),
                y = TOP_ROW_Y - row * (CARD_H + GAP_Y),
                w = CARD_W,
                h = CARD_H,
            )
        }

        val interactiveRects: List<HitRect> = prizeCards + btnBack
    }

    object Pause {
        val card: HitRect = HitRect(240f, 52f, 480f, 436f)
        const val TITLE_Y: Float = 446f

        val btnResume: HitRect = HitRect(290f, 336f, 380f, 64f)
        val btnRestart: HitRect = HitRect(290f, 254f, 380f, 64f)
        val btnSettings: HitRect = HitRect(290f, 172f, 380f, 64f)
        val btnMenu: HitRect = HitRect(290f, 90f, 380f, 64f)

        val interactiveRects: List<HitRect> = listOf(btnResume, btnRestart, btnSettings, btnMenu)
    }

    object Results {
        val card: HitRect = HitRect(180f, 36f, 600f, 468f)
        const val HEADLINE_Y: Float = 466f
        const val SUBTITLE_Y: Float = 424f
        const val LEFT_STAT_X: Float = 220f
        const val RIGHT_STAT_X: Float = 520f
        const val STAT_ROW1_Y: Float = 368f
        const val STAT_ROW2_Y: Float = 330f
        const val STAT_ROW3_Y: Float = 292f
        const val JACKPOT_NOTE_Y: Float = 244f

        val btnPrimary: HitRect = HitRect(230f, 138f, 500f, 64f)
        val btnPrize: HitRect = HitRect(230f, 58f, 242f, 64f)
        val btnMenu: HitRect = HitRect(488f, 58f, 242f, 64f)

        val interactiveRects: List<HitRect> = listOf(btnPrimary, btnPrize, btnMenu)
    }

    object Settings {
        val card: HitRect = HitRect(40f, 16f, 880f, 508f)
        val btnCloseTop: HitRect = HitRect(846f, 450f, 64f, 64f)
        const val TITLE_Y: Float = 488f
        const val HEADER_X: Float = 64f
        const val AUDIO_HEADER_Y: Float = 446f
        const val A11Y_HEADER_Y: Float = 340f
        const val DATA_HEADER_Y: Float = 234f

        const val TOGGLE_W: Float = 268f
        const val TOGGLE_H: Float = 64f
        const val TOGGLE_GAP: Float = 14f

        val btnMusic: HitRect = HitRect(64f, 364f, TOGGLE_W, TOGGLE_H)
        val btnSound: HitRect = HitRect(64f + TOGGLE_W + TOGGLE_GAP, 364f, TOGGLE_W, TOGGLE_H)
        val btnHaptics: HitRect = HitRect(64f + (TOGGLE_W + TOGGLE_GAP) * 2f, 364f, TOGGLE_W, TOGGLE_H)

        val btnColorblind: HitRect = HitRect(64f, 258f, TOGGLE_W, TOGGLE_H)
        val btnReducedMotion: HitRect = HitRect(64f + TOGGLE_W + TOGGLE_GAP, 258f, TOGGLE_W, TOGGLE_H)
        val btnSwirlArcade: HitRect = HitRect(64f + (TOGGLE_W + TOGGLE_GAP) * 2f, 258f, TOGGLE_W, TOGGLE_H)

        val btnReset: HitRect = HitRect(64f, 152f, 408f, 64f)
        val btnAbout: HitRect = HitRect(488f, 152f, 408f, 64f)
        val btnClose: HitRect = HitRect(330f, 48f, 300f, 64f)

        val interactiveRects: List<HitRect> = listOf(
            btnCloseTop,
            btnMusic, btnSound, btnHaptics,
            btnColorblind, btnReducedMotion, btnSwirlArcade,
            btnReset, btnAbout, btnClose,
        )
    }

    object About {
        val card: HitRect = HitRect(170f, 36f, 620f, 474f)
        val btnCloseTop: HitRect = HitRect(714f, 434f, 64f, 64f)
        const val LOGO_BOTTOM_Y: Float = 418f
        const val LOGO_H: Float = 70f
        const val APP_NAME_Y: Float = 384f
        const val VERSION_Y: Float = 346f

        val trustPill: HitRect = HitRect(250f, 284f, 460f, 36f)
        const val FOOTER_Y: Float = 254f

        val btnPrivacy: HitRect = HitRect(198f, 152f, 274f, 64f)
        val btnRate: HitRect = HitRect(488f, 152f, 274f, 64f)
        val btnBack: HitRect = HitRect(340f, 64f, 280f, 64f)

        val interactiveRects: List<HitRect> = listOf(btnCloseTop, btnPrivacy, btnRate, btnBack)
    }

    object ConfirmReset {
        val card: HitRect = HitRect(220f, 130f, 520f, 280f)
        const val TITLE_Y: Float = 366f
        const val BODY1_Y: Float = 316f
        const val BODY2_Y: Float = 282f

        val btnCancel: HitRect = HitRect(260f, 156f, 210f, 64f)
        val btnConfirm: HitRect = HitRect(490f, 156f, 210f, 64f)

        val interactiveRects: List<HitRect> = listOf(btnCancel, btnConfirm)
    }

    object Splash {
        const val LOGO_BOTTOM_Y: Float = 286f
        const val LOGO_BASE_H: Float = 136f
        const val PRESENTS_Y: Float = 250f
        const val TITLE_Y: Float = 192f
        val progressBar: HitRect = HitRect(320f, 118f, 320f, 8f)
        const val SKIP_Y: Float = 82f
    }
}
