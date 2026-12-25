# Experimental private VPN compatibility / Compatibilidad experimental con VPN privada

**Status / Estado:** initial mobile monitoring reported working by the project creator on 2026-12-26 using Tailscale; broader testing is pending / monitorización móvil inicial confirmada por el creador el 26/12/2026 con Tailscale; quedan pendientes otras configuraciones.

## Español

La aplicación sigue siendo un panel de red local. Usa una IPv4 privada y el API local de la AD5X en modo Solo LAN. No hay un modo remoto oficial en la versión 0.6 ni un nuevo método de autenticación o de envío de órdenes.

Para una prueba de viabilidad, mantén la impresora supervisada, configura una VPN privada en un equipo o router de casa que ofrezca una ruta únicamente hacia la impresora y autoriza solo tus propios dispositivos. No abras puertos de la impresora a Internet. No es necesario instalar nada en su firmware. En el móvil Android, conecta la VPN desde otra red y usa la misma IP privada en el panel. Comprueba únicamente lecturas, la fecha de la última muestra, pérdida de conexión y reconexión. Desactiva la VPN y verifica que se indica la falta de conexión; no envíes comandos remotos ni confíes en la app como sistema de seguridad.

La API HTTP de la impresora no está cifrada en el tramo de LAN después de la VPN. Las prestaciones dependen de la ruta, permisos, dispositivo, firmware y proveedor de VPN escogido. El servicio local y sus alertas pueden interrumpirse. La supervisión presencial sigue siendo necesaria. La primera prueba de monitorización desde el móvil ha funcionado. El historial y Taller son locales a cada dispositivo: la VPN no los sincroniza. Las pruebas en otros equipos y redes siguen pendientes; comparte resultados sin revelar IP, SN, PIN ni credenciales.

## English

The app remains a local-network dashboard. It uses a private IPv4 address and the AD5X local API in LAN Only mode. CE 0.6 does not provide an official remote mode, new authentication or new command capabilities.

For feasibility testing, keep the printer physically supervised, configure a private VPN on an always-available home gateway or router with a route restricted to the printer, and allow only your own authorised devices. Never expose printer ports to the Internet or modify its firmware. Connect an Android phone via the VPN from a different network and use the printer's existing private IP. Test readings, sample freshness, connection loss and recovery only. Disconnect the VPN and verify that the UI reports loss of connection. Do not send remote commands or rely on this app as a safety system.

The printer's HTTP API remains unencrypted on the LAN segment beyond the VPN gateway. Performance depends on routing, permissions, device, firmware and the chosen VPN provider. Local monitoring and alerts may be interrupted. In-person supervision remains necessary. Initial monitoring from the phone worked in one setup. History and Workshop data remain per device; the VPN does not synchronise them. Further end-to-end testing is pending; share results without private IPs, serials, PINs or credentials.
