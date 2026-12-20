# DURgram Gravity — official source port

Pinned official source: [Telegram Android 13.4.6](https://github.com/TelegramMessenger/Telegram-Android/commit/4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7), formerly DrKLO/Telegram.
The existing Kotlin/TDLib client remains unchanged on main. This independent migration branch does not claim a working official-source APK.

## Implemented
- Six importable native Android theme files, including deep AMOLED black and configurable accent palette. Generate a custom native theme with `python3 upstream/gravity.py --accent ABCDEF`.
- Deterministic overlay of recognized native dark theme assets. It preserves unrelated native theme values and embedded wallpaper. No layout, size or controller changes. CI checks the pinned upstream commit, supported keys and changed paths.
- Tests of ARGB, presets, deterministic output, custom accents and binary wallpaper preservation. Existing Rust outbound policy tested separately in CI.

## License and build gates
The native-source overlay scripts are GPL-2.0-or-later; upstream's license, copyright and notices must remain intact when distributing its source or derivative binaries. Existing DURgram source retains its existing license. This branch does not redistribute the upstream application binary. No upstream API ID/hash are used to sign in or build.

Before an APK can be distributed: configure *own* Telegram API ID/hash, package and signing; remove official app identity, push services, update endpoints and third-party credentials; build native dependencies and test phone login and core workflows on a device. Native source uses tgnet and Java controllers instead of TDLib. Existing Kotlin TDLib authorization, storage and JNI calls cannot be transplanted directly. A verified native outbound policy integration is required before making any Rust security claim. Do not copy session files between clients. No glass blur or new motion engine is added by a static theme. Existing native animations and controls remain intact.

## Try the theme
Download a .attheme file, send it to Saved Messages in Telegram Android as a file, open and apply it. Appearance remains native; this does not install DURgram or add DURgram privacy features.
