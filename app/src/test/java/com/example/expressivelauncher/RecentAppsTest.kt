package com.example.expressivelauncher

import com.example.expressivelauncher.data.RecentApps
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentAppsTest {
    @Test
    fun profileAndHiddenAppsAreFilteredBeforeTakingRecentKeys() {
        val visible = linkedSetOf("mail#0", "maps#0", "music#0")
        val history = listOf("mail#10", "hidden#0", "music#0", "maps#0")
        assertEquals(listOf("music#0", "maps#0"), RecentApps.suggestionKeys(visible, history, 2))
    }

    @Test
    fun remainingSlotsFollowDrawerOrderWithoutDuplicates() {
        val visible = linkedSetOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), RecentApps.suggestionKeys(visible, listOf("b", "b"), 5))
        assertEquals(listOf("a", "b"), RecentApps.suggestionKeys(visible, emptyList(), 2))
    }

    @Test
    fun emptyProfileNeverFallsBackToAnotherProfile() {
        assertEquals(emptyList<String>(), RecentApps.suggestionKeys(emptySet(), listOf("mail#0"), 4))
    }
}
