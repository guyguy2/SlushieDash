package com.happypuppy.slushiedash.sim

/**
 * Offline Prize Counter cosmetic catalog (9 items across 3 slots, zero IAP/ads).
 */
enum class PrizeSlot(val label: String) {
    CUP_STYLE("Cup Styles"),
    COUNTER_TRIM("Counter Trims"),
    FROSTY_HAT("Frosty Pup Hats"),
}

data class PrizeItem(
    val id: String,
    val slot: PrizeSlot,
    val name: String,
    val description: String,
    val costTickets: Int,
    val accentHex: Int,
)

object PrizeCatalog {
    const val DEFAULT_CUP_ID = "cup_classic"
    const val DEFAULT_TRIM_ID = "trim_chrome_diner"
    const val DEFAULT_HAT_ID = "hat_teal_visor"

    val ITEMS: List<PrizeItem> = listOf(
        // Cup Styles (3)
        PrizeItem(
            id = DEFAULT_CUP_ID,
            slot = PrizeSlot.CUP_STYLE,
            name = "Classic Clear",
            description = "Signature crystal arcade tumbler",
            costTickets = 0,
            accentHex = 0xE2E8F0,
        ),
        PrizeItem(
            id = "cup_neon_stripes",
            slot = PrizeSlot.CUP_STYLE,
            name = "Neon Stripes",
            description = "Electric arcade racing stripes",
            costTickets = 150,
            accentHex = 0x22D3EE,
        ),
        PrizeItem(
            id = "cup_frost_crystal",
            slot = PrizeSlot.CUP_STYLE,
            name = "Frost Crystal",
            description = "Faceted glacier prism cup",
            costTickets = 350,
            accentHex = 0x38BDF8,
        ),

        // Counter Trims (3)
        PrizeItem(
            id = DEFAULT_TRIM_ID,
            slot = PrizeSlot.COUNTER_TRIM,
            name = "Chrome Diner",
            description = "Brushed stainless counter rail",
            costTickets = 0,
            accentHex = 0x94A3B8,
        ),
        PrizeItem(
            id = "trim_synthwave_neon",
            slot = PrizeSlot.COUNTER_TRIM,
            name = "Synthwave Neon",
            description = "Cyan-amber LED counter edge",
            costTickets = 200,
            accentHex = 0xF59E0B,
        ),
        PrizeItem(
            id = "trim_glacier_ice",
            slot = PrizeSlot.COUNTER_TRIM,
            name = "Glacier Ice",
            description = "Frosted ice-crystal trim bar",
            costTickets = 400,
            accentHex = 0x34D399,
        ),

        // Frosty Pup Hats (3)
        PrizeItem(
            id = DEFAULT_HAT_ID,
            slot = PrizeSlot.FROSTY_HAT,
            name = "Teal Arcade Visor",
            description = "Frosty's signature shift visor",
            costTickets = 0,
            accentHex = 0x22D3EE,
        ),
        PrizeItem(
            id = "hat_captain_cap",
            slot = PrizeSlot.FROSTY_HAT,
            name = "Captain Cap",
            description = "Boardwalk skipper cap for Frosty",
            costTickets = 180,
            accentHex = 0xF59E0B,
        ),
        PrizeItem(
            id = "hat_jackpot_crown",
            slot = PrizeSlot.FROSTY_HAT,
            name = "Jackpot Crown",
            description = "Golden arcade champion crown",
            costTickets = 500,
            accentHex = 0xFACC15,
        ),
    )

    val DEFAULT_UNLOCKED_IDS: Set<String> = setOf(
        DEFAULT_CUP_ID,
        DEFAULT_TRIM_ID,
        DEFAULT_HAT_ID,
    )

    fun byId(id: String): PrizeItem? = ITEMS.firstOrNull { it.id == id }

    fun itemsForSlot(slot: PrizeSlot): List<PrizeItem> = ITEMS.filter { it.slot == slot }
}
