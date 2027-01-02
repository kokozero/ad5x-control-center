# Nexo Print Control — Community Edition

Formerly AD5X Control Center. Same app, same signature: it installs over your current version. The APK file keeps its previous name so that update notices keep working.

## [⬇ Download Android APK](https://github.com/kokozero/ad5x-control-center/releases/download/v0.7.0-ce.1/AD5X-Control-Center-Community-v0.7.0-ce.1.apk)

**v0.7.0-ce.1** · Pre-release · Android 8.0+ · [All versions](https://github.com/kokozero/ad5x-control-center/releases)

[🇪🇸 Español](README.es.md) · English · [简体中文](README.zh-CN.md)

**Español · English · 简体中文 · Français · Deutsch · Português · Italiano · 日本語 · Polski · Nederlands · 한국어**

On first use the app follows the Android language, with English as fallback. A manual selection takes priority and is saved locally.

**Give an old Android tablet a new life as a dedicated 3D printer dashboard.**

A free, open-source, local-network Android app for the Flashforge AD5X. It grew out of a personal project to reuse a Samsung Galaxy Tab A8 as a printer control panel. It does not need a computer, a cloud service, an account, a subscription or an internet connection for local monitoring. Optional release checks consult GitHub over HTTPS.

**Independent community project. Not affiliated with or endorsed by Flashforge.**

**Watch the app in action:** [▶ English overview](https://youtu.be/UGFJkInTYJ4) · [▶ Presentación en español](https://youtu.be/AQIsibElUVw)

![Community Edition dashboard with simulated data](docs/dashboard.png)

**Help us improve** in the footer opens public GitHub drafts for bugs and suggestions, contribution guidelines or the repository. Android sharing passes only the project URL. Never post credentials or private screenshots.

## What it does

- Live print progress, elapsed and remaining time, current layer and printer state, plus an estimated finish time from a recent active-print reading.
- **Several printers:** up to 12 named printers, quick switching and an overview, each with its own connection, history, workshop and alerts. Commands always go to the selected printer.
- **Creator 5 Pro, monitoring only:** temperature of each toolhead and which one is active.
- Switch between 11 languages, or use the large, read-only instrument view with progress, finish time, temperatures and material status.
- Extruder and bed temperatures, target values, and a 15-minute chart that continues collecting measurements while the foreground monitor service runs.
- IFS material slots, print speed and part-cooling fan information when reported by the printer.
- Confirmed pause, resume, cancel, idle preheating, heater shutdown, speed and part-cooling fan adjustments. Controls are restricted by printer state.
- Print history (up to 200 observed jobs) and Android notifications.
- **Workshop**: estimated material/electricity costs, spool inventory with deduction after each print, history statistics, configurable maintenance interval, editable PLA/PETG/TPU preheat presets, optional LAN camera view.
- Filament check: advisory comparison of whole-job estimated mass with recorded stock in loaded IFS slots, and a manual slicer-based per-slot check in Workshop.
- **Personalisation:** choose mint, blue or violet accents, swap the print and temperature panels, and hide chart or spool details without hiding temperatures, progress or warnings. Settings persist locally.
- **Optional update checks:** in-app release notices, default off; manual checks and explicit opening of GitHub Releases. Since 0.8.0 it can download and install the official version when you ask, or automatically if you turn that on. Never during a print.
- Local demo mode with simulated readings; it never sends printer commands.

No advertising, analytics or cloud telemetry is included. No Excel export.

## Our manifesto

- **Free:** no paid feature tiers or subscriptions.
- **Open source:** anyone can study, adapt and improve the software under GPL-3.0-only.
- **Independent:** no advertising, telemetry or mandatory commercial services. Local operation and user privacy come first.
- **Community-driven:** contributions, ideas and practical needs guide development.

**By the community, for the community.**

## 🚀 Roadmap — What's coming next

Community Edition is actively evolving. Here's what we would like to bring to future releases:

- **Version 0.7 — Multi-printer management (this release):** named printers, quick switching, separate connection settings, history and maintenance, and a combined overview.
- **Remote monitoring:** initial private VPN monitoring was reported working by the project creator on 2026-12-26 (one setup; broader validation remains pending); see [experimental VPN test guide](docs/VPN.md).
- **Next — Remote monitoring and synchronisation:** check progress and temperatures outside your home network and reconnect automatically. Explore optional authenticated, encrypted synchronisation between the home dashboard and mobile devices for observed print history, spool inventory, maintenance and material profiles, with a home device as the source of truth and no mandatory cloud service.
- **Future releases — Broader printer compatibility:** investigate modular protocol adapters for additional models and brands, supported by community contributions, documented interfaces and per-model hardware testing. Each model will expose only verified capabilities; compatibility is not guaranteed.
- **Future releases — Secure remote access:** explore self-hosted solutions, a read-only remote mode and carefully controlled remote actions, subject to safety and compatibility testing.

Local operation will remain the default. We intend to keep the project free, open source and independent of mandatory cloud services, without exposing printer ports to the Internet. Remote monitoring is not a substitute for in-person supervision.

Except for version 0.7, these are planned features, not currently available functionality or guaranteed release dates. Priorities may change based on testing and community feedback.

**Help shape the next version!** [Share your ideas, suggestions or bug reports on GitHub Issues](https://github.com/kokozero/ad5x-control-center/issues).

## Community Contributors

A community member suggested tracking print counts, filament types and colours locally. We’re exploring charts and CSV/JSON export. Configured colours alone cannot tell us how much filament a print used.

[See community ideas and how to be credited](CREDITS.md#community-contributors).

## Compatibility and status

| Item | Status |
|---|---|
| Printer | Flashforge AD5X, LAN-only mode; community-documented API |
| Other models | Monitoring only. Creator 5 Pro readings are shown per toolhead and still need testing on Android. Commands stay disabled until verified on each model |
| Android | Android 8.0+ (API 26), target/compile SDK 34 |
| Tested hardware | Project creator's Android tablet with an AD5X; camera view also confirmed by a community tester on an AD5X with stock firmware 3.1.9 |
| Interface | 11 languages; documentation in three languages |
| Camera | Optional; firmware/accessory must expose the expected local HTTP endpoint |
| Release | 0.7.0-ce.1, community pre-release |

The community edition is a separate application ID: `es.ad5x.control.community`. It can coexist with the original private edition. It starts with blank connection details and its own local data; it does not migrate the private edition's settings or history. Updates from earlier official Community Edition versions use the same application ID and signing certificate. An in-place update is intended to preserve settings and history. This version passed its build and automated Java and interface tests. The project creator reported successful mobile monitoring via a private VPN. Broader Android and firmware testing remains pending.

Other models, firmware versions and Android devices are **not guaranteed**. Report compatibility results without sharing identifiers or credentials.

## Install

1. Download the signed Community Edition APK from the repository's [**Releases** section](https://github.com/kokozero/ad5x-control-center/releases). The corresponding source is provided in the same release. Compare the APK SHA-256 with the checksum published alongside it.
2. On the AD5X enable **LAN Only** mode. Connect printer and tablet to the same trusted local Wi-Fi/network.
3. On Android allow the source app to install the APK if prompted; disable that installation permission afterward. Keep system protection enabled.
4. Open **Ajustes** (Settings) and enter your printer's own local IPv4, serial number (exactly as shown, including the SN prefix) and LAN PIN/check code. Tap **Guardar y conectar**.
5. Check the readings and chart first. Allow notifications if you want the monitor and job alerts.
6. Use **Customise** on the footer to adjust the panel. **Updates** opens optional release checks, which are off by default.

![Customised dashboard, simulated data](docs/custom-dashboard.png)

![Personalisation options, simulated data](docs/personalisation.png)

![Simulated future release notification — illustration only](docs/update-check.png)

![Large instrument view, simulated readings](docs/instruments.png)

![Workshop filament check, simulated values](docs/filament-check.png)

![Workshop cost calculator, simulated values](docs/workshop.png)

## Safety, estimates and privacy

- This is not a safety system or a substitute for attending the printer. Remain near it during heating and control actions. For an emergency use the printer's physical controls.
- Commands require an explicit confirmation, recent data, native allowlist/state validation and a fresh preflight query. They are sent at most once per request; an acknowledgment is not proof of success. Verify physical results. The app cannot atomically lock the printer against simultaneous external control.
- Stopping the monitoring service does **not** shut off heaters or stop a print. The foreground service can still be interrupted by Android, reboot, a network outage or loss of power.
- Local HTTP is not encrypted. Keep the printer and app on a trusted LAN; do not expose printer ports to the internet.
- Connection settings are stored in Android app-private preferences (the PIN is encrypted with the Android Keystore); backups are disabled. History and workshop data are local to each Android device and are not synchronised over the VPN. A newly connected device cannot see earlier print history recorded by another device. Never post screenshots or bug reports containing your SN, PIN or private network information.
- Update checks are independent of printing, require internet access, and use only GitHub public release metadata over HTTPS: automatic checks are opt-in, at most once per 24 hours while visible, with manual checks rate-limited separately. GitHub receives ordinary connection metadata such as the source IP; no printer data, credentials, history or telemetry are sent. The app does not download or install APKs. Verify releases yourself.
- Private VPN routing may work with the existing private IPv4 connection, and the project creator has reported successful monitoring using one private VPN setup; other configurations remain unverified; no new remote-control capabilities are enabled. See [VPN test guide](docs/VPN.md).
- The finish time is an estimate based on a recent firmware reading; it disappears when the print is paused, data is stale, or the remaining time is unavailable.
- Filament warnings are visual advisories, not sensor measurements or automatic pauses. Total stock cannot prove that each colour is sufficient. For multicolour jobs, enter the slicer’s planned grams for the corresponding IFS slots and compare with recorded stock; on the AD5X they are filled in when the printer reports them.
- When a print finishes, its estimated grams are deducted from each assigned spool; unclear or cancelled jobs wait for confirmation. These are estimates, not measurements, and it is not confirmed whether they include purge. Electricity cost uses your estimated average power and tariff, not metered energy. Maintenance hours are based on observed closed jobs, not an internal lifetime counter.
- Camera snapshots are optional and only requested while enabled and visible, unless you turn on "Watch with AI". That option checks the pictures on the device itself, does not store or send them, and only warns. It can be wrong: it does not replace supervision or protect against fire. Opening a camera stream in your browser is an explicit action.

## Build from source

Open this folder in Android Studio, with JDK 17, Android SDK 34 and Gradle 8.9 (Android Gradle Plugin 8.7.3). Build a debug APK using **Build APK(s)**, or run `gradle :app:assembleDebug` with that installed Gradle version. Debug signing uses your own local debug key.

A distributable release should use a separate, privately held signing certificate. Fork maintainers may disable or adapt the fixed release-check repository in UpdateChecker and the tag/asset pattern in ReleaseVersion; never reuse the official private key. See [build & release guide](docs/BUILD.md) for a direct Android SDK build, signing and tests. The repository does **not** contain signing keys, passwords, binaries of third-party tools, or personal credentials.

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
