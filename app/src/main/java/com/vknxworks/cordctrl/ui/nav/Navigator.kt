package com.vknxworks.cordctrl.ui.nav

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/** One place that knows where things open. */
class Navigator(val nav: NavHostController, private val selectTab: (String) -> Unit) {

    fun navigate(route: Any) = nav.navigate(route) { launchSingleTop = true }

    fun back() {
        nav.popBackStack()
    }

    /**
     * Opens what a notification, launcher shortcut or link points at: a tab ("servers", "dms", "mentions"),
     * "guild/<id>", "channel/<id>[/<message>]", "profile/<user>[/<guild>]".
     */
    fun open(target: String) {
        val parts = target.split('/')
        val a1 = parts.getOrNull(1)?.toLongOrNull()
        val a2 = parts.getOrNull(2)?.toLongOrNull()
        when (parts[0]) {
            "servers", "dms", "mentions" -> {
                nav.popBackStack(nav.graph.findStartDestination().id, false)
                selectTab(parts[0])
            }
            "guild" -> a1?.let { navigate(GuildRoute(it)) }
            "channel" -> a1?.let { navigate(ChatRoute(it, a2 ?: 0)) }
            "profile" -> a1?.let { navigate(ProfileRoute(it, a2 ?: 0)) }
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
