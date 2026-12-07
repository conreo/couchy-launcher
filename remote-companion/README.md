# Couchy remote buttons

This Android application owns the Accessibility service for system-wide remote mapping. Configure it in Couchy under **Settings → Remote buttons**. It has no launcher activity, network permission, backup data, or mapping editor.

The companion has an independent application ID, `com.conreo.couchytv.remote`, and an independent version. A Couchy launcher APK update leaves the installed companion package in place. Updating or reinstalling the companion itself can still require re-enabling Accessibility on some TVs.

## Build and distribution

- Build both apps with `./gradlew :app:assembleDebug :remote-companion:assembleDebug` for local testing.
- Sign both release APKs with the same Couchy release certificate. Both modules accept the existing `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` build environment.
- Publish the companion asset independently as `Couchy-Remote-Buttons.apk` on the `remote-buttons-v1.0.1` GitHub release. Mark that release as a prerelease and keep it out of Latest. This asset must be live before publishing a launcher that asks users to download it.
- Couchy uses Android's installer after the user accepts and the downloaded APK's package, version, and signing certificate match. Local builds can install the matching companion over ADB for development.
- Build the companion with a new package version only when its own functionality changes. Keep the minimum supported protocol compatible with already-installed companions.

## Runtime API

The signature-only `REMOTE_BRIDGE` permission and explicit package names restrict the API to the matching Couchy apps. The shared AIDL definitions are in `remote-protocol`.

| Entry point | Purpose |
| --- | --- |
| `RemoteApiActivity` | Open Android Accessibility settings or the companion's App info from Couchy. It exposes no standalone UI. |
| `IRemoteHost` | Attach a companion and send hardware key events to Couchy's existing mapping engine. |
| `IRemoteCompanion` | Turn key filtering on or off, bring Couchy forward for a mapped action, or invoke one of the supported Android global actions. |

The companion rebinds to the mapping engine after a launcher process restart or update. Couchy owns its mappings, vendor ADB support, and backup format. The companion filters keys only when Couchy requests capture or has active Android mappings.
