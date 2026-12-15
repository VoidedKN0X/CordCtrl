# Security policy

Thank you for helping keep CordCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/CordCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of CordCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

Problems in Discord itself (its servers, its web client or its other apps) aren't CordCtrl's to fix: report those to Discord.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

CordCtrl talks only to Discord and keeps your Discord sign-in (a token) sealed on the phone. So these count:

- Any way for your Discord token, messages or settings to leave the phone for anywhere but Discord, or to end up readable by another app
- CordCtrl talking to any server other than Discord's, or Discord's sign-in page or a message making CordCtrl run code, open files or go somewhere you didn't choose
- Messages, embeds, links or attachments that make CordCtrl do something you didn't ask for (open a link without a tap, send a message, react), or that crash or hang it in a way that could be abused
- CordCtrl acting on your account without you doing something (beyond keeping the connection alive and marking what you read as read)
- Ways around the app lock, notification text showing while it's locked, or protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to read CordCtrl's data, start its background connection or make it do something you didn't ask for
- Weaknesses in the app lock PIN or in how the token is sealed
- Anything that lets someone run code or read files they shouldn't

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
39:20:80:9F:98:E6:2B:89:56:A2:B3:2F:50:84:5C:D3:2F:A4:08:AC:92:73:64:6B:45:37:24:3E:7C:E3:22:DC
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
