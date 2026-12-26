package com.ipvio.stream

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** T-637: the app does not update itself: no search, no way to it in the settings, no permission to install. */
class AppUpdateOffTest {
    @Test fun updatesAreOffAndNoSettingLeadsToThem() {
        assertFalse(AppUpdate.ENABLED)
        assertTrue(SettingsGroups.GROUPS.none { SettingsNav.UPDATES in it.second } && SettingsNav.UPDATES !in SettingsGroups.FOOTER)
        assertTrue(SETTING_HITS.none { it.page == SettingsNav.UPDATES })
    }

    @Test fun theAppMayNotInstallOtherApps() {
        val f = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.exists() }
        assertFalse(f.readText().contains("REQUEST_INSTALL_PACKAGES"))
    }
}
