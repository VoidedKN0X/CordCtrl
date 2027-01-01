# Changelog

What changed in each CordCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/CordCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.12 (2027-01-01)

Checked before this release was published, with made-up servers and messages, with builds shrunk like the released one that could reach only a stand-in on the computer, and without a crash. **On a Samsung Galaxy S9:** updated from 0.1.11 with the app lock on, where a wrong PIN was refused and the right one opened the app. **On an Android emulator:** the tallest panel in six text sizes on its side and in three upright: opened, an entry tapped, scrolled to its last line and closed with Back; and a custom status whose time ran out; and a message typed on its side in English at normal text size and in German at the largest, plain, as an answer with a file, and with the list of names open; and the same field upright after a turn on its side and back. Not tried: a real Discord account and a real fingerprint.

### Fixed
- **A status of your own whose time is over is gone.** It stayed on the "You" page, and CordCtrl sent it again with the next change of your status.
- **With large text on a phone on its side, the message field stays in sight above the keyboard.** When you answered a message with a file attached, the lines above the field pushed it behind the keyboard. Those lines scroll now.
- **After you turn the phone on its side and back, the message field is where it belongs.** In FluxCtrl, which has the same code, it slid down until the app was started again: the keyboard covered its lower part, and with three navigation buttons it lay behind them, where a tap on it left the app.
- **A panel that fills almost the whole screen reacts to taps.** In two of the Ctrl apps, such a panel took no tap and didn't close with Back, with the phone on its side or with large text. CordCtrl has the same kind of panel; a narrow strip above it stays free now.

## v0.1.11 (2026-12-31)

