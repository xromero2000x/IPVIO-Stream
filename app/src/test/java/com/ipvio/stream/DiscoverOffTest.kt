package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-739: the app has no Discover: no way to it, and a stored menu order stays valid (the backup: [DiscoverBackupTest]). */
class DiscoverOffTest {
    @Test fun noSettingLeadsToDiscover() {
        assertFalse(DiscoverMenuLogic.AVAILABLE)
        assertFalse(SettingsGroups.shown(SettingsNav.DISCOVER))
        assertTrue(SETTING_HITS.all { SettingsGroups.shown(it.page) })
        assertTrue(SETTING_HITS.none { "Discover" in it.label || it.label == "Empfehlungen auf dem TV-Startbildschirm" })
    }

    @Test fun everyTileOfTheOverviewIsStillFound() {
        for (p in CATS.indices) assertEquals(p != SettingsNav.UPDATES && p != SettingsNav.DISCOVER, SettingsGroups.shown(p))
    }

    @Test fun aGoneEntryLeavesTheRestOfTheMenuInItsOrder() {
        val order = MenuLogic.parseOrder(null)
        assertEquals(order - MenuLogic.DISCOVER, DiscoverMenuLogic.gate(order, DiscoverMenuLogic.Entry.GONE))
    }

    @Test fun aStoredOrderWithDiscoverStaysAsItIs() {
        val stored = "0,13,3,1,2,14,15,10,6,7,8,9,4,11,12,5"
        assertEquals(stored, MenuLogic.parseOrder(stored).joinToString(","))
        // moving "Live TV" up goes past the entry that is not shown
        assertEquals(listOf(3, 0, 13), MenuLogic.move(MenuLogic.parseOrder(stored), 3, -1, setOf(MenuLogic.DISCOVER)).take(3))
    }
}
