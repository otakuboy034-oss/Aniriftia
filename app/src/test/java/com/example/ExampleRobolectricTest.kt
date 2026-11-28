package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.WatchStatus
import com.example.domain.RankSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AniTrack", appName)
    }

    @Test
    fun `rank system level 0 to 100 and prestige formula`() {
        assertEquals(0, RankSystem.levelFrom(0))
        assertEquals(RankSystem.UNRANKED, RankSystem.getRank(0))
        assertNull(RankSystem.getRank(0).drawableRes)

        assertEquals(1, RankSystem.levelFrom(1))
        assertEquals("Newbie I", RankSystem.getRank(1).name)
        assertNotNull(RankSystem.getRank(1).drawableRes)

        assertEquals("Otaku God", RankSystem.getRank(100).name)
        assertEquals(100, RankSystem.levelFrom(10_000))
        assertEquals(0, RankSystem.prestigeOf(10_000))
        assertEquals(1, RankSystem.prestigeOf(11_000))
        assertEquals(14, RankSystem.RANKS.size)
    }

    @Test
    fun `watch status includes on hold and username helpers validate properly`() {
        assertEquals(WatchStatus.ON_HOLD, WatchStatus.fromRaw("ON_HOLD"))
        assertEquals("On Hold", WatchStatus.ON_HOLD.label)

        assertEquals("Otaku Hero", RankSystem.normalizeDisplayName("  Otaku   Hero  "))
        assertEquals("otaku_hero", RankSystem.usernameKeyOf("  Otaku   Hero  "))
        assertTrue(RankSystem.isValidDisplayName("Satoru_Gojo-01"))
        assertTrue(RankSystem.isValidDisplayName("রাকিব"))
        assertTrue(RankSystem.isValidDisplayName("আরিফ_01"))
        assertTrue(RankSystem.isValidDisplayName("Gojo Satoru"))
        assertEquals("আরিফ_01", RankSystem.usernameKeyOf("আরিফ_01"))
        assertFalse(RankSystem.isValidDisplayName("a"))
        assertFalse(RankSystem.isValidDisplayName("___"))
        assertFalse(RankSystem.isValidDisplayName("bad@email.com"))
    }
}