Checked before this release was published, with made-up servers and messages and a made-up sign-in page, with builds shrunk like the released one that could reach only a stand-in on the computer, and without a crash. **On a Samsung Galaxy S9:** updated from 0.1.10 with the app lock on, where the PIN opened the app and the sign-in was kept; a message sent; a chat scrolled up; and the app lock turned off and on again, with a restart after each. A word typed in the places where CordCtrl takes text (a chat, the emoji, the search, a new message, a new post's title and message, a command, your own status), upright in English and with the phone on its side in English at the normal and in German at the largest text: it could be read above the keyboard. The same on the sign-in page in English, where before, on its side, the keyboard covered half of the field. A status set for 4 hours was sent with the same end after its text was changed, "Today" with midnight, and "Don't clear" without an end. **On an Android emulator:** 0.1.10 with the phone on its side, in English at the normal and in German at the largest text: the word typed to find an emoji was half behind the keyboard. **Not tried:** a real Discord account and its own sign-in page, an emoji of a server in your own status, the fingerprint, and a real finger.

### Fixed
- **With the phone on its side, what you type to find an emoji can be read.** The panel was half open then, with the keyboard over its field; it opens to its full height now.
- **A status of your own that ends at a set time keeps that time when you change its text.** Before, saving it again made it stay for good. "Today" ends at midnight now, not 24 hours later, and an emoji of a server stays with it.
- **With the phone on its side, what you type on Discord's sign-in page can be read.** The keyboard covered half of the field. The page now ends above the keyboard, and the app's title makes room for it.

## v0.1.10 (2026-12-31)

Checked before this release was published, with made-up servers and messages, with builds shrunk like the released one that could reach only a stand-in on the computer, and without a crash. **On a Samsung Galaxy S9:** updated from 0.1.9 with the app lock on, where the PIN opened the app and the sign-in was kept; a message sent; a chat scrolled up; and the app lock turned off and on again, with a restart after each. **On an Android emulator:** "Are you human?" in English at the normal and in German at the largest text, upright and on its side, where "Cancel" could be reached and closed it; with 0.1.9 it was out of reach on its side in both. A custom status, a new post and a command's text typed with the keyboard open, in English upright and on its side, and in German with the largest text on its side: the typed word could be read above the keyboard. The searches were read the same way on their side. A message in a chat, typed on its side in English at the normal and in German and French at the largest text, could be read, and the chat's title came back with the word still there when the keyboard closed; in 0.1.9, in German at the largest text, the field was only a strip and the word could not be read. In a new post, "Post" stood above the keyboard with the phone upright, and behind it in 0.1.9. Thirteen settings of CordCtrl and four of a server's notifications were changed and were still so after a restart; the status "Idle" too; and a custom status with an end time was set and cleared. **Not tried:** a real Discord account, a real "Are you human?" question, the fingerprint, and a real finger.

### Fixed
- **With the phone on its side, "Are you human?" shows "Cancel".** The question stood below the edge of the screen there; now the explanation stands beside it.
- **While you type a new post, "Post" stays in sight above the keyboard.** Its panel opens to its full height at once. Before, with the phone upright, the keyboard covered "Post", the tags and a part of the message.
- **With large text and the phone on its side, what you type in a chat can be read.** The keyboard left the message field only a strip of its height. The chat's title makes room for it while the keyboard is open.

## v0.1.9 (2026-12-30)

Checked before this release was published, with test copies that can't use the internet and a made-up server on a computer, and without a crash of CordCtrl. **On a Samsung Galaxy S9,** with copies shrunk like the released one: updated from 0.1.8 with the app lock on, where the PIN and the sign-in were kept; a message sent; the app lock turned off and on again, each with a restart; a chat at the largest text upright, and on its side at the largest and at the normal text. **On an Android emulator,** with copies that measure every page: German and French at the largest text upright, German on its side at the largest and at the normal text, with the menus, lists and questions open. Scrolling up in a chat while a new message comes in was tried there with 0.1.8 and 0.1.9, with a server that answers slowly, as were the choices of "Custom status" at the normal text size. **Not tried:** a real Discord account, and a real finger.

### Fixed
- **Scrolling up in a chat keeps loading older messages when a new one comes in meanwhile.** Before, the new message called that load off: what the server sent was thrown away, so that nothing older appeared, and an error could show.
- Switching between active and archived threads and posts while they load no longer shows an error.
- **"Custom status" shows every choice for when it clears.** The last ones, such as "4 hours" and "Today", were squeezed into narrow strips at the edge, and with large text they had no room at all.
- **With large text or the phone on its side, menus at the bottom of the screen scroll to their last row,** such as a voice channel's and "Custom status".
- With large text, names of chats, channels and people, and settings, get more lines instead of ending in dots.

## v0.1.8 (2026-12-29)

Checked before this release was published, with a made-up Discord server; nothing went to Discord itself. On a Samsung Galaxy S9 and on an Android emulator, each with a build like the released one except that it can only reach the made-up server. On the Galaxy S9: updated from 0.1.7 with the app lock on, the PIN and the sign-in were kept; the lock was turned off and on again; a status the server took stayed, a refused one went back with the reason; "Mark unread" at the newest message of an open chat stayed unread. On the emulator: a change the server refused while something else was being typed waited and came back into the field (0.1.7 lost it); a refused custom status was taken back (0.1.7 kept showing it, also after a new start); ten cold starts each opened a short chat at its newest message (0.1.7: eight of ten); "Mark unread" stayed after CordCtrl had been in the background, after the connection had dropped, when others wrote and after looking at a profile (0.1.7: read again in the same second); it ended with a message of your own, with opening the chat again and with opening it from a search result; a picture saved to a new file was whole, also when Android had ended CordCtrl while the place was being chosen, and it replaced an earlier file of the same name whole; with the server switched off meanwhile CordCtrl gave the reason and left no empty file; the letters in the status bar with a sheet open while the phone changed from dark to light; the pages and the question for signing out upright and on its side, in normal and in the largest text, the question also in German, French and Dutch. **Not tried:** Discord itself, a real finger, a phone with full storage, and on the Galaxy S9 everything named here for the emulator only.

### Fixed
- **A change to a message that can't be saved is no longer lost when you are already writing something else.** It waits, CordCtrl says so, and it comes back into the field once what you are writing is sent or cancelled. This works as long as the chat stays open.
- A short chat always opens at its newest message. Now and then it opened at its first one.
- A file from a message no longer stays behind empty when Android ended CordCtrl while you chose the place and Discord couldn't be reached afterwards. 0.1.7 said it was repaired, but that case was still missing.
- **"Mark unread" lasts while the chat is open.** At the newest message of an open chat it did nothing: the chat marked itself read again at once. Now it stays unread until you open the chat again or write something in it.
- When Discord refuses a status, a custom status or "Mark unread", CordCtrl takes it back and says why. Before, it looked as if it had been set.
- When a file can't be saved or a picture can't be loaded, the message is in plain words instead of "HTTP 404" or Android's own English text.
- With the phone on its side, a question uses more of the screen and scrolls as a whole, so that a long one can be read in large text. Buttons that don't fit beside each other stand under each other.
- When the phone changes between light and dark while a sheet is open, the letters in the status bar change with it.

## v0.1.7 (2026-12-27)

Checked before this release was published, with a made-up Discord server; nothing went to Discord itself. Everything here was seen on a Samsung Galaxy S9, with a build like the released one except that it can only reach the made-up server: updated from 0.1.6 with the app lock on, the PIN and the sign-in were kept and a wrong PIN was refused; the lock was turned off and on again; the PIN keys on their side in German with large text. "Try again", with 0.1.6 beside it: text you were just typing stayed where it was (0.1.6 sent both as one message), a message with a reply and a file went out whole while another message was being changed (0.1.6 saved its text into that other message, without file and reply). A message without an answer went out once more only after "Try again"; the same text written anew left the one that hadn't been sent in the chat; it was still there after 20 seconds in the background, and gone after CordCtrl was closed. An answer that took five seconds, with CordCtrl in the background meanwhile, gave one message; "Try again" from an older part of the chat went back to the newest messages. A change that couldn't be saved came back into the field and could be saved then. Holding the name, the picture and the first line of a message opened its menu, a short tap on name and picture the profile. A file that the server refused, and one whose download broke off halfway, left nothing in the chosen folder; the next try saved it whole. A page that answers "401" in front of the server: 0.1.6 deleted the sign-in, 0.1.7 stayed signed in, also after a new start, and loaded again once the page was gone; the server's own refusal showed the sign-in page after one request. In a test build on the S9: a setting that couldn't be saved said so; settings that couldn't be read were named, "Try again" brought them back once the file was good, and "Start over" asked first and put the damaged file aside; settings saved to a file after Android had ended CordCtrl behind the page for choosing it were whole, and settings that couldn't be read left no new file and an earlier file as it was. **Not tried:** Discord itself, a real proxy or VPN, a real finger, and a phone with full storage.

### Fixed
- **A proxy, a VPN or a hotel's Wi-Fi that answers "401" no longer signs you out.** CordCtrl took that for Discord's answer and deleted the sign-in from the phone. Now only Discord's own refusal does that.
- **"Try again" sends a message that didn't go exactly as it was,** with its files and its reply. Before, its text was put into the message field and sent together with what you were just typing there; while you were changing another message, that one was replaced by both; and the files and the reply were lost.
- A message that didn't go stays in the chat until you send it again or delete it, also when CordCtrl was in the background or connected anew. It is gone when CordCtrl is closed.
- When a change to a message can't be saved, your text comes back into the field, unless you are writing something else by then.
- Holding the first line of a message opened its writer's profile instead of the menu with "Delete" and "Copy text".
- With the phone on its side, the PIN keys were below the edge of the screen. They now stand beside the dots.
- A setting that can't be saved, for example because the phone's storage is full, says so. Before, the switch only jumped back.
- A file from a message that can't be fetched leaves no empty file behind in the place you chose, and neither do settings that can't be read. When Android ended CordCtrl while you chose the place, it now says that nothing was saved.

## v0.1.6 (2026-12-26)

Checked before this release was published, with a made-up Discord server; nothing went to Discord itself. On a Samsung Galaxy S9, a build like the released one, updated from 0.1.5 with the app lock on: the PIN and the sign-in were kept, a wrong PIN was refused, and the pressed keys looked right again after it. After a pause in which the server had ended the connection, 0.1.5 couldn't send a message and this version sent it once, twice in a row; when the server took a message and the connection ended before its answer, it also went out once. The lock was turned on, off and on again, the PIN changed, with Back pressed while it was checked and saved, and "Forgot PIN?" removed the sign-in and the lock. On an Android emulator with a pretend fingerprint: turning on fingerprint unlock asked for the PIN first, a finger added later turned it off and the PIN was asked, and "Forgot PIN?" reset nothing until the emulator's screen lock was given. Also there: deleting a message after a pause and with the answer missing went out once each time; a damaged settings file was named, "Start over" put it aside, and "Forgot PIN?" removed everything; the lock page in German and French with large text, where the keys stayed in place. Known: holding the first line of a message, right under the name, can open the writer's profile instead of the menu; hold the message a little lower. With the phone sideways, the PIN keys are below the edge of the screen; hold it upright to type the PIN. Not tried: a real finger, a real screen lock with "Forgot PIN?" on a phone, full storage, and calls.

### Changed
- **Turning on fingerprint unlock asks for your PIN first.** That way nobody can add their own finger while the app happens to be open. If it is on already, nothing changes.

### Fixed
- **A message after a short pause no longer fails.** When Discord, or something between it and your phone, had just ended an unused connection, a message or another change could fail although you were online. Changes now get their own connection, and still go out only once.
- "Delete everything and reset" (Forgot PIN?) now also deletes CordCtrl's settings, with a damaged settings file that was put aside before. They stayed on the phone. The question before it now says so.
- "Not known if it was done" now comes first in the message after a change without an answer, so that it isn't cut off.
- Turning the lock off is refused when the app locks at that same moment.
- Back and Cancel no longer leave a PIN page while your PIN is being checked or saved. The page says "Saving…" meanwhile.
- The PIN keys no longer move when a longer message comes or goes.
- After a wrong PIN, some of the keys you had pressed lost their background.

## v0.1.5 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with a made-up Discord server; nothing went to Discord itself. A build like the released one, updated from 0.1.4 with the app lock on: the PIN and the sign-in were kept, and a wrong PIN was refused. When the server took a message and the connection ended before its answer, 0.1.4 sent it six times, and this version once. A message that never reached the server stayed in the chat with a note until CordCtrl was closed. On its own: the lock turned on, off and on again. A test build with a made-up confirmation instead of the phone's screen lock: with a lock file damaged in one place the PIN still worked; with damaged settings CordCtrl said so, and Try again brought them back once the file was good; Start over asked first, put the damaged file aside and kept the sign-in; "Forgot PIN?" signed out and removed the lock. Not tried on a phone: full storage, a web page in place of Discord's answer, a sign-in that can't be opened, a lock file damaged in both places, several addresses for one server, a CAPTCHA, calls, notifications, a settings file, and the fingerprint.

### Fixed
- **"Wrong PIN" for the right PIN after a phone update.** The PIN is checked with a key in the phone's secure hardware, and after a system update some phones can't use that key any more. CordCtrl now asks the hardware itself. If the key is lost, the lock screen says so, your fingerprint opens it, and you choose a PIN again. Without a fingerprint, the phone's screen lock lets you reset the lock and keep your sign-in. If the secure storage only didn't answer, it says that instead of counting a wrong try.
- **A saved sign-in that can't be opened no longer looks like signed out.** CordCtrl says what happened, keeps it exactly as it was saved, and tries again by itself. Signing in again is your choice.
- Turning the phone keeps the page you are on and what you were typing.
- When a server has several addresses and the first ones lead nowhere, which can happen with a VPN, CordCtrl tries them side by side instead of waiting for one after the other.
- **A message goes out once.** When the connection ended before the answer, CordCtrl could send the same message again by itself. It now says under the message that it isn't known whether it was sent, and that goes by itself when the message is in the chat.
- A message that wasn't sent stays in the chat when it loads again, until CordCtrl is closed. Before, it disappeared.
- A web page that something in between sends, such as a proxy's sign-in page, is no longer taken as Discord's answer to a change.
- **Damaged settings no longer count as none.** When the file with your settings couldn't be read, CordCtrl started with the standard settings without a word, and the next change replaced your own. Now it says so, changes nothing, and lets you try again or start over. Until then "Hide in screenshots" and "Hide in recent apps" count as on, notifications leave out the text, and pictures load when you tap them. A file that is only unreadable for a moment is tried again by itself.
- When you sign out and the sign-in can't be deleted from the phone, usually because its storage is full, CordCtrl says so. Before, it came back at the next start without a word.
- No settings file is saved while your settings can't be read, and CordCtrl says so. It would have held the standard settings (checked only in automatic tests).

### Security
- **The app lock only goes off once that is saved.** On a phone with full storage, turning it off could delete its keys although "off" wasn't saved, and at the next start no PIN opened the lock any more. Now the lock stays on, your PIN keeps working, and CordCtrl says so.
- **A damaged lock file no longer opens the app.** Android reads such a file as an empty one, so CordCtrl took it for "no app lock". The lock is now saved in two places with a checksum. If one is damaged, the other counts and your PIN keeps working. If both are, the app stays locked.
- New keys for the PIN and your sign-in are no longer made in the separate security chip but in the phone's ordinary secure hardware, and a key that still works moves over by itself. This gives up some protection against someone who takes the phone apart, for keys that survive a phone update.
- Without a key, your sign-in is not saved, and never saved unencrypted.
- A key is only replaced after the new copy was read back and opened, and nothing is deleted before that.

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
