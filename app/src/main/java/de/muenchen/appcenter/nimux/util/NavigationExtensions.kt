package de.muenchen.appcenter.nimux.util

import android.os.Bundle
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import androidx.navigation.NavOptions
import androidx.navigation.Navigator
import androidx.navigation.fragment.findNavController
import timber.log.Timber

fun NavController.navigateSafely(
    directions: NavDirections,
    navigatorExtras: Navigator.Extras? = null,
): Boolean {
    val destination = currentDestination ?: return false
    if (destination.getAction(directions.actionId) == null) {
        Timber.w(
            "Skipping navigation: action %d is not available from %s",
            directions.actionId,
            destination.label
        )
        return false
    }
    return try {
        if (navigatorExtras != null) {
            navigate(directions, navigatorExtras)
        } else {
            navigate(directions)
        }
        true
    } catch (e: IllegalArgumentException) {
        Timber.w(e, "Navigation failed for action %d", directions.actionId)
        false
    } catch (e: IllegalStateException) {
        Timber.w(e, "Navigation failed for action %d", directions.actionId)
        false
    }
}

fun NavController.navigateSafely(
    @IdRes resId: Int,
    args: Bundle? = null,
    navOptions: NavOptions? = null,
    navigatorExtras: Navigator.Extras? = null,
): Boolean {
    if (resId == 0) return false
    val destination = currentDestination ?: return false
    val hasAction = destination.getAction(resId) != null
    if (!hasAction && graph.findNode(resId) == null) {
        Timber.w(
            "Skipping navigation: action/destination %d is not available from %s",
            resId,
            destination.label
        )
        return false
    }
    return try {
        if (navigatorExtras != null) {
            navigate(resId, args, navOptions, navigatorExtras)
        } else {
            navigate(resId, args, navOptions)
        }
        true
    } catch (e: IllegalArgumentException) {
        Timber.w(e, "Navigation failed for action/destination %d", resId)
        false
    } catch (e: IllegalStateException) {
        Timber.w(e, "Navigation failed for action/destination %d", resId)
        false
    }
}

fun Fragment.navigateSafely(
    directions: NavDirections,
    navigatorExtras: Navigator.Extras? = null,
): Boolean {
    if (!isAdded) return false
    val navController = runCatching { findNavController() }.getOrNull() ?: return false
    return navController.navigateSafely(directions, navigatorExtras)
}

fun Fragment.navigateSafely(
    @IdRes resId: Int,
    args: Bundle? = null,
    navOptions: NavOptions? = null,
    navigatorExtras: Navigator.Extras? = null,
): Boolean {
    if (!isAdded) return false
    val navController = runCatching { findNavController() }.getOrNull() ?: return false
    return navController.navigateSafely(resId, args, navOptions, navigatorExtras)
}

fun Fragment.popBackStackSafely(): Boolean {
    if (!isAdded) return false
    val navController = runCatching { findNavController() }.getOrNull() ?: return false
    return try {
        navController.popBackStack()
    } catch (e: IllegalStateException) {
        Timber.w(e, "Pop back stack failed")
        false
    }
}
