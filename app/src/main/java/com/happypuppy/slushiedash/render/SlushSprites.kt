package com.happypuppy.slushiedash.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.slushiedash.sim.CupSize
import com.happypuppy.slushiedash.sim.FlavorId
import com.happypuppy.slushiedash.sim.VenueId

/**
 * Centralized sprite, backdrop, branding, and bitmap font loader with deterministic dispose().
 */
class SlushSprites {
    val arcadeFont: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
    }
    val happyPuppyLogo: Texture = loadLinear("images/happy_puppy_logo.png")

    // 4 Widescreen backdrops
    private val backdrops: Map<VenueId, Texture> = mapOf(
        VenueId.BOARDWALK to loadLinear("sprites/bg_boardwalk.png"),
        VenueId.NEON_ARCADE to loadLinear("sprites/bg_neon_arcade.png"),
        VenueId.STADIUM_BLITZ to loadLinear("sprites/bg_stadium_blitz.png"),
        VenueId.GLACIER_ARENA to loadLinear("sprites/bg_glacier_arena.png"),
    )

    // Dispenser & handles (12)
    val tankGlassBody: Texture = loadLinear("sprites/tank_glass_body.png")
    val nozzleIdle: Texture = loadLinear("sprites/nozzle_chrome_idle.png")
    val nozzleOpen: Texture = loadLinear("sprites/nozzle_chrome_open.png")
    val leverShaftUp: Texture = loadLinear("sprites/lever_shaft_up.png")
    val leverShaftDown: Texture = loadLinear("sprites/lever_shaft_down.png")
    private val knobs: Map<FlavorId, Texture> = mapOf(
        FlavorId.CRIMSON_BERRY to loadLinear("sprites/knob_cherry.png"),
        FlavorId.GLACIER_BLUE to loadLinear("sprites/knob_blue_razz.png"),
        FlavorId.ZESTY_LIME to loadLinear("sprites/knob_lime.png"),
        FlavorId.TANGERINE_ZING to loadLinear("sprites/knob_orange.png"),
        FlavorId.SUNNY_MANGO to loadLinear("sprites/knob_mango.png"),
    )
    val dripGrateClean: Texture = loadLinear("sprites/drip_grate_clean.png")
    val dripGrateSpill: Texture = loadLinear("sprites/drip_grate_spill.png")

    // Cups & lids (6)
    private val cupShells: Map<CupSize, Texture> = mapOf(
        CupSize.SMALL to loadLinear("sprites/cup_small_shell.png"),
        CupSize.MEDIUM to loadLinear("sprites/cup_medium_shell.png"),
        CupSize.LARGE to loadLinear("sprites/cup_large_shell.png"),
        CupSize.MEGA to loadLinear("sprites/cup_mega_shell.png"),
    )
    val cupDomeLid: Texture = loadLinear("sprites/cup_dome_lid.png")
    val cupVipCrownRing: Texture = loadLinear("sprites/cup_vip_crown_ring.png")

    // Mascot & Customers (7)
    val frostyIdle: Texture = loadLinear("sprites/frosty_idle.png")
    val frostyCheer: Texture = loadLinear("sprites/frosty_cheer.png")
    val frostyOops: Texture = loadLinear("sprites/frosty_oops.png")
    val customers: Array<Texture> = arrayOf(
        loadLinear("sprites/customer_1.png"),
        loadLinear("sprites/customer_2.png"),
        loadLinear("sprites/customer_3.png"),
        loadLinear("sprites/customer_4.png"),
    )

    // Emblems, Cleanup & FX (9)
    private val emblems: Map<FlavorId, Texture> = mapOf(
        FlavorId.CRIMSON_BERRY to loadLinear("sprites/emblem_cherry.png"),
        FlavorId.GLACIER_BLUE to loadLinear("sprites/emblem_blue_razz.png"),
        FlavorId.ZESTY_LIME to loadLinear("sprites/emblem_lime.png"),
        FlavorId.TANGERINE_ZING to loadLinear("sprites/emblem_orange.png"),
        FlavorId.SUNNY_MANGO to loadLinear("sprites/emblem_mango.png"),
    )
    val propSpongeMop: Texture = loadLinear("sprites/prop_sponge_mop.png")
    val fxSlushSplat: Texture = loadLinear("sprites/fx_slush_splat.png")
    val fxFrostSparkle: Texture = loadLinear("sprites/fx_frost_sparkle.png")
    val hudTicketStrip: Texture = loadLinear("sprites/hud_ticket_strip.png")

    fun backdrop(venue: VenueId): Texture = backdrops.getValue(venue)
    fun knob(flavor: FlavorId): Texture = knobs.getValue(flavor)
    fun cupShell(size: CupSize): Texture = cupShells.getValue(size)
    fun emblem(flavor: FlavorId): Texture = emblems.getValue(flavor)

    private fun loadLinear(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(TextureFilter.Linear, TextureFilter.Linear)
        }

    fun dispose() {
        arcadeFont.dispose()
        happyPuppyLogo.dispose()
        backdrops.values.forEach { it.dispose() }
        tankGlassBody.dispose()
        nozzleIdle.dispose()
        nozzleOpen.dispose()
        leverShaftUp.dispose()
        leverShaftDown.dispose()
        knobs.values.forEach { it.dispose() }
        dripGrateClean.dispose()
        dripGrateSpill.dispose()
        cupShells.values.forEach { it.dispose() }
        cupDomeLid.dispose()
        cupVipCrownRing.dispose()
        frostyIdle.dispose()
        frostyCheer.dispose()
        frostyOops.dispose()
        customers.forEach { it.dispose() }
        emblems.values.forEach { it.dispose() }
        propSpongeMop.dispose()
        fxSlushSplat.dispose()
        fxFrostSparkle.dispose()
        hudTicketStrip.dispose()
    }
}
