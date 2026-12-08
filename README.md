# MaterialCord for Android

**This repository contains the Android version. For the J2ME version, [go here](https://github.com/gtrxAC/Discofi).**

This Android client is displayed as **MaterialCord** and uses the application ID `com.monsef64.materialcord`. It is an independent Discord client focused on proxyless connectivity, a user-friendly interface, and maintainability. Version **1.0** requires **Android 5.0 (API 21) or newer**; Android 4.x and earlier are no longer supported. The interface uses a Material 3 theme and AndroidX/Jetpack UI libraries.

> [!NOTE]
> The application ID changed, so Android treats this build as a separate app from older Discofi installs. You can keep both installed, but accounts and settings from the old app are not automatically migrated.

> [!IMPORTANT]
> To avoid account restrictions, **use the "Direct" connection option and log in with email and password whenever possible.** If you get a CAPTCHA when logging in, you may need to enable 2FA on your account and try again **while connected to a Wi-Fi network that you have previously used Discord on**.
>
> Do **not** follow old Discord J2ME setup guides that ask you to get your token from browser developer tools.

### <div style="text-align: center;">[Download MaterialCord 1.0 (GitHub)](https://github.com/monsef64/MaterialCord/releases/latest)</div>
### <div style="text-align: center;">[Support Server](https://discord.gg/2GKuJjQagp) <small>(go to #discord-j2me-wap)</small></div>

![](/img/screenshots.png)

## Status

### Working

- Password/token login and multiple accounts
- Main menu with servers, DMs, and inbox
- Channel list with categories
- Chat with pagination, avatars, replies, and timestamps
- Sending messages and replies, inserting emoji from the composer, and attaching one file per message
- Adding/removing emoji reactions on messages
- Viewing, pinning, and unpinning channel messages
- Listing and creating active text-channel threads and forum posts
- Browsing server and group-DM member lists; opening user profiles
- Setting a custom status
- Viewing attachments and embeds
- Text formatting with [nnmarkdown](https://github.com/shinovon/nnmarkdown)
- Emojis
- Editing and deleting messages; jumping to replies
- Gateway connectivity, notifications, and unread/ping indicators
- Settings for theme, message count, and other preferences
- Material 3 color themes and Material components; AndroidX AppCompat, Core, and Preference for Jetpack UI

### Excluded from this update

- QR login
- Voice chat

### Not planned

- Friend requests (unsafe)
- Joining servers (unsafe)

## For developers

Build with **JDK 17**, **Gradle 8.9**, and **Android Gradle Plugin 8.7.3**. Install Android SDK platform 35. Android Studio can be used for development; open this repository as a Gradle project and run the `app` configuration. The app's minimum supported platform is Android 5.0 / API 21.

GitHub Actions builds **signed Release APKs only** for **ARMv7 (32-bit, `armeabi-v7a`)** and **ARM64 (64-bit, `arm64-v8a`)** on pushes, pull requests, manual dispatches, and published GitHub Releases. The workflow verifies each APK signature before uploading it; if signing credentials are missing or an APK is unsigned, the build fails and nothing is published. Download both APKs from the `materialcord-signed-arm-release-apks` workflow artifact. For published releases, GitHub Actions attaches only the signed APKs after the build succeeds. For local signed builds, configure `keystore.properties` at the repository root. To sign GitHub Actions builds, configure the repository Actions secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`; JKS and PKCS12 keystores are supported. To retry publishing signed APKs to an existing release, manually dispatch the workflow with its `release_tag` input set.
