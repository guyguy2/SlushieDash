package com.happypuppy.slushiedash.ui

import com.happypuppy.slushiedash.sim.FlavorId
import com.happypuppy.slushiedash.sim.ModeAndShiftCatalog
import com.happypuppy.slushiedash.sim.PrizeCatalog
import com.happypuppy.slushiedash.sim.PrizeSlot
import com.happypuppy.slushiedash.sim.RushDifficulty
import com.happypuppy.slushiedash.sim.SlushWorld
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the enlarged Slushie Dash typography and layout (ticket #255) using real `arcade_ui.fnt`
 * glyph advances: verifies scale floors and crisp downsampling (<= 1.00), >= 48u touch targets,
 * horizontal/vertical glyph fit, and zero overlap across every screen, modal, and world badge.
 */
class SlushTypographyAndLayoutTest {

    private class FontMetrics(val advances: Map<Char, Int>, val cellPx: Int)

    private val metrics: FontMetrics by lazy { loadFont() }

    private fun loadFont(): FontMetrics {
        val fnt = listOf(
            File("src/main/assets/fonts/arcade_ui.fnt"),
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
        ).firstOrNull { it.exists() } ?: error("arcade_ui.fnt not found from ${File(".").absolutePath}")

        val advances = HashMap<Char, Int>()
        var cellPx = 0
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            advances[id.toChar()] = fields["xadvance"]?.toIntOrNull() ?: return@forEach
            cellPx = maxOf(cellPx, fields["height"]?.toIntOrNull() ?: 0)
        }
        return FontMetrics(advances, cellPx)
    }

    /** GlyphLayout width in world units: sum of advances + 4px overhang (xoffset=-2, width=xadvance+4). */
    private fun textWidth(text: String, scale: Float): Float {
        val px = text.sumOf { ch ->
            metrics.advances[ch] ?: error("Glyph '$ch' missing from arcade_ui.fnt")
        } + 4
        return px * scale
    }

    /**
     * Optical ink box height for a single line at `scale`.
     * `arcade_ui.fnt` is size=36 (cap height ~27px, cell 48px); using the full 36px em height
     * provides conservative vertical clearance around optically centered text.
     */
    private fun inkHeight(scale: Float): Float = SlushTypography.ATLAS_FONT_SIZE * scale

    private fun centeredBox(text: String, centerX: Float, centerY: Float, scale: Float): HitRect {
        val w = textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(centerX - w * 0.5f, centerY - h * 0.5f, w, h)
    }

    private fun leftBox(text: String, leftX: Float, centerY: Float, scale: Float): HitRect {
        val w = textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(leftX, centerY - h * 0.5f, w, h)
    }

    private fun rightBox(text: String, rightX: Float, centerY: Float, scale: Float): HitRect {
        val w = textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(rightX - w, centerY - h * 0.5f, w, h)
    }

    private fun centeredIconAndTextBox(text: String, centerX: Float, centerY: Float, scale: Float): HitRect {
        val w = SlushTypography.BUTTON_ICON_W + SlushTypography.BUTTON_ICON_GAP + textWidth(text, scale)
        val h = inkHeight(scale)
        return HitRect(centerX - w * 0.5f, centerY - h * 0.5f, w, h)
    }

    private fun overlaps(a: HitRect, b: HitRect): Boolean =
        a.x < b.right && a.right > b.x && a.y < b.top && a.top > b.y

    private fun inside(inner: HitRect, outer: HitRect, padX: Float = 0f, padY: Float = 0f): Boolean =
        inner.x >= outer.x + padX - 0.01f &&
            inner.y >= outer.y + padY - 0.01f &&
            inner.right <= outer.right - padX + 0.01f &&
            inner.top <= outer.top - padY + 0.01f

    private fun assertNoOverlaps(tag: String, boxes: List<Pair<String, HitRect>>) {
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                assertFalse(
                    "$tag: '${boxes[i].first}' ${boxes[i].second} overlaps '${boxes[j].first}' ${boxes[j].second}",
                    overlaps(boxes[i].second, boxes[j].second),
                )
            }
        }
    }

    @Test
    fun typographyTokensMeetTargetRangesAndStayCrisp() {
        val allTokens = listOf(
            "COUNTDOWN_NUMBER" to SlushTypography.COUNTDOWN_NUMBER,
            "SPLASH_TITLE" to SlushTypography.SPLASH_TITLE,
            "SCREEN_TITLE" to SlushTypography.SCREEN_TITLE,
            "MODAL_TITLE" to SlushTypography.MODAL_TITLE,
            "ABOUT_APP_NAME" to SlushTypography.ABOUT_APP_NAME,
            "CONFIRM_TITLE" to SlushTypography.CONFIRM_TITLE,
            "CARD_TITLE" to SlushTypography.CARD_TITLE,
            "HUD_TIMER" to SlushTypography.HUD_TIMER,
            "PRIMARY_CTA" to SlushTypography.PRIMARY_CTA,
            "BUTTON_LABEL" to SlushTypography.BUTTON_LABEL,
            "TOGGLE_LABEL" to SlushTypography.TOGGLE_LABEL,
            "DIFFICULTY_LABEL" to SlushTypography.DIFFICULTY_LABEL,
            "CARD_HIGHLIGHT" to SlushTypography.CARD_HIGHLIGHT,
            "HUD_PAUSE" to SlushTypography.HUD_PAUSE,
            "HUD_METRIC" to SlushTypography.HUD_METRIC,
            "HUD_TAG" to SlushTypography.HUD_TAG,
            "SHIFT_STARS" to SlushTypography.SHIFT_STARS,
            "PRIZE_ITEM_NAME" to SlushTypography.PRIZE_ITEM_NAME,
            "SECTION_HEADER" to SlushTypography.SECTION_HEADER,
            "BODY_SUBTITLE" to SlushTypography.BODY_SUBTITLE,
            "ABOUT_VERSION" to SlushTypography.ABOUT_VERSION,
            "ABOUT_TRUST" to SlushTypography.ABOUT_TRUST,
            "ABOUT_FOOTER" to SlushTypography.ABOUT_FOOTER,
            "CAPTION_TAG" to SlushTypography.CAPTION_TAG,
            "WORLD_POPUP" to SlushTypography.WORLD_POPUP,
            "WORLD_ALERT" to SlushTypography.WORLD_ALERT,
            "WORLD_BADGE" to SlushTypography.WORLD_BADGE,
        )
        for ((name, scale) in allTokens) {
            assertTrue("$name ($scale) must stay <= 1.00 to avoid upscaling blur", scale <= SlushTypography.MAX_CRISP_SCALE)
        }

        // Target sizing ranges from ticket #255
        assertTrue(SlushTypography.SCREEN_TITLE in 0.66f..0.74f)
        assertTrue(SlushTypography.MODAL_TITLE in 0.66f..0.74f)
        assertTrue(SlushTypography.CONFIRM_TITLE in 0.66f..0.74f)
        assertTrue(SlushTypography.ABOUT_APP_NAME in 0.64f..0.70f)
        assertTrue(SlushTypography.PRIMARY_CTA in 0.54f..0.60f)
        assertTrue(SlushTypography.BUTTON_LABEL in 0.50f..0.56f)
        assertTrue(SlushTypography.TOGGLE_LABEL in 0.50f..0.56f)
        assertTrue(SlushTypography.DIFFICULTY_LABEL in 0.50f..0.56f)
        assertTrue(SlushTypography.HUD_PAUSE in 0.50f..0.56f)
        assertTrue(SlushTypography.SECTION_HEADER in 0.42f..0.46f)
        assertTrue(SlushTypography.BODY_SUBTITLE in 0.42f..0.46f)
        assertTrue(SlushTypography.ABOUT_VERSION in 0.42f..0.46f)
        assertTrue(SlushTypography.ABOUT_TRUST in 0.42f..0.46f)
        assertTrue(SlushTypography.ABOUT_FOOTER in 0.42f..0.46f)
        assertTrue(SlushTypography.CAPTION_TAG in 0.42f..0.46f)
        assertTrue(SlushTypography.WORLD_BADGE in 0.38f..0.42f)
        assertTrue(SlushTypography.WORLD_ALERT in 0.38f..0.42f)
    }

    @Test
    fun allInteractiveTouchTargetsMeet64uMinimumAndDoNotOverlap() {
        assertTrue(
            "MIN_TOUCH_TARGET (${SlushUiLayout.MIN_TOUCH_TARGET}) must be >= 64u (>= 48dp on Pixel 10)",
            SlushUiLayout.MIN_TOUCH_TARGET >= 64f,
        )
        val hudPause = SlushUiLayout.Hud.pauseButtonRect(SlushWorld.WORLD_W)
        val screenGroups = listOf(
            "HUD" to listOf(hudPause),
            "Title" to SlushUiLayout.Title.interactiveRects,
            "ShiftSelect" to SlushUiLayout.ShiftSelect.interactiveRects,
            "PrizeCounter" to SlushUiLayout.PrizeCounter.interactiveRects,
            "Pause" to SlushUiLayout.Pause.interactiveRects,
            "Results" to SlushUiLayout.Results.interactiveRects,
            "Settings" to SlushUiLayout.Settings.interactiveRects,
            "About" to SlushUiLayout.About.interactiveRects,
            "ConfirmReset" to SlushUiLayout.ConfirmReset.interactiveRects,
        )
        for ((screen, rects) in screenGroups) {
            for ((idx, r) in rects.withIndex()) {
                assertTrue(
                    "$screen button[$idx] $r must be >= ${SlushUiLayout.MIN_TOUCH_TARGET}u wide",
                    r.w >= SlushUiLayout.MIN_TOUCH_TARGET,
                )
                assertTrue(
                    "$screen button[$idx] $r must be >= ${SlushUiLayout.MIN_TOUCH_TARGET}u tall",
                    r.h >= SlushUiLayout.MIN_TOUCH_TARGET,
                )
                assertTrue(
                    "$screen button[$idx] $r must stay inside 960x540 world",
                    r.x >= 0f && r.right <= SlushWorld.WORLD_W && r.y >= 0f && r.top <= SlushWorld.WORLD_H,
                )
            }
            assertNoOverlaps("$screen buttons", rects.mapIndexed { idx, r -> "btn[$idx]" to r })
        }
    }

    @Test
    fun settingsModalFitsAllTextWithoutOverlap() {
        val l = SlushUiLayout.Settings
        assertTrue("Settings card widened to 860..900", l.card.w in 860f..900f)
        assertTrue("Settings toggles widened to 260..276", l.TOGGLE_W in 260f..276f)

        val toggles = listOf(
            l.btnMusic to "MUSIC: OFF",
            l.btnSound to "SFX: OFF",
            l.btnHaptics to "HAPTICS: OFF",
            l.btnColorblind to "COLORBLIND: OFF",
            l.btnReducedMotion to "REDUCED MOTION: OFF",
            l.btnSwirlArcade to "SWIRL IN RUSH: OFF",
        )
        for ((btn, text) in toggles) {
            val box = centeredIconAndTextBox(text, btn.centerX, btn.centerY, SlushTypography.TOGGLE_LABEL)
            assertTrue("'$text' + icon $box must fit button $btn with padding", inside(box, btn, padX = 10f, padY = 6f))
        }

        val actions = listOf(
            Triple(l.btnReset, "RESET PROGRESS", SlushTypography.BUTTON_LABEL),
            Triple(l.btnAbout, "ABOUT SLUSHIE DASH", SlushTypography.BUTTON_LABEL),
            Triple(l.btnClose, "DONE", SlushTypography.PRIMARY_CTA),
        )
        for ((btn, text, scale) in actions) {
            val box = if (btn === l.btnAbout) {
                centeredIconAndTextBox(text, btn.centerX, btn.centerY, scale)
            } else {
                centeredBox(text, btn.centerX, btn.centerY, scale)
            }
            assertTrue("'$text' $box must fit button $btn with padding", inside(box, btn, padX = 12f, padY = 6f))
        }

        val title = centeredBox("SETTINGS", l.card.centerX, l.TITLE_Y, SlushTypography.MODAL_TITLE)
        val audioHdr = leftBox("AUDIO & FEEDBACK", l.HEADER_X, l.AUDIO_HEADER_Y, SlushTypography.SECTION_HEADER)
        val a11yHdr = leftBox("ACCESSIBILITY & GAMEPLAY", l.HEADER_X, l.A11Y_HEADER_Y, SlushTypography.SECTION_HEADER)
        val dataHdr = leftBox("DATA & SUPPORT", l.HEADER_X, l.DATA_HEADER_Y, SlushTypography.SECTION_HEADER)

        for ((name, box) in listOf("title" to title, "audioHdr" to audioHdr, "a11yHdr" to a11yHdr, "dataHdr" to dataHdr)) {
            assertTrue("$name $box must sit inside Settings card", inside(box, l.card, padX = 12f, padY = 8f))
        }

        val elements = listOf(
            "title" to title,
            "btnCloseTop" to l.btnCloseTop,
            "audioHdr" to audioHdr,
            "a11yHdr" to a11yHdr,
            "dataHdr" to dataHdr,
            "btnMusic" to l.btnMusic,
            "btnSound" to l.btnSound,
            "btnHaptics" to l.btnHaptics,
            "btnColorblind" to l.btnColorblind,
            "btnReducedMotion" to l.btnReducedMotion,
            "btnSwirlArcade" to l.btnSwirlArcade,
            "btnReset" to l.btnReset,
            "btnAbout" to l.btnAbout,
            "btnClose" to l.btnClose,
        )
        assertNoOverlaps("Settings", elements)
    }

    @Test
    fun aboutModalFitsAllTextAndTrustPillWithoutClamping() {
        val a = SlushUiLayout.About
        assertTrue("About card widened to >= 620", a.card.w >= 620f)
        assertTrue("About trust pill widened to >= 460", a.trustPill.w >= 460f)

        val cx = a.card.centerX
        val logo = HitRect(cx - 40f, a.LOGO_BOTTOM_Y, 80f, a.LOGO_H)
        val appName = centeredBox("SLUSHIE DASH", cx, a.APP_NAME_Y, SlushTypography.ABOUT_APP_NAME)
        val version = centeredBox("Version 10.10.10 (1000)", cx, a.VERSION_Y, SlushTypography.ABOUT_VERSION)
        val trustText = "Offline - Ad-free - No data collected"
        val trust = centeredBox(trustText, a.trustPill.centerX, a.trustPill.centerY, SlushTypography.ABOUT_TRUST)
        val footer = centeredBox("MIT License - Happy Puppy Apps (guyguy2)", cx, a.FOOTER_Y, SlushTypography.ABOUT_FOOTER)

        for ((name, box) in listOf("logo" to logo, "appName" to appName, "version" to version, "footer" to footer)) {
            assertTrue("$name $box must fit About card", inside(box, a.card, padX = 16f, padY = 8f))
        }
        assertTrue("Trust text $trust must fit trust pill ${a.trustPill} without auto-shrink", inside(trust, a.trustPill, padX = 12f, padY = 4f))

        val buttons = listOf(
            Triple(a.btnPrivacy, "PRIVACY POLICY", SlushTypography.BUTTON_LABEL),
            Triple(a.btnRate, "RATE ON PLAY", SlushTypography.BUTTON_LABEL),
            Triple(a.btnBack, "BACK", SlushTypography.PRIMARY_CTA),
        )
        for ((btn, text, scale) in buttons) {
            val box = centeredIconAndTextBox(text, btn.centerX, btn.centerY, scale)
            assertTrue("'$text' + icon $box must fit button $btn", inside(box, btn, padX = 12f, padY = 6f))
        }

        assertNoOverlaps(
            "About",
            listOf(
                "logo" to logo,
                "btnCloseTop" to a.btnCloseTop,
                "appName" to appName,
                "version" to version,
                "trustPill" to a.trustPill,
                "footer" to footer,
                "btnPrivacy" to a.btnPrivacy,
                "btnRate" to a.btnRate,
                "btnBack" to a.btnBack,
            ),
        )
    }

    @Test
    fun titleScreenHeaderAndModeCardsFitAllTextWithoutOverlap() {
        val t = SlushUiLayout.Title
        val title = leftBox("SLUSHIE DASH", t.TITLE_X, t.TITLE_Y, SlushTypography.SCREEN_TITLE)
        val subtitle = leftBox("5-STATION ARCADE POURING", t.SUBTITLE_X, t.SUBTITLE_Y, SlushTypography.CAPTION_TAG)

        assertTrue("Header title fits header card", inside(title, t.headerCard, padX = 8f, padY = 4f))
        assertTrue("Header subtitle fits header card", inside(subtitle, t.headerCard, padX = 8f, padY = 4f))
        assertNoOverlaps(
            "Title header",
            listOf(
                "title" to title,
                "subtitle" to subtitle,
                "btnPrize" to t.btnPrize,
                "btnSettings" to t.btnSettings,
                "btnAbout" to t.btnAbout,
            ),
        )

        val prizeText = leftBox("PRIZES (9999)", t.btnPrize.x + t.PRIZE_TEXT_OFFSET_X, t.btnPrize.centerY, SlushTypography.BUTTON_LABEL)
        assertTrue("PRIZES label fits button", inside(prizeText, t.btnPrize, padX = 8f, padY = 6f))

        // Card 1: Rush
        val rushCx = t.rushCard.centerX
        val rushItems = listOf(
            "title" to centeredBox("50-CUP RUSH", rushCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE),
            "jackpot" to centeredBox("JACKPOT: 500 TICKETS", rushCx, t.CARD_SUBTITLE_Y, SlushTypography.BODY_SUBTITLE),
            "btnCasual" to t.btnDiffCasual,
            "btnArcade" to t.btnDiffArcade,
            "btnPro" to t.btnDiffPro,
            "clock" to centeredBox("55s CLOCK - 1.2s SPILL", rushCx, t.CARD_DETAIL1_Y, SlushTypography.CAPTION_TAG),
            "best" to centeredBox("BEST: 99999  |  FAST: 38.0s", rushCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG),
            "cta" to t.btnPlayRush,
        )
        for ((name, box) in rushItems) {
            assertTrue("Rush $name $box fits Rush card", inside(box, t.rushCard, padX = 8f, padY = 6f))
        }
        assertNoOverlaps("Title Rush card", rushItems)

        val diffButtons = listOf(
            t.btnDiffCasual to RushDifficulty.CASUAL.displayName,
            t.btnDiffArcade to RushDifficulty.ARCADE.displayName,
            t.btnDiffPro to RushDifficulty.DB_PRO.displayName,
        )
        for ((btn, label) in diffButtons) {
            val box = centeredBox(label, btn.centerX, btn.centerY, SlushTypography.DIFFICULTY_LABEL)
            assertTrue("Difficulty '$label' $box fits $btn", inside(box, btn, padX = 6f, padY = 6f))
        }
        assertTrue(
            "PLAY 50-CUP RUSH fits button",
            inside(centeredBox("PLAY 50-CUP RUSH", t.btnPlayRush.centerX, t.btnPlayRush.centerY, SlushTypography.PRIMARY_CTA), t.btnPlayRush, padX = 10f, padY = 6f),
        )

        // Card 2: Campaign
        val campCx = t.campaignCard.centerX
        val campItems = listOf(
            "title" to centeredBox("SHIFT CAMPAIGN", campCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE),
            "sub" to centeredBox("4 VENUES - 12 SHIFTS", campCx, t.CARD_SUBTITLE_Y, SlushTypography.CAPTION_TAG),
            "stars" to centeredBox("36 / 36 STARS", campCx, t.CARD_METRIC_Y, SlushTypography.CARD_HIGHLIGHT),
            "d1" to centeredBox("DOUBLE SWIRL CUPS", campCx, t.CARD_DETAIL1_Y, SlushTypography.CAPTION_TAG),
            "d2" to centeredBox("& VIP GOLDEN CUPS", campCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG),
            "cta" to t.btnPlayCampaign,
        )
        for ((name, box) in campItems) {
            assertTrue("Campaign $name $box fits Campaign card", inside(box, t.campaignCard, padX = 8f, padY = 6f))
        }
        assertNoOverlaps("Title Campaign card", campItems)
        assertTrue(
            "SELECT SHIFT fits button",
            inside(centeredBox("SELECT SHIFT", t.btnPlayCampaign.centerX, t.btnPlayCampaign.centerY, SlushTypography.PRIMARY_CTA), t.btnPlayCampaign, padX = 10f, padY = 6f),
        )

        // Card 3: Endless
        val endCx = t.endlessCard.centerX
        val endItems = listOf(
            "title" to centeredBox("ENDLESS FREEZE", endCx, t.CARD_TITLE_Y, SlushTypography.CARD_TITLE),
            "sub" to centeredBox("30s + TIME PER SERVE", endCx, t.CARD_SUBTITLE_Y, SlushTypography.CAPTION_TAG),
            "best" to centeredBox("BEST: 99999", endCx, t.CARD_METRIC_Y, SlushTypography.CARD_HIGHLIGHT),
            "cups" to centeredBox("MOST CUPS: 999", endCx, t.CARD_DETAIL1_Y, SlushTypography.BODY_SUBTITLE),
            "ramp" to centeredBox("SPEED RAMPS EVERY 15", endCx, t.CARD_DETAIL2_Y, SlushTypography.CAPTION_TAG),
            "cta" to t.btnPlayEndless,
        )
        for ((name, box) in endItems) {
            assertTrue("Endless $name $box fits Endless card", inside(box, t.endlessCard, padX = 8f, padY = 6f))
        }
        assertNoOverlaps("Title Endless card", endItems)
        assertTrue(
            "PLAY ENDLESS fits button",
            inside(centeredBox("PLAY ENDLESS", t.btnPlayEndless.centerX, t.btnPlayEndless.centerY, SlushTypography.PRIMARY_CTA), t.btnPlayEndless, padX = 10f, padY = 6f),
        )
    }

    @Test
    fun shiftSelectFitsAll12ShiftsWithoutOverlap() {
        val sh = SlushUiLayout.ShiftSelect
        val title = leftBox("SHIFT CAMPAIGN (12 SHIFTS)", sh.TITLE_X, sh.TITLE_Y, SlushTypography.MODAL_TITLE)
        val backText = centeredIconAndTextBox("BACK", sh.btnBack.centerX, sh.btnBack.centerY, SlushTypography.BUTTON_LABEL)
        assertTrue("Shift title fits card", inside(title, sh.card, padX = 12f, padY = 8f))
        assertTrue("Shift BACK fits button", inside(backText, sh.btnBack, padX = 10f, padY = 6f))
        assertNoOverlaps("ShiftSelect header", listOf("title" to title, "btnBack" to sh.btnBack, "row0" to sh.shiftCards[0]))

        for (i in ModeAndShiftCatalog.SHIFTS.indices) {
            val spec = ModeAndShiftCatalog.SHIFTS[i]
            val r = sh.shiftCards[i]
            val tags = buildString {
                append("${spec.activeStations.size}N ${spec.cupQuota}C")
                if (spec.swirlChance > 0f) append(" SWIRL")
                if (spec.vipChance > 0f) append(" VIP")
            }
            val titleBox = leftBox("S${spec.shiftNumber} ${spec.title}", r.x + sh.TEXT_PAD_X, r.top - sh.TITLE_OFFSET_FROM_TOP, SlushTypography.BODY_SUBTITLE)
            val tagsBox = leftBox(tags, r.x + sh.TEXT_PAD_X, r.y + sh.BOTTOM_ROW_OFFSET_Y, SlushTypography.CAPTION_TAG)
            val starsBox = rightBox("***", r.right - sh.TEXT_PAD_X, r.y + sh.BOTTOM_ROW_OFFSET_Y, SlushTypography.SHIFT_STARS)

            assertTrue("Shift ${spec.shiftNumber} title fits", inside(titleBox, r, padX = 8f, padY = 6f))
            assertTrue("Shift ${spec.shiftNumber} tags fit", inside(tagsBox, r, padX = 8f, padY = 6f))
            assertTrue("Shift ${spec.shiftNumber} stars fit", inside(starsBox, r, padX = 8f, padY = 6f))
            assertNoOverlaps("Shift ${spec.shiftNumber}", listOf("title" to titleBox, "tags" to tagsBox, "stars" to starsBox))
        }
    }

    @Test
    fun prizeCounterFitsAll9PrizesWithoutOverlap() {
        val pr = SlushUiLayout.PrizeCounter
        val title = leftBox("OFFLINE PRIZE COUNTER", pr.TITLE_X, pr.TITLE_Y, SlushTypography.MODAL_TITLE)
        val ticketIcon = HitRect(pr.TICKET_ICON_X, pr.TICKET_ICON_Y, pr.TICKET_ICON_SIZE, pr.TICKET_ICON_SIZE)
        val tickets = leftBox("TICKETS: 9999", pr.TICKET_TEXT_X, pr.TITLE_Y, SlushTypography.CARD_HIGHLIGHT)
        val backText = centeredIconAndTextBox("BACK", pr.btnBack.centerX, pr.btnBack.centerY, SlushTypography.BUTTON_LABEL)
        assertTrue("Prize title fits card", inside(title, pr.card, padX = 12f, padY = 8f))
        assertTrue("Prize BACK fits button", inside(backText, pr.btnBack, padX = 10f, padY = 6f))

        val colHeaders = listOf(PrizeSlot.CUP_STYLE.label, PrizeSlot.COUNTER_TRIM.label, PrizeSlot.FROSTY_HAT.label).mapIndexed { c, label ->
            "col$c" to centeredBox(label, pr.colHeaderCenterX(c), pr.COL_HEADER_Y, SlushTypography.SECTION_HEADER)
        }
        assertNoOverlaps(
            "Prize header",
            listOf("title" to title, "icon" to ticketIcon, "tickets" to tickets, "btnBack" to pr.btnBack) +
                colHeaders + listOf("firstCard" to pr.prizeCards[0]),
        )

        for (i in PrizeCatalog.ITEMS.indices) {
            val item = PrizeCatalog.ITEMS[i]
            val r = pr.prizeCards[i]
            val nameBox = leftBox(item.name, r.x + pr.TEXT_PAD_X, r.y + pr.NAME_OFFSET_Y, SlushTypography.PRIZE_ITEM_NAME)
            val descBox = leftBox(item.description, r.x + pr.TEXT_PAD_X, r.y + pr.DESC_OFFSET_Y, SlushTypography.CAPTION_TAG)
            val statusBox = leftBox("UNLOCK: ${item.costTickets} TKT", r.x + pr.TEXT_PAD_X, r.y + pr.STATUS_OFFSET_Y, SlushTypography.CAPTION_TAG)

            assertTrue("Prize '${item.name}' name fits", inside(nameBox, r, padX = 8f, padY = 6f))
            assertTrue("Prize '${item.name}' desc fits $descBox in $r", inside(descBox, r, padX = 8f, padY = 6f))
            assertTrue("Prize '${item.name}' status fits", inside(statusBox, r, padX = 8f, padY = 6f))
            assertNoOverlaps("Prize ${item.id}", listOf("name" to nameBox, "desc" to descBox, "status" to statusBox))
        }
    }

    @Test
    fun pauseResultsConfirmResetAndSplashFitWithoutOverlap() {
        // Pause
        val p = SlushUiLayout.Pause
        val pauseTitle = centeredBox("PAUSED", p.card.centerX, p.TITLE_Y, SlushTypography.SCREEN_TITLE)
        assertTrue("Pause title fits card", inside(pauseTitle, p.card, padX = 12f, padY = 8f))
        assertNoOverlaps("Pause", listOf("title" to pauseTitle, "resume" to p.btnResume, "restart" to p.btnRestart, "settings" to p.btnSettings, "menu" to p.btnMenu))
        for ((btn, label, scale) in listOf(
            Triple(p.btnResume, "RESUME", SlushTypography.PRIMARY_CTA),
            Triple(p.btnRestart, "RESTART RUN", SlushTypography.BUTTON_LABEL),
            Triple(p.btnSettings, "SETTINGS", SlushTypography.BUTTON_LABEL),
            Triple(p.btnMenu, "MAIN MENU", SlushTypography.BUTTON_LABEL),
        )) {
            val box = if (btn === p.btnResume) {
                centeredBox(label, btn.centerX, btn.centerY, scale)
            } else {
                centeredIconAndTextBox(label, btn.centerX, btn.centerY, scale)
            }
            assertTrue("Pause '$label' fits button", inside(box, btn, padX = 12f, padY = 6f))
        }

        // Results
        val r = SlushUiLayout.Results
        val cx = r.card.centerX
        val resBoxes = listOf(
            "headline" to centeredBox("SHIFT 12 COMPLETE!", cx, r.HEADLINE_Y, SlushTypography.MODAL_TITLE),
            "sub" to centeredBox("NEW PERSONAL BEST!", cx, r.SUBTITLE_Y, SlushTypography.SECTION_HEADER),
            "l1" to leftBox("CUPS SERVED: 50 / 50", r.LEFT_STAT_X, r.STAT_ROW1_Y, SlushTypography.BODY_SUBTITLE),
            "l2" to leftBox("PERFECT: 100%", r.LEFT_STAT_X, r.STAT_ROW2_Y, SlushTypography.BODY_SUBTITLE),
            "l3" to leftBox("SPILLS: 99", r.LEFT_STAT_X, r.STAT_ROW3_Y, SlushTypography.BODY_SUBTITLE),
            "r1" to leftBox("PEAK COMBO: 99", r.RIGHT_STAT_X, r.STAT_ROW1_Y, SlushTypography.BODY_SUBTITLE),
            "r2" to leftBox("SCORE: 99999", r.RIGHT_STAT_X, r.STAT_ROW2_Y, SlushTypography.BODY_SUBTITLE),
            "r3" to leftBox("TICKETS: +999", r.RIGHT_STAT_X, r.STAT_ROW3_Y, SlushTypography.BODY_SUBTITLE),
            "jp" to centeredBox("JACKPOT +500 PAID! POOL RESET TO 250", cx, r.JACKPOT_NOTE_Y, SlushTypography.CAPTION_TAG),
            "primary" to r.btnPrimary,
            "prize" to r.btnPrize,
            "menu" to r.btnMenu,
        )
        for ((name, box) in resBoxes) {
            assertTrue("Results $name $box fits card", inside(box, r.card, padX = 12f, padY = 8f))
        }
        assertNoOverlaps("Results", resBoxes)
        for ((btn, label, scale) in listOf(
            Triple(r.btnPrimary, "PLAY AGAIN", SlushTypography.PRIMARY_CTA),
            Triple(r.btnPrize, "PRIZE COUNTER", SlushTypography.BUTTON_LABEL),
            Triple(r.btnMenu, "MAIN MENU", SlushTypography.BUTTON_LABEL),
        )) {
            val box = if (btn === r.btnPrimary) {
                centeredBox(label, btn.centerX, btn.centerY, scale)
            } else {
                centeredIconAndTextBox(label, btn.centerX, btn.centerY, scale)
            }
            assertTrue("Results '$label' fits button", inside(box, btn, padX = 12f, padY = 6f))
        }

        // Confirm Reset
        val c = SlushUiLayout.ConfirmReset
        val confirmBoxes = listOf(
            "title" to centeredBox("RESET ALL PROGRESS?", c.card.centerX, c.TITLE_Y, SlushTypography.CONFIRM_TITLE),
            "b1" to centeredBox("Clears high scores, shift stars,", c.card.centerX, c.BODY1_Y, SlushTypography.BODY_SUBTITLE),
            "b2" to centeredBox("tickets, and unlocked prizes.", c.card.centerX, c.BODY2_Y, SlushTypography.BODY_SUBTITLE),
            "cancel" to c.btnCancel,
            "confirm" to c.btnConfirm,
        )
        for ((name, box) in confirmBoxes) {
            assertTrue("ConfirmReset $name fits card", inside(box, c.card, padX = 12f, padY = 8f))
        }
        assertNoOverlaps("ConfirmReset", confirmBoxes)
        assertTrue(
            "CANCEL fits button",
            inside(centeredBox("CANCEL", c.btnCancel.centerX, c.btnCancel.centerY, SlushTypography.BUTTON_LABEL), c.btnCancel, padX = 12f, padY = 6f),
        )
        assertTrue(
            "RESET fits button",
            inside(centeredBox("RESET", c.btnConfirm.centerX, c.btnConfirm.centerY, SlushTypography.BUTTON_LABEL), c.btnConfirm, padX = 12f, padY = 6f),
        )

        // Countdown & Splash
        val cd = SlushUiLayout.Countdown
        assertNoOverlaps(
            "Countdown",
            listOf(
                "num" to centeredBox("3", cd.card.centerX, cd.NUMBER_Y, SlushTypography.COUNTDOWN_NUMBER),
                "ready" to centeredBox("GET READY!", cd.card.centerX, cd.READY_Y, SlushTypography.BODY_SUBTITLE),
            ),
        )
        val sp = SlushUiLayout.Splash
        val scx = SlushWorld.WORLD_W * 0.5f
        assertNoOverlaps(
            "Splash",
            listOf(
                "presents" to centeredBox("HAPPY PUPPY APPS PRESENTS", scx, sp.PRESENTS_Y, SlushTypography.SECTION_HEADER),
                "title" to centeredBox("SLUSHIE DASH", scx, sp.TITLE_Y, SlushTypography.SPLASH_TITLE),
                "bar" to sp.progressBar,
                "skip" to centeredBox("TAP TO SKIP", scx, sp.SKIP_Y, SlushTypography.BODY_SUBTITLE),
            ),
        )
    }

    @Test
    fun topHudBarFitsWorstCaseMetricsAcross16x9And20x9WithoutOverlap() {
        val viewports = listOf(
            Triple("16:9 (960x540)", 0f to 960f, WorldSafeInsets.ZERO),
            Triple("16:9 + 24u cutout", 0f to 960f, WorldSafeInsets(left = 24f, right = 24f)),
            Triple("20:9 (1200x540)", -120f to 1080f, WorldSafeInsets.ZERO),
            Triple("Pixel 10 (1212x540 + cutout/gestures)", -126f to 1086f, WorldSafeInsets(left = 64f, right = 36f)),
        )
        val hudL = SlushUiLayout.Hud
        val cy = hudL.BAR_CENTER_Y

        for ((tag, bounds, safeInsets) in viewports) {
            val (leftX, rightX) = bounds
            val safeLeftX = hudL.safeLeftX(leftX, safeInsets)
            val safeRightX = hudL.safeRightX(rightX, safeInsets)
            val modePill = hudL.modePillRect(leftX, safeInsets = safeInsets)
            val comboChip = hudL.comboChipRect(leftX = leftX, safeInsets = safeInsets)
            val pauseBtn = hudL.pauseButtonVisualRect(rightX, safeInsets = safeInsets)

            for (modeLabel in listOf("ENDLESS", RushDifficulty.DB_PRO.displayName, "SHIFT 12")) {
                val box = centeredBox(modeLabel, modePill.centerX, cy, SlushTypography.HUD_TAG)
                assertTrue("$tag mode '$modeLabel' fits pill", inside(box, modePill, padX = 8f, padY = 4f))
            }
            val comboText = centeredBox("x4 (99)", comboChip.centerX, cy, SlushTypography.HUD_TAG)
            assertTrue("$tag combo fits chip", inside(comboText, comboChip, padX = 8f, padY = 4f))

            val hudItems = listOf(
                "modePill" to modePill,
                "cups" to leftBox("999 CUPS", safeLeftX + hudL.CUPS_OFFSET_X, cy, SlushTypography.HUD_METRIC),
                "spills" to leftBox("SPL 99", safeLeftX + hudL.SPILLS_OFFSET_X, cy, SlushTypography.HUD_TAG),
                "comboChip" to comboChip,
                "timer" to centeredBox("55.0s", hudL.TIMER_CENTER_X, cy, SlushTypography.HUD_TIMER),
                "score" to rightBox("SCR 99999", safeRightX - hudL.SCORE_RIGHT_OFFSET, cy, SlushTypography.HUD_METRIC),
                "ticketIcon" to HitRect(safeRightX - hudL.TICKET_ICON_RIGHT_OFFSET, SlushWorld.HUD_BOTTOM + 14f, hudL.TICKET_ICON_SIZE, hudL.TICKET_ICON_SIZE),
                "tickets" to leftBox("TKT 9999", safeRightX - hudL.TICKET_TEXT_RIGHT_OFFSET, cy, SlushTypography.HUD_TAG),
                "pauseBtn" to pauseBtn,
            )
            assertNoOverlaps("$tag HUD bar", hudItems)
        }
    }

    @Test
    fun stationWorldBadgesFitWithinStationWidthAndHandlePad() {
        val padW = SlushWorld.STATION_WIDTH - 20f // 156f
        for ((idx, flavor) in FlavorId.entries.withIndex()) {
            val w = textWidth(flavor.shortLabel, SlushTypography.WORLD_BADGE)
            assertTrue("Flavor '${flavor.shortLabel}' ($w) fits handle pad ($padW)", w <= padW - 16f)

            val cbLabel = SlushFormatters.colorblindStationPadLabel(idx, flavor)
            val cbW = textWidth(cbLabel, SlushTypography.WORLD_BADGE)
            assertTrue("Colorblind pad label '$cbLabel' ($cbW) fits handle pad ($padW)", cbW <= padW - 12f)
        }
        val swirlWithEmblemW = textWidth("SWIRL->5", SlushTypography.WORLD_BADGE) + 4f + 18f
        assertTrue(
            "SWIRL->5 + destination emblem ($swirlWithEmblemW) fits station width (${SlushWorld.STATION_WIDTH})",
            swirlWithEmblemW <= SlushWorld.STATION_WIDTH - 16f,
        )
        val stationBadges = listOf(
            "SWIRL->5" to SlushTypography.WORLD_BADGE,
            "TOP OFF!" to SlushTypography.WORLD_ALERT,
            "VIP 3X" to SlushTypography.WORLD_BADGE,
            "CLEANING!" to SlushTypography.WORLD_ALERT,
            "NO CUP! RINSE" to SlushTypography.WORLD_BADGE,
            "SPLASHED!" to SlushTypography.WORLD_BADGE,
        )
        for ((text, scale) in stationBadges) {
            val w = textWidth(text, scale)
            assertTrue("Station badge '$text' ($w) fits station width (${SlushWorld.STATION_WIDTH})", w <= SlushWorld.STATION_WIDTH - 16f)
        }
    }

    @Test
    fun slushUiLayoutHasZeroAndroidOrGdxImports() {
        val src = listOf(
            File("src/main/java/com/happypuppy/slushiedash/ui/SlushUiLayout.kt"),
            File("app/src/main/java/com/happypuppy/slushiedash/ui/SlushUiLayout.kt"),
        ).firstOrNull { it.exists() } ?: error("SlushUiLayout.kt not found")
        val text = src.readText()
        assertFalse("SlushUiLayout.kt must have zero android.* imports", text.contains("import android."))
        assertFalse("SlushUiLayout.kt must have zero com.badlogic.gdx.* imports", text.contains("import com.badlogic.gdx."))
    }
}
