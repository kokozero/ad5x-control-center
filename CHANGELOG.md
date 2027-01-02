# Changelog

## 0.8.0-beta.1 — open beta

- Workshop → Spools: when a print finishes, its grams are deducted from the spool assigned to each IFS slot, once per job, also if it ended with the panel closed. The last deduction can be undone.
- AD5X: reads the grams per colour of the running job from the printer (read-only `POST /gcodeList`, once per job) and fills the empty fields of Workshop → Filament. Based on unofficial community documentation; not yet verified on a real printer.
- Without those grams: the amounts typed in Filament if they match the printer's total, or the total when only one slot is loaded and used.
- Nothing is guessed: if the spool, slot or amounts are unclear, or the print was cancelled or not confirmed, a deduction waits for your confirmation. Stock never goes below zero and a shortage is shown.
- Jobs recorded by earlier versions are not deducted. The demo never changes the inventory.
- It is not known whether the printer's grams include purged filament.
- VPN only (Settings, off by default): for a phone away from home. Nothing is sent to the printer unless a VPN with a specific route to it is up, so its serial number and PIN never reach another network. This mode can view data and pause the print, with confirmation; every other command is blocked. Needs a VPN app such as Tailscale and a router for the printer at home; none is bundled.
- Watch with AI (Workshop → Camera, off by default, experimental): the PrintGuard Light model checks the camera on this device every 10 seconds, after the first 5 minutes, and warns after three detections in a row. Warnings only: it never pauses or cancels. Needs the device on its charger. Adds LiteRT 1.4.2 and the model, so the APK grows to about 13 MB, and only ARM devices are supported.
- Also warn my phone (Workshop → Camera, off by default): the tablet answers signed questions about the AI watch on port 18899, and a phone with the tablet's IP in Settings shows the same warning. It also warns when the tablet stops answering or watching. No pictures, no commands, and the serial number and PIN are not sent. Tested with two copies on one tablet, not yet between two devices over a VPN.
- Update now and automatic installation (Updates, off by default): downloads the official APK from GitHub, checks its published SHA-256 and lets Android check the signature. Unattended installation only on Wi-Fi and never during a print. Android may ask for confirmation. Monitoring resumes by itself after updating, but the dashboard has to be opened again.
- Betas are only offered to devices that already run a beta. Android versionCode 16.
- Checked on a real AD5X: connection, a complete short print, its history and the warning for a camera without picture. Not yet checked there: filament deduction and pausing in this version.
- The AI was tested with drawn pictures and a simulated printer only, not yet with a real camera or a real failure. VPN only was tested with the VPN off; the connected case is not yet verified in this version.
- scripts/test-device.sh runs the Java tests on a tablet over USB from Windows.

## 0.7.0-ce.1 — community pre-release

- New name: Nexo Print Control. Same application ID, storage and signing certificate, so it updates in place.
- Several printers: up to 12 named printers with separate connection, history, workshop and alerts, and a combined overview. Suggested by MonkeySausage.
- Creator 5 Pro: read-only toolhead temperatures and active toolhead, based on work by @pault1127-boop. Not yet tested on Android with a real printer.
- Camera: also tries the /webcam/ and MJPEG routes on port 8080, with clearer diagnostics. Fixes the camera that MonkeySausage reported as not detected.
- Printer commands are only enabled on a printer that identifies itself as an AD5X. Every other or unidentified model is monitoring-only.
- PINs are encrypted with the Android Keystore, including those saved by earlier versions, and are no longer sent to the settings page. Leave the PIN blank when editing a printer to keep it.
- Serial numbers are converted to capital letters when a printer is added, and can be corrected while that printer has no history or workshop data.
- Pause and resume are confirmed for up to two minutes instead of 25 seconds, so a slow printer no longer shows a false error. Other orders can be sent after 25 seconds.
- One damaged entry no longer hides the other saved printers.
- GitHub Actions workflow for all tests, and a Windows build script. Android versionCode 15.

## 0.6.1-ce.1

- Added French, German, Portuguese, Italian, Japanese, Polish, Dutch and Korean to the three existing interface languages.
- Android language detection, saved manual override and offline translations for monitoring alerts.
- Translation reviews welcome. See [translation notes](docs/LANGUAGES.md).

## 0.6.0-ce.3

- 简体中文 · Simplified Chinese dashboard, alerts and community drafts. Persistent three-language selector.

## 0.6.0-ce.2

- Help us improve / Ayúdanos a mejorar: voluntary ES/EN GitHub feedback, contributor guide, repository and Android link sharing.

## 0.6.0-ce.1 — community release candidate

- Persistent dashboard customisation: mint, blue and violet accents, reversible two-column layout, optional graph and IFS spool details; essential readings and advisories remain visible. Manual screen brightness is untouched.
- Optional in-app GitHub release checks (off by default), daily foreground limit and manual checks; validates numeric CE tags and uploaded matching APK names, never installs or downloads APKs automatically.
- Bilingual UI and README manifesto, links to both promotional videos, multi-printer/multi-brand roadmap, planned device synchronisation and experimental VPN test guide. No new remote-control features or device compatibility claims.
- Same app ID and official release certificate. Automated Java/JS and simulated browser tests passed; the project creator reported successful mobile monitoring via Tailscale on 2026-12-26. Broader device and firmware testing and live public-release checks remain pending. History and workshop data are per-device and not yet synchronised.

## 0.5.0-ce.1 — community release candidate

- Persistent Spanish/English interface selector, including monitor and job notifications.
- Persistent large instrument view without exposed print controls.
- Estimated finish time based on fresh active-print readings; hidden while paused or unavailable.
- Visual filament-stock advisory, plus a manual per-IFS-slot planned grams check in Workshop. No automatic pause, deduction or sensor measurement.
- Compact dashboard layout, localisation and instrument tests; refreshed documentation.
- Same official Community Edition package and signing certificate; physical update and firmware validation remain pending.

## 0.4.0-ce.1 — 2026-12-25 (initial community release candidate)

- Separate Android application ID and release signature, with blank connection settings.
- GPL-3.0-only license and in-app license notice.
- English/Spanish documentation, interoperability notes, build scripts and tests.
- Retains the private predecessor's offline dashboard, foreground temperature chart, print controls, job history and alerts.
- Retains Workshop cost calculator, manual spool inventory, statistics, configurable maintenance, profiles and optional camera.
- Source packaging excludes all private signing material and personal configuration.

### Known limits

- Physical installation of this new package and its new signing certificate still needs validation. New speed/fan commands and optional camera depend on firmware and were not independently tested on physical hardware in the build workspace.
- UI is currently Spanish. Firmware-reported mass is an estimate; inventory is manual, maintenance is approximate and electricity cost is calculated from entered assumptions.
- No cloud, no Excel export and no unattended printing or arbitrary G-code.
