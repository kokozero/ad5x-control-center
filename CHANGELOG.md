# Changelog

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
