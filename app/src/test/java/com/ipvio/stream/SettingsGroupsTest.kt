package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The settings overview is one grid: one column per group (T-161), Help, Reset all, Donate and About as small buttons (T-475, T-481). */
class SettingsGroupsTest {
    private val all = SettingsGroups.GROUPS.flatMap { it.second } + SettingsGroups.FOOTER

    @Test fun everyPageAppearsExactlyOnce() {
        assertEquals((0..26).toList() - SettingsNav.UPDATES, all.sorted())   // T-637: no Updates
    }

    @Test fun groupsFitOneScreenGrid() {
        assertTrue(SettingsGroups.GROUPS.size <= 5)
        // T-637: System has four since the Updates tile is gone
        assertEquals(listOf(4, 5, 5, 4, 4), SettingsGroups.GROUPS.map { it.second.size })
    }

    @Test fun discoverPageIsInTheGrid() {
        assertTrue(SettingsGroups.GROUPS.any { DiscoverSettingsLogic.PAGE in it.second })
    }

    @Test fun firstTileIsTopLeftOfTheGrid() {
        assertEquals(SettingsGroups.FIRST, SettingsGroups.GROUPS.first().second.first())
    }

    // T-376: System first, Appearance last; Backup in System. T-475: Diagnostics is a tile, Reset all, Donate and About are not
    @Test fun groupOrderStartsWithSystemAndEndsWithAppearance() {
        assertEquals(listOf("System", "Konto", "Inhalte", "Wiedergabe", "Aussehen"), SettingsGroups.GROUPS.map { it.first })
    }

    @Test fun backupTileIsInSystem() {
        assertTrue(SettingsNav.BACKUP in SettingsGroups.GROUPS.first { it.first == "System" }.second)
    }

    @Test fun diagnosticsIsATile() {
        assertTrue(14 in SettingsGroups.GROUPS.first().second)
    }

    @Test fun resetDonateAndAboutAreSmallButtons() {
        assertEquals(listOf(SettingsNav.HELP, SettingsGroups.RESET, SettingsGroups.DONATE, 19), SettingsGroups.FOOTER)
        assertTrue(SettingsGroups.GROUPS.none { g -> g.second.any { it in SettingsGroups.FOOTER } })
    }

    // T-481: Help is the first small button, so the row does not start with "Reset all"
    @Test fun helpIsFirstInTheFooter() {
        assertEquals(SettingsNav.HELP, SettingsGroups.FOOTER.first())
    }

    // T-492
    @Test fun downloadsIsATileAndThePageNumbersStay() {
        assertEquals(listOf("Downloads", "Updates"), CATS.takeLast(2).map { it.title })
        assertEquals("Downloads", CATS[SettingsNav.DOWNLOADS].title)
        assertEquals("Updates", CATS[SettingsNav.UPDATES].title)
        assertTrue(SettingsNav.DOWNLOADS in SettingsGroups.GROUPS.first { it.first == "Inhalte" }.second)
    }

    @Test fun searchFindsDownloadSettingsOnTheirPage() {
        val page = SETTING_HITS.associate { it.label to it.page }
        assertEquals(SettingsNav.DOWNLOADS, page["Nur im WLAN laden"])
        assertEquals(SettingsNav.DOWNLOADS, page["Speicherort der Downloads"])
    }

    @Test fun firstTileIsGeneral() {
        assertEquals(0, SettingsGroups.FIRST)
    }
}
