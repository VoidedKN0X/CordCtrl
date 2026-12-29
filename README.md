# CordCtrl

**An unofficial, native Discord client, without the tracking and the bloat.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/CordCtrl?label=download)](https://github.com/VoidedKN0X/CordCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) ![Google-free](https://img.shields.io/badge/Google-free-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

CordCtrl reads and writes your Discord servers, channels, threads and direct messages in a small native app: no web view around Discord's web client, no Electron, no Google services. Notifications follow your own Discord notification settings and come from CordCtrl's own connection, so they also work on de-Googled phones.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [CordCtrl for Linux phones](https://github.com/VoidedKN0X/CordCtrl-Linux), with the same features where Android allows.

> **Discord's terms don't allow third-party clients.** Accounts using them can (rarely) be flagged. CordCtrl is built to behave like Discord's own web app (see [How it talks to Discord](#how-it-talks-to-discord)) and never automates anything, but using it is at your own risk. CordCtrl is not made by or affiliated with Discord.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/CordCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## Screenshots

<p>
<img src=".github/assets/screenshots/1-channel.png" width="200" alt="Channel">
<img src=".github/assets/screenshots/2-server.png" width="200" alt="Server">
<img src=".github/assets/screenshots/3-messages.png" width="200" alt="Messages">
<img src=".github/assets/screenshots/4-direct-message.png" width="200" alt="Direct message">
</p>

## Features

- **Sign in** on Discord's own login page in a web view (CAPTCHAs, two-factor codes and new-location checks are handled by Discord's page), or with a **QR code** scanned by the Discord app on another phone (Discord's remote auth). CordCtrl never sees your password. The sign-in is sealed on the phone with a key in its secure hardware; **Sign out** asks Discord to revoke it and removes everything about the account from the phone
- **Servers** in your folders' order (folders open and close), unread (bold), mention counts, muted servers dimmed; long-press for **Mark as read** and notification settings
- **Channel lists** with categories (open and close), text, announcement, forum, media, stage and voice channels, who's in voice channels, active threads under their channel, unread, mention and muted state; channels you can't see are hidden (permissions worked out like Discord does)
- **DMs and group DMs**, most recent first, with status and custom status; start a DM from your friends list or someone's profile
- **Messages** with Discord markdown: bold, italics, underline, strikethrough, spoilers (tap to reveal), inline code and code blocks, quotes, headings, subtext, lists, masked and bare links, user, role and channel mentions, @everyone and @here, custom emoji (big when a message is only emoji), timestamps (`<t:…:R>` and the others), slash command mentions; edited marks, system messages (joins, pins, calls, boosts, threads…), forwarded messages, replies (tap to jump), "used /command" lines
- **Attachments:** pictures and videos (full screen with swipe, pinch and double-tap zoom, save, open in the browser), voice messages and audio (play in place), files (save); **send files** (several, optionally as spoilers) through Discord's cloud upload like the web client
- **Embeds** (link previews, bot embeds with fields, images, thumbnails, footers), GIFs, **stickers** (animated ones play), **polls** (vote, results), **buttons and select menus** of bots, and the newer layout components (text, sections, galleries, containers)
- **Reactions:** tap to add or remove, long-press to see who reacted, quick reactions and a full emoji picker (your servers' custom emoji and every Unicode emoji by category, with search)
- **Writing:** replies (ping the author or not), edit your messages (also Up in an empty field on a keyboard), delete, copy text or link, pin and unpin (with permission), mark unread, typing indicators both ways, suggestions for @people, roles, @everyone and @here, #channels, :emoji: and /commands, `:shortcodes:` turned into emoji, slow mode respected, messages that didn't go can be retried or deleted
- **Slash commands:** listed per channel and runnable with a form for their options (text, numbers, yes/no, choices, people, channels, roles, subcommands)
- **Threads and forums:** forum posts with tags, first message and counts (active and archived), a channel's threads, new forum posts
- **Member list** (as Discord sends it: hoisted roles, online, offline), **profiles** (banner colour, pronouns, bio, roles, member since, mutual servers, activity), **pinned messages**, **search** (server, channel or DM), **Mentions** tab (Discord's inbox)
- **Presence:** set your status (online, idle, do not disturb, invisible) and custom status (with emoji and when it clears); you go idle after 10 minutes away, as with the web client
- **Notifications** that follow your Discord notification settings (per server, channel and DM: all, mentions or nothing, mutes with end times, suppressed @everyone and role mentions, Do Not Disturb, @silent messages, blocked users), one notification per channel with its latest lines, **Mark as read** on it, taken away when you read the channel here or elsewhere; incoming DM calls are announced. Change those Discord settings from the server, channel and DM screens
- **Run in the background** (on by default): CordCtrl keeps its Gateway connection open while you're away, also after a restart, so notifications arrive. Its only regular wake-up is Discord's heartbeat (about every 41 seconds); no wake lock is held. Off: the connection closes a minute after you leave CordCtrl
- **discord:// links** from other apps open in CordCtrl; long-press the icon for **Messages** and **Mentions**
- **Settings backup:** save and restore CordCtrl's settings as a file, in the same format as CordCtrl for Linux (never your Discord sign-in, PIN or keys; privacy settings only get stricter)
- **App lock** with its own PIN and optional fingerprint unlock (notification text is hidden while it's locked), and **Hide in screenshots** / **Hide in recent apps**
- **Chat settings:** Enter key sends, link previews, load pictures always, not on mobile data or only on tap, play GIFs, show spoilers, 24-hour clock, compact messages
- **English, Dutch, French and German**, following your phone's language
- **Ctrl look**, shared by every Ctrl app: dark and light, following your phone's dark theme setting, one accent colour per app (CordCtrl's is stone, or your wallpaper's), your phone's own fonts; landscape, tablet and foldable layouts
- **Short vibrations** when you switch tabs, flip a switch or type your PIN; a firmer one when you hold a row in a list and after a wrong PIN. They are Android's own touch feedback, which has its setting in Android

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- A Discord account
- **Google-free and de-Googled:** no Google Play services, Firebase or other Google libraries. Notifications don't need Google either. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps)

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/CordCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `CordCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. You stay signed in and your settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds CordCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/CordCtrl` in Obtainium by hand.

## Is it safe to install?

- **Open source.** All of CordCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests and checks that the app has no Google libraries. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over CordCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of CordCtrl's signing certificate is:

  ```
  39:20:80:9F:98:E6:2B:89:56:A2:B3:2F:50:84:5C:D3:2F:A4:08:AC:92:73:64:6B:45:37:24:3E:7C:E3:22:DC
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum CordCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify CordCtrl-vX.Y.Z.apk -R VoidedKN0X/CordCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** CordCtrl asks for only these:

| Permission | What CordCtrl uses it for |
| --- | --- |
| Full network access | Talking to Discord (discord.com, its Gateway, CDN and media proxy), and hCaptcha when Discord asks for a CAPTCHA. Nothing else: no analytics, no other servers. |
| View network connections | Reconnecting at once when the phone gets a network back, and "Load pictures: not on mobile data". |
| Show notifications | Notifications for the messages your Discord settings say should notify, and incoming DM calls. Asked for after you sign in. |
| Run foreground service (special use) | **Run in the background:** Discord has no push service for other apps, so CordCtrl keeps its own connection open while you're away; Android only allows that from a foreground service, whose quiet notification shows while it runs. Off: no service at all. |
| Run at startup | After a restart (or an update), the background connection comes back while Run in the background is on. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| Hide other apps' floating windows | While the lock or PIN screen, the sign-in page or a destructive confirmation is showing, other apps' floating windows are hidden over it, so nothing can cover or imitate it. No prompt. |
| App-internal broadcasts (`com.vknxworks.cordctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only CordCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |

No camera, microphone, location, contacts or storage permission. Files you send come from Android's file picker; files you save go where you choose.

See [Privacy](#privacy) for what happens to your data.

## Getting started

- **Sign in:** tap **Sign in with Discord** and sign in on Discord's own page (two-factor codes and CAPTCHAs work there as on the website), or **Sign in with a QR code** and scan it with the Discord app on a phone where you're signed in (Settings > Scan QR Code). Allow notifications when Android asks.
- **Servers:** tap a server for its channels; tap a folder to open it. Long-press a server, channel or DM for Mark as read and its notification settings.
- **Chat:** long-press a message for reactions, Reply, Edit, Copy, Pin, Mark unread and Delete. Tap the channel name at the top for its topic, pins, threads, search, notification settings and slash commands. Type `@`, `#`, `:` or `/` for suggestions.
- **Messages:** your DMs; the pencil starts a new one from your friends list.
- **Mentions:** messages that mention you, newest first.

Your status, Friends, Settings, Sign out and About are behind your picture at the top right of every tab.

## How it talks to Discord

CordCtrl presents itself exactly as Discord's web client does in the web view it signed in with (Android's WebView, i.e. Chrome on Android): the same user agent, client properties (`X-Super-Properties` with the web client's current build number, read from discord.com's app page once a day), `X-Discord-Locale`, `X-Discord-Timezone`, `Origin` and `Referer`, cookies; API v9; the Gateway with zlib-stream compression, the documented capabilities the web client enables, `client_state`, resume after drops and Discord's close codes; subscriptions for the server on screen (member list, typing) and member requests for unknown authors at most once per server per 30 seconds; read states acknowledged when you read; REST rate limits obeyed per bucket (`X-RateLimit-*`, `retry_after`, global limits); CAPTCHAs shown to you in Discord's hCaptcha and answered with the `X-Captcha-*` headers. Nothing runs unless you do something (or to keep the connection alive). There is no push service Discord offers to third-party apps, which is why the background connection exists.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts.
- **While it's locked**, notifications only say "New message" or "New mention", without who or what.
- **Forgot your PIN?** It can't be recovered. The lock screen offers to turn the lock off, sign you out of Discord on this phone and delete its cached pictures. If your phone has a screen lock (PIN, pattern or password), it asks for that first, so someone who picks up your unlocked phone can't reset CordCtrl's lock and get in.

**Hide in screenshots** and **Hide in recent apps** (both off by default): the first keeps CordCtrl out of screenshots and screen recordings, the second shows a blank card in the recent-apps view while screenshots still work. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** CordCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and talks to nobody but Discord (and hCaptcha, only when Discord asks for a CAPTCHA, to show it). Every build checks that the app has no Google libraries.

- **Your password never reaches CordCtrl.** You sign in on Discord's own page (in a web view whose cookies and storage are wiped before and after) or with a QR code; CordCtrl keeps only the sign-in token Discord hands out, sealed on the phone (AES-256-GCM, with a key protected by the phone's secure hardware). Signing out asks Discord to end that sign-in.
- **Nothing about your Discord account is stored** besides that token: servers, messages and settings come from Discord each time and live in memory only (messages of channels you're not looking at are dropped when you leave the app). Pictures are cached on the phone and deleted when you sign out.
- Discord sees what the web client would show it: your messages, what you read, your status, the page you're on (as the web app's address), the phone's language and time zone. CordCtrl adds nothing to that and sends none of the web client's analytics reports.
- CordCtrl is left out of Android's cloud backup and its phone-to-phone transfer.
- The Support, Report a bug, Source code and Licence links on the You page, and links in messages, open in your browser only when you tap them.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/CordCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

## What CordCtrl can't do on Android

- **Voice and video:** joining voice channels, stage channels, DM calls, screen share and Go Live are not in CordCtrl; voice channels show who's there, and incoming DM calls are announced so you can answer in the Discord app. Discord voice needs its own media protocol with end-to-end encryption (DAVE) on every call; it isn't shipped half-working.
- **Push notifications** as the official app gets them (through Google's Firebase) don't exist for third-party apps, so notifications come from CordCtrl's own background connection. While the phone is in deep sleep Android may hold the connection back, so a notification can arrive a little late; if the connection drops it resumes when the phone wakes or the network comes back.
- **Account management** (registration, password, two-factor setup, Nitro, server administration, friend requests) is left to Discord's own apps. Nitro features (other servers' emoji, bigger uploads) work as far as Discord allows them for your account, but CordCtrl can't tell in advance.
- **Lottie stickers** (animated vector stickers) show as their name.
- **Theme choice:** CordCtrl follows your phone's dark theme like every Ctrl app on Android; CordCtrl for Linux's Light, Dark and Pure black setting is kept in settings backups but not offered here.
- **Default app for Discord's web links:** Android only lets a website's own app claim `https://discord.com` links, so those open in your browser (which can hand them to CordCtrl); `discord://` links open in CordCtrl.

## How CordCtrl is made

CordCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/CordCtrl.git
   cd CordCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Or open the folder in Android Studio and press **Run** with your phone connected.

**Trying it without an account:** debug builds (never release builds) can talk to the local stand-in of Discord from CordCtrl for Linux (`cargo run --example cordmock 47821` in CordCtrl-Linux; made-up people, servers and messages only): `adb reverse tcp:47821 tcp:47821`, then `adb shell am start -n com.vknxworks.cordctrl.debug/com.vknxworks.cordctrl.MainActivity --es mock http://127.0.0.1:47821 --es token mock-token.for-tests-only.0000`.

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

CordCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your picture: **About** at the bottom of the You page has **Support CordCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/CordCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/CordCtrl/issues/new/choose). Starring the repo helps too.

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| **CordCtrl** (this app) | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

CordCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

CordCtrl uses your phone's own fonts; nothing is downloaded. The emoji names come from GitHub's [gemoji](https://github.com/github/gemoji) list (MIT licence). Discord is a trademark of Discord Inc.; CordCtrl is not affiliated with it.
