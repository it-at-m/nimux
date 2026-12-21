package de.muenchen.appcenter.nimux.util

import androidx.navigation.NavAction
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDirections
import androidx.navigation.NavGraph
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationExtensionsTest {

    @Test
    fun skipsNavigationWhenCurrentDestinationDoesNotExposeAction() {
        val navController = mockk<NavController>()
        val destination = mockk<NavDestination>()
        val graph = mockk<NavGraph>()
        every { navController.currentDestination } returns destination
        every { navController.graph } returns graph
        every { graph.findNode(42) } returns null
        every { destination.label } returns "Test"
        every { destination.getAction(42) } returns null

        assertFalse(navController.navigateSafely(42))

        verify(exactly = 0) { navController.navigate(any<Int>(), any(), any()) }
    }

    @Test
    fun navigatesWhenCurrentDestinationExposesAction() {
        val navController = mockk<NavController>()
        val destination = mockk<NavDestination>()
        val action = mockk<NavAction>()
        every { navController.currentDestination } returns destination
        every { destination.label } returns "Test"
        every { destination.getAction(42) } returns action
        every { navController.navigate(42, null, null) } returns Unit

        assertTrue(navController.navigateSafely(42))

        verify { navController.navigate(42, null, null) }
    }

    @Test
    fun skipsDirectionsWhenActionIsMissing() {
        val navController = mockk<NavController>(relaxed = true)
        val destination = mockk<NavDestination>(relaxed = true)
        val directions = mockk<NavDirections>(relaxed = true)
        every { navController.currentDestination } returns destination
        every { destination.getAction(any()) } returns null

        assertFalse(navController.navigateSafely(directions))

        verify(exactly = 0) { navController.navigate(any<NavDirections>()) }
    }
}
