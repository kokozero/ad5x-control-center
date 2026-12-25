# AD5X Control Center — Community Edition

[🇪🇸 Español](README.es.md) · English

**Give an old Android tablet a new life as a dedicated 3D printer dashboard.**

A free, open-source, local-network Android app for the Flashforge AD5X. It grew out of a personal project to reuse a Samsung Galaxy Tab A8 as a printer control panel. It does not need a computer, a cloud service, an account, a subscription or an internet connection after installation.

**Independent community project. Not affiliated with or endorsed by Flashforge.**

![Community Edition dashboard with simulated data](docs/dashboard.png)

## What it does

- Live print progress, elapsed and remaining time, current layer and printer state, plus an estimated finish time from a recent active-print reading.
- Switch between Spanish and English, or use the large, read-only instrument view with progress, finish time, temperatures and material status.
- Extruder and bed temperatures, target values, and a 15-minute chart that continues collecting measurements while the foreground monitor service runs.
- IFS material slots, print speed and part-cooling fan information when reported by the printer.
- Confirmed pause, resume, cancel, idle preheating, heater shutdown, speed and part-cooling fan adjustments. Controls are restricted by printer state.
- Print history (up to 200 observed jobs) and Android notifications.
- **Workshop**: estimated material/electricity costs, manual spool inventory, history statistics, configurable maintenance interval, editable PLA/PETG/TPU preheat presets, optional LAN camera snapshots.
- Filament check: advisory comparison of whole-job estimated mass with recorded stock in loaded IFS slots, and a manual slicer-based per-slot check in Workshop.
- Local demo mode with simulated readings; it never sends printer commands.

No advertising, analytics or cloud telemetry is included. No Excel export.

## 🚀 Roadmap — What's coming next

Community Edition is actively evolving!

### Version 0.6 — Personalisation
- Optional update notifications.
- Customisable dashboard.
- Initial private VPN compatibility testing.

### Version 0.7 — Remote Monitoring
- Monitor your printer from anywhere via a private VPN.
- Print status and error notifications.
- Connection loss alerts.
- Remote camera monitoring, where supported.
- Automatic reconnection.

### Future releases
- Self-hosted remote access solutions.
- Read-only remote monitoring mode.
- Secure remote controls, subject to safety testing.

Free, open source and no mandatory cloud dependency.

These are planned features, subject to testing and
community feedback, without guaranteed release dates.
Remote monitoring does not replace in-person supervision.

**Help us shape the future of AD5X Control Center!**

[Share your ideas and suggestions](https://github.com/kokozero/ad5x-control-center/issues).

## Compatibility and status

| Item | Status |
|---|---|
| Printer | Flashforge AD5X, LAN-only mode; community-documented API |
| Android | Android 8.0+ (API 26), target/compile SDK 34 |
| Tested hardware | The personal predecessor was used on a Galaxy Tab A8 SM-X200 / Android 14 with an AD5X |
| Interface | Spanish and English; bilingual documentation |
| Camera | Optional; firmware/accessory must expose the expected local HTTP endpoint |
| Release | 0.5.0-ce.1, community release candidate |

The community edition is a separate application ID: `es.ad5x.control.community`. It can coexist with the original private edition. It starts with blank connection details and its own local data; it does not migrate the private edition's settings or history. Updates from the official Community Edition 0.4.0-ce.1 use the same application ID and signing certificate. Physical installation and the new features still need on-device verification.

Other models, firmware versions and Android devices are **not guaranteed**. Report compatibility results without sharing identifiers or credentials.

## Install

1. Download the signed Community Edition APK from the repository's [**Releases** section](https://github.com/kokozero/ad5x-control-center/releases). The corresponding source is provided in the same release. Compare the APK SHA-256 with the checksum published alongside it.
2. On the AD5X enable **LAN Only** mode. Connect printer and tablet to the same trusted local Wi-Fi/network.
3. On Android allow the source app to install the APK if prompted; disable that installation permission afterward. Keep system protection enabled.
4. Open **Ajustes** (Settings) and enter your printer's own local IPv4, serial number (SN) and LAN PIN/check code. Tap **Guardar y conectar**.
5. Check the readings and chart first. Allow notifications if you want the monitor and job alerts.

![Large instrument view, simulated readings](docs/instruments.png)

![Workshop filament check, simulated values](docs/filament-check.png)

![Workshop cost calculator, simulated values](docs/workshop.png)

## Safety, estimates and privacy

- This is not a safety system or a substitute for attending the printer. Remain near it during heating and control actions. For an emergency use the printer's physical controls.
- Commands require an explicit confirmation, recent data, native allowlist/state validation and a fresh preflight query. They are sent at most once per request; an acknowledgment is not proof of success. Verify physical results. The app cannot atomically lock the printer against simultaneous external control.
- Stopping the monitoring service does **not** shut off heaters or stop a print. The foreground service can still be interrupted by Android, reboot, a network outage or loss of power.
- Local HTTP is not encrypted. Keep the printer and app on a trusted LAN; do not expose printer ports to the internet.
- Connection settings are stored in Android app-private preferences (no additional encryption); backups are disabled. History and workshop data are local. Never post screenshots or bug reports containing your SN, PIN or private network information.
- The finish time is an estimate based on a recent firmware reading; it disappears when the print is paused, data is stale, or the remaining time is unavailable.
- Filament warnings are visual advisories, not sensor measurements or automatic pauses. Total stock cannot prove that each colour is sufficient. For multicolour jobs, enter the slicer’s planned grams for the corresponding IFS slots and compare with manually recorded stock; the plan is not stored.
- Spool stock is manually adjusted. Firmware weight is an estimate, potentially incomplete for multicolour jobs. Electricity cost uses your estimated average power and tariff, not metered energy. Maintenance hours are based on observed closed jobs, not an internal lifetime counter.
- Camera snapshots are optional and only requested while enabled and visible. Opening a camera stream in your browser is an explicit action.

## Build from source

Open this folder in Android Studio, with JDK 17, Android SDK 34 and Gradle 8.9 (Android Gradle Plugin 8.7.3). Build a debug APK using **Build APK(s)**, or run `gradle :app:assembleDebug` with that installed Gradle version. Debug signing uses your own local debug key.

A distributable release should use a separate, privately held signing certificate. See [build & release guide](docs/BUILD.md) for a direct Android SDK build, signing and tests. The repository does **not** contain signing keys, passwords, binaries of third-party tools, or personal credentials.

## Project structure

- `app/src/main/java/es/ad5x/control/community/` — LAN HTTP client, foreground monitoring, state and command policy, local persistence, WebView bridge.
- `app/src/main/assets/` — offline HTML, CSS and JavaScript dashboard and workshop.
- `tests/` — Java and JavaScript unit tests, simulated native bridge and browser integration tests.
- `scripts/` — direct unsigned build and standalone JVM tests.
- [API notes and constraints](docs/API.md) — community protocol references and safety boundaries.
- [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md) · [Changelog](CHANGELOG.md)

## License

GNU General Public License, version 3 only (**GPL-3.0-only**). See [LICENSE](LICENSE). You can use, study, modify and redistribute the project under its terms. Redistributed modified covered versions must preserve the applicable license and corresponding source obligations. Commercial use is allowed by GPL v3; this project intends to provide free downloads.

The software comes with no warranty. Product names identify compatible hardware and do not imply endorsement. No Flashforge logos, proprietary firmware, or vendor application assets are included.

Project initiated by [@KokoZero](https://github.com/KokoZero), an AD5X owner in the 3D printing community. Developed with assistance from ChatGPT. See [CREDITS.md](CREDITS.md).
