# Changelog

What changed in each CordCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/CordCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.4 (2026-12-23)

Checked before this release was published, with test builds on a Samsung Galaxy S9, a made-up account and a stand-in server: updating from 0.1.3 with the app lock on keeps you signed in. On all three tabs, tapping the tab goes back to the top. Not tried: a real Discord account.

### Fixed
- **Tap the tab you're on to go back to the top** of its page, in the bar at the bottom and in the side rail in landscape. Until now that did nothing.

### Behind the scenes
- The "typing" line waits while the app isn't on screen. No difference in battery use was measured.

## v0.1.3 (2026-12-23)

Checked on a phone before this release was published: start signed in with a made-up account on a stand-in server, the unread counts in the tab bar and the landscape rail, light and dark, large text, four languages. The app lock's reset was checked by reading the code, not on the phone.

### Fixed
- **"Forgot PIN?" always signs out before the app lock goes.** When signing out was interrupted, by closing the app for example, cached pictures could stay behind.
- **Starting is quicker once you're signed in.** Every start loaded Android's WebView only to learn its browser name. That name is now kept until WebView is updated. The saved sign-in is now opened while the screen is being built, not before it.
- **The same browser name from the first moment.** The connection started before the saved settings were read, so it went out with another browser name and an older build number than the ones from your sign-in.
- **The unread count no longer covers the tab's icon.** It sits beside the icon, and after the name on the tab you're on.

### Changed
- **The blur behind the tab bar** is the app's own code now, drawn only when what's behind it changes, instead of a library's. It looks the same.
- **Switches in Settings** have the same icon tile as the other rows.

## v0.1.2 (2026-12-17)

### Security
- **On a locked phone, message notifications only say "New message"**, not who wrote what. Android shows the full notification once the phone is unlocked.
- Pictures in link previews only load through Discord's own media proxy. A preview without such an address has no picture, so a sender's server never learns that you read the message.
- Requests with your sign-in never follow a redirect to another address.
- The sign-in screens (Discord's page and the QR code) never show in screenshots or screen recordings, and copied text has no preview.
- The keyboard is asked not to learn from what you type in CordCtrl. Words it already knows are still suggested.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

### Fixed
- Unread counts are round, also with large text, and the name of the current tab starts clear of its count.
- A switch's explanation is never cut short; tiles next to each other are the same height; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.
- Screen readers say what the message field is for.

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
