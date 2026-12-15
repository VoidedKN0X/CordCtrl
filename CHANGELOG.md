# Changelog

What changed in each CordCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/CordCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.1 (2026-12-15)

### Fixed
- **With Android's notification permission refused, CordCtrl no longer keeps its background connection running** (it's only there for notifications); it starts again once you allow notifications. Refused, the permission is no longer asked at every start: turn **Notifications** on in Settings to be asked again (or to open Android's notification settings for CordCtrl).
- **discord.com/channels/@me links** open your Messages.
- **Notifications and links opened while Android had closed CordCtrl in the background now open what they point at** (CordCtrl used to come back on its last screen).
- A quick double tap on Back (or Back while a screen is still closing) no longer leaves an empty screen.
- **Sideways**, the screens keep clear of the navigation buttons and the camera cutout.
- With large text or display size, the tab bar no longer squeezes a tab out of sight; the label of the current tab gives way instead.
- Android's web view is asked for its user agent once instead of for every request.

### Changed
- The floating tab bar sits 16 dp lower, closer to the bottom edge, as in every Ctrl app.

## v0.1.0 (2026-12-15)

The first Android version of CordCtrl, the Ctrl series' unofficial, native Discord client (until now only on Linux phones).

### New
- **Sign in** on Discord's own login page in a web view (two-factor codes and CAPTCHAs are Discord's own), or with a **QR code** scanned by the Discord app on another phone. CordCtrl never sees your password; the sign-in is sealed on the phone, and **Sign out** ends it on Discord.
- **Servers** in your folders' order, **channel lists** with categories, threads, forums and voice channels (who's there), unread and mention counts, mutes; **DMs and group DMs**, most recent first, with status.
- **Messages** with Discord markdown, mentions, custom emoji, timestamps, replies, forwarded messages and system messages; older messages load as you scroll up, with a "New" line and Jump to present.
- **Attachments:** pictures and videos full screen with zoom, voice messages and audio played in place, files saved where you choose; **send files**, optionally as spoilers.
- **Embeds**, GIFs, **stickers**, **polls** (vote, results), **bot buttons and menus**, and the newer layout components.
- **Reactions** with quick reactions and a full emoji picker, who reacted; **Reply**, **Edit**, **Delete**, **Copy**, **Pin**, **Mark unread**; typing indicators; suggestions for @people, roles, #channels, :emoji: and /commands.
- **Slash commands** with a form for their options; **member list**, **profiles**, **pinned messages**, **search** and the **Mentions** inbox; **forum posts** and a channel's threads, new forum posts.
- **Status** and **custom status**; idle after 10 minutes away.
- **Notifications** that follow your Discord notification settings, one per channel with **Mark as read**, gone once you've read it anywhere; incoming DM calls announced. Change those Discord settings from the server, channel and DM screens.
- **Run in the background** (on by default): CordCtrl's own connection keeps notifications coming without Google, waking only for Discord's heartbeat.
- **discord://** links open in CordCtrl; launcher shortcuts for Messages and Mentions.
- **Settings backup** in the same format as CordCtrl for Linux, the **app lock** with PIN and fingerprint (notification text hidden while locked), **Hide in screenshots** and **Hide in recent apps**.
- English, Dutch, French and German.
