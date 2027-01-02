# Local printer protocol notes

These notes describe how this app uses a community-documented protocol, not an official manufacturer API guarantee. The code only talks to the IPv4 private address explicitly configured by the user. Examples use placeholders; don't share real credentials.

## Transport

- HTTP, port 8898, no redirects and no proxy, bounded response length and timeouts.
- `POST /detail` with JSON containing `serialNumber` and `checkCode`.
- `POST /gcodeList` with the same fields, AD5X only, once per observed job (up to three tries if the connection fails) and limited to 2 MB. Read-only.
- `POST /control` with the same fields plus `payload`. Only a fixed set of commands is constructed by `ControlPolicy`; the UI cannot send arbitrary commands.
- The parser expects `code: 0` and a `detail` object for telemetry. Unknown fields/states and missing data are not invented.

All endpoints use unencrypted HTTP. Do not forward them to the Internet. On public or shared Wi-Fi, do not send printer credentials.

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

## Grams per colour

`/gcodeList` is described only by unofficial community notes for AD5X firmware 1.1.7 and 1.2.1. The app looks up the running `printFileName` in `gcodeListDetail` and keeps `toolId`, `filamentWeight`, `slotId`, `materialName` and `materialColor` of each entry in `gcodeToolDatas`. Malformed data, or different files with the same name, are discarded. The sum must match `totalFilamentWeight` and `estimatedRightWeight` within 0.5 g or 2%.

`toolId` + 1 is the slicer colour, not the physical slot, and `slotId` is often 0. The slot comes from `slotId`, else from the only `currentSlot` seen during a single-colour job, else from a unique material and colour match in `slotInfos`. Otherwise the user is asked. Whether the weights include purge is not documented.

## Guarded command families

- `jobCtl_cmd` — only pause/continue/cancel for an identified, compatible active job.
- `temperatureCtl_cmd` — idle preset heating or explicit safe-state heater shutdown.
- `printerCtl_cmd` — individual speed (50–150%) or part-cooling fan (0–100%) adjustment during a compatible printing state.

The app never starts a print, uploads G-code, sends arbitrary G-code, homes/moves axes or modifies firmware. Each request is displayed and confirmed, then native code checks state and polls again before sending once. Readback must match to show confirmation. In an ambiguous state or unsupported firmware, stop and use the printer's physical controls. Physical safety remains the user's responsibility.

## Optional camera

While the camera tab is visible and enabled, the app requests one frame at a time from `http://<configured-private-ip>:8080`, trying `/?action=snapshot`, `/webcam/?action=snapshot`, `/?action=stream` and `/webcam/?action=stream`. It accepts a bounded JPEG or the first MJPEG frame, follows no redirects and sends no printer credentials. If available, users can explicitly open the local stream in their browser. This feature is not universally supported.

With "Watch with AI" enabled, the background service also requests one frame every 10 seconds while a job is printing. The view and the watch take turns, because some cameras accept a single connection.

## Tablet to phone link

Off by default. `GET /watch/<nonce>/<mac>` on TCP 18899, IPv4, private and 100.64.0.0/10 peers only. The key is SHA-256 of a fixed label, the serial number and the PIN; `mac` is HMAC-SHA256 of `q`+nonce, and the answer carries `X-Nexo-Mac` over `r`+nonce+body. The body has only the watch status, risk and an alert name. Anyone who can capture this traffic could try PINs offline; the printer's own API already sends the PIN unencrypted on the same network.

## References

- Community protocol notes: https://github.com/Parallel-7/flashforge-api-docs/wiki/HTTP-REST-API
- AD5X community documentation: https://github.com/Parallel-7/flashforge-api-docs/wiki/AD5X
- Android foreground services: https://developer.android.com/about/versions/14/changes/fgs-types-required

These references are for interoperability research; the project does not bundle the upstream documentation or vendor software.
