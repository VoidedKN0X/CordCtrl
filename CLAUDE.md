# CordCtrl

Unofficial, native Discord client in the VKNXWorks Ctrl series. The Android port of CordCtrl-Linux (Rust/GTK, `~/CordCtrl-Linux` on the dev PC): same approach (a native client speaking Discord's REST API and Gateway exactly like the web client; a WebView only for Discord's sign-in page and hCaptcha), same features, strings and settings file format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), DataStore for settings, OkHttp for HTTP and WebSockets. Template: DocCtrl.

## Layout

- `data/discord/` is pure Kotlin (no Android imports), tested on the JVM; ports of CordCtrl-Linux's `src/discord/`:
  - `Model.kt` (lenient kotlinx.serialization models, snake_case, IDs as strings or numbers), `Json.kt`, `Snowflake.kt`.
  - `Markdown.kt` (Discord's markdown → blocks and inlines), `Store.kt` (everything the Gateway says, read states, notification rules, permissions via `Perms.kt`), `Proto.kt` (settings protobuf: folders and status), `RateLimit.kt`, `Props.kt` (super properties from the WebView's user agent), `Build.kt` (web build number), `Zlib.kt` (zlib-stream), `Qr.kt` (QR encoder, identical output to qrcodegen), `EmojiTable.kt` (`assets/emoji.tsv`, gemoji).
  - `Rest.kt` + `Api.kt` (endpoints, headers, rate limits, CAPTCHA retry), `Gateway.kt` (heartbeats, resume, close codes, op 37/8/3), `RemoteAuth.kt` (QR sign-in, RSA-OAEP SHA-256).
- `data/Session.kt` (client.rs: the signed-in session, applied on the main thread; `rev` drives Compose), `data/Account.kt` (token sealed with the data key), `data/Images.kt` (cache and downloads), `data/settings/`.
- `notify/`: `Notifier` (channels: mentions+DMs high, server messages, calls, service), `BackgroundService` (specialUse FGS, only while Run in the background + notifications + signed in), `BootReceiver`, `ActionReceiver` (Mark as read).
- `ui/`: `home/` (tabs), `screens/` (guild, forum, members, pins, search, friends, profile, notification settings, slash commands, viewer), `chat/` (ChatScreen, MessageItem, RichText, Composer, Actions), `signin/` (welcome, WebView sign-in, QR, CAPTCHA), `settings/`.

## Hard rules

- **Never automate an account.** Every request follows something you did, or keeps the connection alive (heartbeat, acks of what you read, subscriptions for the screen you're on). No features beyond CordCtrl-Linux's; Discord's terms don't allow third-party clients, so behave exactly like the web client.
- Never log in to a real Discord account while developing. Debug builds only (`BuildConfig.DEBUG`) can point at CordCtrl-Linux's local mock (`cargo run --example cordmock 47821`, `adb reverse`, `am start --es mock http://127.0.0.1:47821 --es token mock-token.for-tests-only.0000`); release builds have no such hook and only allow HTTPS (`res/xml/network_security_config.xml`, debug override in `src/debug`).
- Background work only with "Run in the background" on (and notifications, and signed in); no wake locks; without it the Gateway closes a minute after the app leaves the screen.
- **Google-free**, telemetry-free. arm64-v8a only (`-Pctrl.emulatorAbi=x86_64` for local emulator tests only).
- Every user-facing string in `strings.xml` in en/nl/fr/de. New strings: add them to `~/ctrl-android-tools/cordctrl-strings.py` and run `android-strings.py` (translations from CordCtrl-Linux's `data/i18n`). Singular/plural pairs are `_one`/`_other` picked by `Context.pl` (French uses the singular for 0, as on Linux).
- `GroupRow`'s last parameter is `trailing`: always pass `onClick = { … }` by name.
- Settings open only from the profile picture. The settings backup (`{"app":"CordCtrl","version":1,"settings":{…}}`) stays compatible with CordCtrl-Linux both ways.

## Tests

`./gradlew testDebugUnitTest`: JUnit 4 tests for `data/` (the Linux test vectors for markdown, store and notification rules, member list ops, permissions, protobuf, rate limits, zlib, props, build number, emoji shortcodes; QR output against qrcodegen's in `src/test/resources/qr-reference.txt`; REST headers, 429, CAPTCHA and 401 against a local `HttpServer`; settings backups including a Linux file). CI runs them in the build job.

## Build, signing, releasing, changelog

As DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, compileSdk 37, minSdk 35, targetSdk 36; OkHttp 4.12.0 (as HomeCtrl/JellyCtrl); dependency verification in `gradle/verification-metadata.xml`; `build.yml` with an unsigned build job and a separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` is bumped, with a CHANGELOG section for it.
