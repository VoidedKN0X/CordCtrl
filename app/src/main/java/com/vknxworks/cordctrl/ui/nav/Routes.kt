package com.vknxworks.cordctrl.ui.nav

import kotlinx.serialization.Serializable

// Signed out
@Serializable data object WelcomeRoute
@Serializable data object WebSignInRoute
@Serializable data object QrSignInRoute

// Tabs
@Serializable data object ServersRoute
@Serializable data object DmsRoute
@Serializable data object MentionsRoute

// Opened from the profile picture: the You page, and Settings from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute
@Serializable data object FriendsRoute

// Discord
@Serializable data class GuildRoute(val guild: Long)

/** A channel, DM or thread; [around]: a message to open at (0: the latest). */
@Serializable data class ChatRoute(val channel: Long, val around: Long = 0)

/** A forum or media channel's posts, or ([threads]) a text channel's threads. */
@Serializable data class ForumRoute(val channel: Long, val threads: Boolean = false)
@Serializable data class MembersRoute(val channel: Long)
@Serializable data class PinsRoute(val channel: Long)
@Serializable data class SearchRoute(val channel: Long)
@Serializable data class ProfileRoute(val user: Long, val guild: Long = 0)
@Serializable data class CommandsRoute(val channel: Long)

/** Notification settings of a server (0: your DM settings). */
@Serializable data class NotifyGuildRoute(val guild: Long = 0)
@Serializable data class NotifyChannelRoute(val channel: Long)

/** Pictures and videos full screen: a message's media from [index], an embed's ([embed] >= 0), or [url]. */
@Serializable data class ViewerRoute(val channel: Long = 0, val message: Long = 0, val index: Int = 0, val embed: Int = -1, val url: String = "")
