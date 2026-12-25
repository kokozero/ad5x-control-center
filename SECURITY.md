# Security / Seguridad

## Reporting / Avisos

If the repository supports GitHub private vulnerability reporting, use its **Security → Report a vulnerability** option. Otherwise open an issue with only a request for private contact, not exploit details, credentials or a network dump.

Si el repositorio tiene habilitado el reporte privado de vulnerabilidades de GitHub, utiliza **Security → Report a vulnerability**. Si no, abre una incidencia solicitando contacto privado sin revelar el fallo, credenciales ni datos de red.

Do not publish your printer SN/PIN, IP layout, saved preferences, release keys, or device-specific screenshots. Never include a live device dump. For reports, describe the app version, device model, Android and firmware versions, behavior and reproduction steps using simulated identifiers.

## Boundaries / Límites

- Current release candidate: 0.6.0-ce.1; experimental community build. No guarantee of security support or response times.
- LAN HTTP is unencrypted by design of the printer protocol. Keep it private and trusted; do not expose printer ports.
- Commands can affect physical hardware. Never rely on this app as an emergency stop or safety monitor.
- APKs from untrusted sources may differ from the community release. Verify the SHA-256 and signing certificate.
- Private signing keys are stored separately and must never be committed or shared in an issue.

- Optional updates use a fixed HTTPS-only GitHub release metadata endpoint, disabled by default; no printer identifiers or credentials are included. No automatic downloads or installation. Treat third-party forks and APK files as untrusted until verified.
