package com.vknxworks.cordctrl.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SettingsBackupTest {
    @Test
    fun roundTripAndStricterOnly() {
        val s = AppSettings(enterSends = true, loadMedia = LoadMedia.WIFI, compact = true, lockTimeout = LockTimeout.MINUTES_5, hideRecents = true, linuxTheme = "black")
        val text = SettingsBackups.export(SettingsBackups.from(s, wallpaperColour = false, reduceTransparency = true, appVersion = "0.1.0", now = "2026-01-02T10:00:00+01:00"))
        assertTrue(text.contains("\"app\": \"CordCtrl\""))
        val b = SettingsBackups.parse(text)
        assertEquals(false, b.wallpaperColour)
        assertEquals(true, b.reduceTransparency)
        val cur = AppSettings(lockTimeout = LockTimeout.MINUTE_1, notificationText = false)
        val back = SettingsBackups.apply(b, cur)
        assertTrue(back.enterSends)
        assertEquals(LoadMedia.WIFI, back.loadMedia)
        assertTrue(back.compact)
        assertEquals("black", back.linuxTheme)
        // A file never makes "Lock again" wait longer, never shows message text again, never turns hiding off.
        assertEquals(LockTimeout.MINUTE_1, back.lockTimeout)
        assertFalse(back.notificationText)
        assertTrue(back.hideRecents)
        assertEquals(LockTimeout.IMMEDIATELY, SettingsBackups.apply(SettingsBackup(lockTimeout = "IMMEDIATELY"), cur).lockTimeout)
    }

    /** A file saved by CordCtrl for Linux (prefs::export) restores here. */
    @Test
    fun linuxFileRestores() {
        val linux = """
            {
              "app": "CordCtrl",
              "version": 1,
              "settings": {
                "theme": "dark", "wallpaper_colour": true, "reduce_transparency": false, "lock_timeout": "IMMEDIATELY",
                "notifications": true, "notification_text": true, "background": false, "enter_sends": true, "embeds": false,
                "load_media": "tap", "autoplay_gifs": false, "reveal_spoilers": true, "clock_24h": false, "compact": true,
                "user_agent": "", "build_number": 0, "build_checked": 0, "last_tab": "dms"
              }
            }
        """.trimIndent()
        val back = SettingsBackups.apply(SettingsBackups.parse(linux), AppSettings())
        assertFalse(back.background)
        assertTrue(back.enterSends)
        assertFalse(back.embeds)
        assertEquals(LoadMedia.TAP, back.loadMedia)
        assertFalse(back.autoplayGifs)
        assertTrue(back.revealSpoilers)
        assertFalse(back.clock24h)
        assertTrue(back.compact)
        assertEquals("dms", back.lastTab)
        assertEquals("dark", back.linuxTheme)
    }

    /** What Android writes has every field the Linux app's Prefs reads (so it fills nothing with surprises). */
    @Test
    fun androidFileHasLinuxFields() {
        val text = SettingsBackups.export(SettingsBackups.from(AppSettings(), true, false, "0.1.0", "now"))
        for (k in listOf("theme", "wallpaper_colour", "reduce_transparency", "lock_timeout", "notifications", "notification_text", "background", "enter_sends", "embeds", "load_media", "autoplay_gifs", "reveal_spoilers", "clock_24h", "compact", "user_agent", "build_number", "build_checked", "last_tab")) {
            assertTrue(k, text.contains("\"$k\""))
        }
    }

    @Test
    fun rejectsOtherFiles() {
        for (bad in listOf("{}", "[]", "nope", """{"app":"DocCtrl","version":1,"settings":{}}""", """{"format":"cordctrl-settings"}""")) {
            try {
                SettingsBackups.parse(bad)
                fail(bad)
            } catch (e: BackupFormatException) {
                assertFalse(e.newer)
            }
        }
        try {
            SettingsBackups.parse("""{"app":"CordCtrl","version":2,"settings":{}}""")
            fail()
        } catch (e: BackupFormatException) {
            assertTrue(e.newer)
        }
    }
}
