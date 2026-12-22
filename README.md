# Kepler Todo for Android

Kepler Todo for Android is a mobile task manager companion for the Kepler Todo desktop app. It stores data locally in SQLite and can transfer a workspace snapshot to another Kepler Todo device over a local network.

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
