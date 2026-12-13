package com.example.dumbphone.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherGreetingTest {

    @Test
    fun `formatGreeting returns empty string when name is blank`() {
        assertEquals("", LauncherViewModel.formatGreeting("", 9))
        assertEquals("", LauncherViewModel.formatGreeting("   ", 14))
    }

    @Test
    fun `formatGreeting trims name and picks time-of-day prefix`() {
        assertEquals("Good morning, Mohan", LauncherViewModel.formatGreeting("  Mohan ", 5))
        assertEquals("Good morning, Mohan", LauncherViewModel.formatGreeting("Mohan", 11))
        assertEquals("Good afternoon, Mohan", LauncherViewModel.formatGreeting("Mohan", 12))
        assertEquals("Good afternoon, Mohan", LauncherViewModel.formatGreeting("Mohan", 16))
        assertEquals("Good evening, Mohan", LauncherViewModel.formatGreeting("Mohan", 17))
        assertEquals("Good evening, Mohan", LauncherViewModel.formatGreeting("Mohan", 23))
        assertEquals("Good evening, Mohan", LauncherViewModel.formatGreeting("Mohan", 2))
    }
}
