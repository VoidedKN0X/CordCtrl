package com.vknxworks.cordctrl.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    @Test
    fun discordLinks() {
        assertEquals("channel/22/33", discordTarget("https://discord.com/channels/11/22/33"))
        assertEquals("guild/11", discordTarget("discord://-/channels/11"))
        assertEquals("channel/44", discordTarget("https://discord.com/channels/@me/44"))
        assertEquals("dms", discordTarget("discord://-/channels/@me"))
        assertEquals("dms", discordTarget("https://discord.com/channels/@me/"))
        assertEquals("profile/55", discordTarget("https://discord.com/users/55"))
        assertNull(discordTarget("https://example.org/channels/11"))
    }
}
