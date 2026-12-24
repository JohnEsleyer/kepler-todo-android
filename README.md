# Kepler Todo for Android

Kepler Todo for Android is a mobile task manager companion for the Kepler Todo desktop app. It stores data locally in SQLite (including optional due times for whole-day or timed tasks) and can transfer a workspace snapshot to another Kepler Todo device over a local network.

## Quick-Add Syntax (Projects & Tags)

The quick-add bar parses **leading colon-delimited (`:`) directives** before the task title so you can assign a project and attach tags directly while typing:

| Prefix | Meaning | Format |
| :--- | :--- | :--- |
| `$` | **Project** | `$<ProjectName>: <Title>` |
| `#` | **Tag** | `#<TagName>: <Title>` |
| Combined | **Project + Tags** | `$<ProjectName>: #<Tag1>: #<Tag2>: <Title>` |

Directives can appear in any order and are parsed only from the start of the line, so later colons in titles (URLs, times like `3:30 PM`) are preserved.

| You type | Project assigned | Tags added | Saved task title |
| :--- | :--- | :--- | :--- |
| `$ProjectA: Ship release notes` | `ProjectA` | *(none)* | `Ship release notes` |
| `#Authentication: Rotate JWT keys` | *(current view)* | `authentication` | `Rotate JWT keys` |
| `$ProjectA: #Authentication: Add OAuth` | `ProjectA` | `authentication` | `Add OAuth` |
| `#Authentication: $ProjectA: Add OAuth` | `ProjectA` | `authentication` | `Add OAuth` |
| `$kepler-notes: #Sync: Retry cancel` | `Kepler Notes` | `sync` | `Retry cancel` |
| `$Inbox: Capture quick idea` | `Inbox` | *(none)* | `Capture quick idea` |
| `$100: Monthly coffee budget` | *(current view)* | *(none)* | `$100: Monthly coffee budget` |

- **Project matching**: exact case-insensitive match first, then unique normalized match ignoring spaces, hyphens, and underscores.
- **Built-in `$Inbox:`**: assigns the task to Inbox even when typing from inside a project view (unless a project is literally named `Inbox`).
- **Unknown names & currency**: unmatched `$Name:` tokens containing letters show a warning chip and remain in the title; currency amounts like `$100:` are ignored safely.
- **Tag normalization**: trimmed, lowercased, leading `#` stripped, spaces converted to `-`, deduplicated, and merged with the active `#tag` view.
- **Due time**: tap the clock icon in quick-add, task details, or the calendar picker to choose a specific time or leave the task as **Whole day**.

## Requirements

- JDK 17
- Android SDK and platform tools (`adb`)
- Android Studio is optional; the included Gradle wrapper builds the app

## Build and install

Build and install the debug app on a connected device or emulator:

```bash
./install.sh
```

The script builds with the project’s Gradle wrapper, installs the APK, and launches the app. The first build needs internet access to download the required Gradle distribution and dependencies.

Useful options:

```bash
./install.sh --release
./install.sh --no-build
./install.sh --no-launch
./install.sh --device SERIAL
./install.sh --out ./dist
./install.sh --uninstall
./install.sh --uninstall --purge
```

To run the unit tests:

```bash
./gradlew testDebugUnitTest
```

## Install over Wi-Fi

Connect the Android device and computer to the same Wi-Fi network. On Android, enable **Developer options → Wireless debugging**. The installer uses ADB’s local mDNS discovery, connects to advertised devices, and lets you choose when multiple authorized devices are available. If the device has not been paired with this computer, the script can prompt for its wireless debugging pairing code.

You can also select a device directly with `--device SERIAL` or set `ANDROID_SERIAL`.

## LAN workspace transfer

Both devices must be on the same local network and use the same workspace name. In Kepler Todo, open **LAN Transfer**, scan for devices, or enter a device IP address. The receiving device asks for approval before replacing its local database with the incoming snapshot.

Android uses UDP port `53328` for discovery and HTTP port `53329` for snapshot transfer. Keep the app open during a transfer.
