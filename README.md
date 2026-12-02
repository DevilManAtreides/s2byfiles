# s2byFiles

A file manager for Android: two panes, archives, APK and DEX tools, a code editor, network storages and an encrypted vault.

s2byFiles is a modified fork of [Strata](https://github.com/CluvexStudio/Strata) by CluvexStudio, licensed under the
[GNU AGPL v3.0 or later](LICENSE). Third-party components keep their own licenses.

## Building

You need the Android SDK with an NDK, and Rust with the Android targets and `cargo-ndk`.

```
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
native/fetch-pdfium.sh
native/build.sh
./gradlew :app:assembleDebug
```

Pushes to `main` build a debug APK. Pushing a tag like `v1.0.0` builds signed release APKs
(needs the `STRATA_KEYSTORE_BASE64`, `STRATA_KEYSTORE_PASSWORD`, `STRATA_KEY_ALIAS` and `STRATA_KEY_PASSWORD` secrets).
