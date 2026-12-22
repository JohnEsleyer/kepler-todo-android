#!/usr/bin/env bash
# Build, install, launch, or uninstall Kepler Todo on Android.
set -euo pipefail
APP_ID="com.kepler.todo"
MAIN_ACTIVITY="com.kepler.todo/.MainActivity"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BUILD_TYPE=debug NO_BUILD=0 NO_LAUNCH=0 UNINSTALL=0 PURGE=0 OUT_DIR="" DEVICE_SERIAL="${ANDROID_SERIAL:-}"
usage() { cat <<USAGE
Usage: ./install.sh [options]
  --release         Build/install release APK
  --no-build        Use an existing APK
  --no-launch       Do not open after install
  --device SERIAL   Select a device directly (or use ANDROID_SERIAL)
  --out DIR         Export APK; skips install when no device is connected
  --uninstall       Uninstall the app
  --purge           With --uninstall, clear app data first
  -h, --help        Show help
USAGE
}
log(){ printf '\033[1;34m==>\033[0m %s\n' "$*"; }
warn(){ printf '\033[1;33mwarning:\033[0m %s\n' "$*" >&2; }
die(){ printf '\033[1;31merror:\033[0m %s\n' "$*" >&2; exit 1; }
while (($#)); do case "$1" in
  --release) BUILD_TYPE=release; shift;; --debug) BUILD_TYPE=debug; shift;;
  --no-build) NO_BUILD=1; shift;; --no-launch) NO_LAUNCH=1; shift;;
  --device) (($#>=2)) || die "--device requires a serial"; DEVICE_SERIAL=$2; shift 2;;
  --device=*) DEVICE_SERIAL=${1#*=}; shift;;
  --out) (($#>=2)) || die "--out requires a directory"; OUT_DIR=$2; shift 2;;
  --out=*) OUT_DIR=${1#*=}; shift;; --uninstall) UNINSTALL=1; shift;; --purge) PURGE=1; shift;;
  -h|--help) usage; exit 0;; *) die "Unknown option: $1 (run ./install.sh --help)";; esac; done
find_sdk(){
  [[ -d "${ANDROID_HOME:-}" ]] && { echo "$ANDROID_HOME"; return; }
  [[ -d "${ANDROID_SDK_ROOT:-}" ]] && { echo "$ANDROID_SDK_ROOT"; return; }
  if [[ -f "$ROOT_DIR/local.properties" ]]; then local sdk; sdk="$(sed -n 's/^sdk\.dir=//p' "$ROOT_DIR/local.properties" | head -n1 | sed 's/\\:/:/g; s/\\\\/\\/g')"; [[ -d "$sdk" ]] && { echo "$sdk"; return; }; fi
  for sdk in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" /opt/android-sdk; do [[ -d "$sdk" ]] && { echo "$sdk"; return; }; done
}
SDK_DIR="$(find_sdk || true)"; ADB_BIN="$(command -v adb || true)"
[[ -n "$ADB_BIN" ]] || { [[ -x "$SDK_DIR/platform-tools/adb" ]] && ADB_BIN="$SDK_DIR/platform-tools/adb"; }
adb_cmd(){ if [[ -n "$DEVICE_SERIAL" ]]; then "$ADB_BIN" -s "$DEVICE_SERIAL" "$@"; else "$ADB_BIN" "$@"; fi; }
connected_devices(){ "$ADB_BIN" devices | awk 'NR>1 && $2=="device" {print $1}'; }

discover_network_devices(){
  local services endpoint pair_endpoint pin result
  local -a connect_endpoints=() pair_endpoints=() online=()
  services="$("$ADB_BIN" mdns services 2>/dev/null || true)"
  while IFS= read -r endpoint; do [[ -n "$endpoint" ]] && connect_endpoints+=("$endpoint"); done < <(printf '%s\n' "$services" | awk '/_adb-tls-connect\._tcp/ {print $NF}')
  while IFS= read -r endpoint; do [[ -n "$endpoint" ]] && pair_endpoints+=("$endpoint"); done < <(printf '%s\n' "$services" | awk '/_adb-tls-pairing\._tcp/ {print $NF}')

  for endpoint in "${connect_endpoints[@]}"; do
    log "Connecting to discovered Android device $endpoint"
    "$ADB_BIN" connect "$endpoint" >/dev/null 2>&1 || true
  done

  mapfile -t online < <(connected_devices)
  if ((${#online[@]} == 0 && ${#pair_endpoints[@]} > 0)) && [[ -t 0 ]]; then
    printf '\nAndroid Wireless Debugging pairing services found:\n' >&2
    local i=1
    for endpoint in "${pair_endpoints[@]}"; do printf '  %d) %s\n' "$i" "$endpoint" >&2; ((i+=1)); done
    printf 'Pair a device now? [y/N] ' >&2
    read -r result
    if [[ "$result" =~ ^[Yy]$ ]]; then
      printf 'Select pairing service number: ' >&2
      read -r result
      if [[ "$result" =~ ^[0-9]+$ ]] && ((result >= 1 && result <= ${#pair_endpoints[@]})); then
        pair_endpoint="${pair_endpoints[$((result - 1))]}"
        printf 'Enter the pairing code shown on the Android device: ' >&2
        read -r pin
        log "Pairing with $pair_endpoint"
        "$ADB_BIN" pair "$pair_endpoint" "$pin" || die "ADB pairing failed. Check the code and pairing port."
        # Android advertises a separate connect service after pairing.
        sleep 1
        services="$("$ADB_BIN" mdns services 2>/dev/null || true)"
        while IFS= read -r endpoint; do
          [[ -n "$endpoint" ]] || continue
          "$ADB_BIN" connect "$endpoint" >/dev/null 2>&1 || true
        done < <(printf '%s\n' "$services" | awk '/_adb-tls-connect\._tcp/ {print $NF}')
      else
        warn "Invalid pairing service selection; continuing with devices already connected."
      fi
    fi
  fi
}

select_device(){
  [[ -n "$ADB_BIN" ]] || die "adb not found. Install Android platform-tools or set ANDROID_HOME."
  if [[ -n "$DEVICE_SERIAL" ]]; then adb_cmd get-state >/dev/null 2>&1 || die "Device '$DEVICE_SERIAL' is unavailable."; return; fi
  discover_network_devices
  local -a found=(); while read -r serial; do [[ -n "$serial" ]] && found+=("$serial"); done < <(connected_devices)
  if ((${#found[@]} == 0)); then
    [[ -n "$OUT_DIR" ]] && { log "No authorized device found; APK was exported without installing."; return 1; }
    die "No authorized Android devices found. Connect by USB or enable Wireless debugging, pair the device, and retry."
  fi
  if ((${#found[@]} == 1)); then DEVICE_SERIAL=${found[0]}; return; fi
  printf '\nAvailable Android devices:\n' >&2
  local i=1 serial model state
  for serial in "${found[@]}"; do
    model="$("$ADB_BIN" -s "$serial" shell getprop ro.product.model 2>/dev/null | tr -d '\r' || true)"
    printf '  %d) %s%s\n' "$i" "$serial" "${model:+ · $model}" >&2
    ((i+=1))
  done
  if [[ -t 0 ]]; then
    printf 'Select device [1-%d]: ' "${#found[@]}" >&2
    read -r i
    [[ "$i" =~ ^[0-9]+$ ]] && ((i >= 1 && i <= ${#found[@]})) || die "Invalid device selection."
    DEVICE_SERIAL="${found[$((i - 1))]}"
  else
    printf 'Authorized devices: %s\n' "${found[*]}" >&2
    die "Multiple devices found in non-interactive mode. Pass --device SERIAL or set ANDROID_SERIAL."
  fi
}
if ((UNINSTALL)); then select_device; if ((PURGE)); then adb_cmd shell pm clear "$APP_ID" >/dev/null 2>&1 || true; fi; adb_cmd uninstall "$APP_ID"; exit; fi
if [[ "$BUILD_TYPE" == release ]]; then TASK=assembleRelease; APK_DIR="$ROOT_DIR/app/build/outputs/apk/release"; APK="$APK_DIR/app-release.apk"; else TASK=assembleDebug; APK_DIR="$ROOT_DIR/app/build/outputs/apk/debug"; APK="$APK_DIR/app-debug.apk"; fi
if ((!NO_BUILD)); then [[ -x "$ROOT_DIR/gradlew" ]] || die "Gradle wrapper missing."; [[ -n "$SDK_DIR" ]] && export ANDROID_HOME="${ANDROID_HOME:-$SDK_DIR}"; log "Building $BUILD_TYPE APK"; (cd "$ROOT_DIR" && ./gradlew "$TASK" --no-daemon); fi
if [[ "$BUILD_TYPE" == release && ! -f "$APK" && -f "$APK_DIR/app-release-unsigned.apk" ]]; then APK="$APK_DIR/app-release-unsigned.apk"; fi
[[ -f "$APK" ]] || die "APK not found: $APK"
if [[ "$BUILD_TYPE" == release && "$APK" == *unsigned.apk ]]; then
  [[ -n "$OUT_DIR" ]] && log "Exporting unsigned release APK; sign it with apksigner before installing."
  [[ -n "$OUT_DIR" ]] || die "Release APK is unsigned. Configure signing or use --out DIR."
fi
if [[ -n "$OUT_DIR" ]]; then mkdir -p "$OUT_DIR"; cp "$APK" "$OUT_DIR/kepler-todo-$BUILD_TYPE.apk"; log "Copied APK to $OUT_DIR/kepler-todo-$BUILD_TYPE.apk"; fi
if [[ -n "$OUT_DIR" && -z "$ADB_BIN" ]]; then log "adb not found; exported APK without installing."; exit 0; fi
if ! select_device; then exit 0; fi
log "Installing to $DEVICE_SERIAL"; adb_cmd install -r -d "$APK"; if ((!NO_LAUNCH)); then adb_cmd shell am start -n "$MAIN_ACTIVITY" >/dev/null; fi
log "Done."
