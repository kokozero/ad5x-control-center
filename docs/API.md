# Local printer protocol notes

These notes describe how this app uses a community-documented protocol, not an official manufacturer API guarantee. The code only talks to the IPv4 private address explicitly configured by the user. Examples use placeholders; don't share real credentials.

## Transport

- HTTP, port 8898, no redirects and no proxy, bounded response length and timeouts.
- `POST /detail` with JSON containing `serialNumber` and `checkCode`.
- `POST /control` with the same fields plus `payload`. Only a fixed set of commands is constructed by `ControlPolicy`; the UI cannot send arbitrary commands.
- The parser expects `code: 0` and a `detail` object for telemetry. Unknown fields/states and missing data are not invented.

Both endpoints use unencrypted HTTP. Do not forward them to the Internet. On public or shared Wi-Fi, do not send printer credentials.

## Data

The foreground monitor queries every ~3 seconds after success, ~5 seconds after failure. The UI reads a snapshot from the service. It does not initiate network polling itself. Key fields include:

| Field | Interpretation |
|---|---|
| status, printFileName | Reported state and active job |
| printProgress | Fraction (0–1) |
| printDuration, estimatedTime | Reported elapsed and remaining seconds |
| printLayer, targetPrintLayer | Current and target layer |
| rightTemp, rightTargetTemp | Extruder actual and target |
| platTemp, platTargetTemp | Bed actual and target |
| coolingFanSpeed, printSpeedAdjust | Reported percentage values |
| matlStationInfo | IFS slot information if present |
| estimatedRightWeight | Firmware-reported weight estimate, not a sensor measurement |
| errorCode | Error indication when available |
| pid | Model identifier as hexadecimal text. Commands are only enabled for 0x26 (AD5X); without it, for the AD5X model name or an IFS block |
| nozzleCnt, nozzleTemps, nozzleTargetTemps | Per-toolhead readings on multi-toolhead models |

Data fields or semantics may vary by firmware. The implementation uses bounded numeric checks and does not infer a successful job from loss of communication.

## Guarded command families

- `jobCtl_cmd` — only pause/continue/cancel for an identified, compatible active job.
- `temperatureCtl_cmd` — idle preset heating or explicit safe-state heater shutdown.
- `printerCtl_cmd` — individual speed (50–150%) or part-cooling fan (0–100%) adjustment during a compatible printing state.

The app never starts a print, uploads G-code, sends arbitrary G-code, homes/moves axes or modifies firmware. Each request is displayed and confirmed, then native code checks state and polls again before sending once. Readback must match to show confirmation. In an ambiguous state or unsupported firmware, stop and use the printer's physical controls. Physical safety remains the user's responsibility.

## Optional camera

While the camera tab is visible and enabled, the app requests one frame at a time from `http://<configured-private-ip>:8080`, trying `/?action=snapshot`, `/webcam/?action=snapshot`, `/?action=stream` and `/webcam/?action=stream`. It accepts a bounded JPEG or the first MJPEG frame, follows no redirects and sends no printer credentials. If available, users can explicitly open the local stream in their browser. This feature is not universally supported.

## References

- Community protocol notes: https://github.com/Parallel-7/flashforge-api-docs/wiki/HTTP-REST-API
- AD5X community documentation: https://github.com/Parallel-7/flashforge-api-docs/wiki/AD5X
- Android foreground services: https://developer.android.com/about/versions/14/changes/fgs-types-required

These references are for interoperability research; the project does not bundle the upstream documentation or vendor software.
