# Nexo Print Control — Community Edition

Antes AD5X Control Center. Es la misma app con la misma firma: se instala encima de tu versión actual. El archivo APK conserva el nombre anterior para que sigan funcionando los avisos de actualización.

## [⬇ Descargar APK para Android](https://github.com/kokozero/ad5x-control-center/releases/download/v0.7.0-ce.1/AD5X-Control-Center-Community-v0.7.0-ce.1.apk)

**v0.7.0-ce.1** · Versión preliminar · Android 8.0+ · [Todas las versiones](https://github.com/kokozero/ad5x-control-center/releases)

Español · [🇬🇧 English](README.md) · [简体中文](README.zh-CN.md)

**Español · English · 简体中文 · Français · Deutsch · Português · Italiano · 日本語 · Polski · Nederlands · 한국어**

Al iniciar sin preferencias, la app usa el idioma de Android o el inglés si no está disponible. Tu selección manual tiene prioridad y se guarda en el dispositivo.

**Una segunda vida para tu vieja tablet Android: conviértela en un panel de impresión 3D.**

Aplicación libre, gratuita y de red local para la Flashforge AD5X. Nació al reutilizar una Samsung Galaxy Tab A8. Para monitorizar en local no necesita ordenador, servidor en la nube, cuenta, suscripción ni conexión a Internet. La consulta opcional de versiones utiliza GitHub por HTTPS.

**Proyecto independiente de la comunidad. No está afiliado ni respaldado por Flashforge.**

**Descubre la app en funcionamiento:** [▶ Presentación en español](https://youtu.be/AQIsibElUVw) · [▶ English overview](https://youtu.be/UGFJkInTYJ4)

![Panel de la edición comunitaria con datos simulados](docs/dashboard.png)

**Ayúdanos a mejorar**, al pie del panel, abre borradores para comunicar errores y sugerencias públicas en GitHub, la guía de colaboración o el repositorio. Al compartir solo se incluye el enlace del proyecto. Evita publicar credenciales o capturas privadas.

## Funciones

- Progreso, tiempo restante y transcurrido, capas, estado de impresión y hora estimada de finalización a partir de una lectura reciente.
- **Varias impresoras:** hasta 12 con nombre propio, cambio rápido y vista conjunta, cada una con su conexión, historial, taller y avisos. Las órdenes se envían siempre a la impresora seleccionada.
- **Creator 5 Pro, solo monitorización:** temperatura de cada cabezal y cuál está activo.
- Selector de 11 idiomas y vista grande de solo lectura con progreso, hora de finalización, temperaturas y estado del filamento.
- Temperaturas reales y objetivos del extrusor y la cama, gráfica de 15 minutos que continúa mientras el servicio de monitorización en primer plano está activo.
- Datos de IFS, velocidad y ventilador de capa cuando los informa el firmware.
- Pausar, reanudar, cancelar, precalentar en reposo, apagar calentadores, ajustar velocidad y ventilador, con restricciones de estado y confirmación.
- Historial de hasta 200 trabajos observados y avisos de Android.
- **Taller**: calculadora de material y electricidad, inventario de bobinas con descuento al terminar cada impresión, estadísticas, mantenimiento configurable, perfiles PLA/PETG/TPU editables y cámara LAN opcional.
- Comprobación de filamento: contraste orientativo del peso estimado del trabajo completo con el inventario registrado en las ranuras IFS cargadas, y comprobación manual por ranura con los gramos del laminador.
- **Personalización:** acentos menta, azul o violeta, intercambio de las columnas y vista más despejada al ocultar detalles de gráfica o bobinas sin perder temperaturas, progreso ni avisos. Ajustes locales persistentes.
- **Actualizaciones opcionales:** aviso de nuevas versiones dentro de la app, desactivado por defecto; consulta manual y acceso explícito a GitHub Releases. Desde la 0.8.0 puede descargar e instalar la versión oficial si lo pides, o de forma automática si lo activas. Nunca durante una impresión.
- Demostración con datos ficticios; no emite órdenes.

Sin publicidad, analítica, telemetría en nube ni exportación a Excel.

## Nuestro manifiesto

- **Gratuito:** sin funciones de pago ni suscripciones.
- **Código abierto:** cualquiera puede estudiar, adaptar y mejorar el software bajo GPL-3.0-only.
- **Independiente:** sin publicidad, telemetría ni dependencias comerciales obligatorias. Priorizamos el funcionamiento local y la privacidad.
- **Comunitario:** las aportaciones, ideas y necesidades reales de los usuarios guían el desarrollo.

**De la comunidad, para la comunidad.**

## 🚀 Hoja de ruta — Próximas novedades

La edición comunitaria sigue evolucionando. Esto es lo que nos gustaría incorporar en próximas versiones:

- **Versión 0.7 — Gestión de múltiples impresoras (esta versión):** nombres, cambio rápido, conexiones, historial y mantenimiento independientes, y vista conjunta.
- **Monitorización remota:** el creador confirmó el 26/12/2026 que la monitorización funciona mediante VPN privada en su configuración; quedan por validar otros equipos y redes; consulta la [guía de pruebas experimentales](docs/VPN.md).
- **Próximamente — Monitorización remota y sincronización:** consultar el progreso y las temperaturas fuera de casa y reconectar automáticamente. Estudiar sincronización opcional autenticada y cifrada entre el panel doméstico y los dispositivos móviles del historial observado, inventario de bobinas, mantenimiento y perfiles de materiales, con un dispositivo doméstico como fuente principal de datos y sin nube obligatoria.
- **Versiones posteriores — Más modelos y marcas:** estudiar adaptadores de protocolo modulares para incorporar otras impresoras con aportaciones de la comunidad, interfaces documentadas y pruebas reales por modelo. Solo se habilitarán funciones verificadas; no se garantiza la compatibilidad.
- **Versiones posteriores — Acceso remoto seguro:** estudiar soluciones autogestionadas, un modo remoto de solo lectura y acciones remotas con controles estrictos, sujetas a pruebas de seguridad y compatibilidad.

El funcionamiento local seguirá siendo la opción predeterminada. Queremos mantener el proyecto gratuito, de código abierto e independiente de servicios en la nube obligatorios, sin exponer los puertos de la impresora a Internet. La monitorización remota no sustituye la supervisión presencial.

Salvo la versión 0.7, son funciones previstas, todavía no disponibles, y no tienen fechas de lanzamiento garantizadas. Las prioridades podrán cambiar según las pruebas y las sugerencias de la comunidad.

**¡Ayúdanos a dar forma a la próxima versión!** [Comparte tus ideas, sugerencias o problemas en GitHub Issues](https://github.com/kokozero/ad5x-control-center/issues).

## Colaboradores de la comunidad

Un miembro de la comunidad propuso registrar en el dispositivo el número de impresiones, los materiales y los colores. Estudiaremos añadir gráficas y exportación a CSV y JSON. Los colores configurados por sí solos no indican cuánto filamento se ha consumido.

[Consulta las aportaciones y cómo aparecer en los créditos](CREDITS.md#community-contributors).

## Compatibilidad

| Elemento | Estado |
|---|---|
| Impresora | Flashforge AD5X, modo Solo LAN |
| Otros modelos | Solo monitorización. La Creator 5 Pro muestra las lecturas de cada cabezal y falta probarla en Android. Las órdenes siguen desactivadas hasta verificarlas en cada modelo |
| Android | 8.0 o posterior (API 26); SDK objetivo 34 |
| Equipo de referencia | Tablet Android del creador con una AD5X; la cámara también la ha confirmado una persona de la comunidad en una AD5X con firmware original 3.1.9 |
| Interfaz | 11 idiomas con documentación en tres idiomas |
| Cámara | Opcional, depende del accesorio y firmware |
| Versión | 0.7.0-ce.1, versión preliminar comunitaria |

El identificador Android `es.ad5x.control.community` es independiente de la edición privada original. Puede coexistir con ella y empieza con sus propios ajustes e historial vacíos. La actualización desde ediciones comunitarias oficiales anteriores conserva su identificador y certificado de firma; se pretende conservar ajustes e historial instalando sobre la anterior. Esta versión supera la compilación y las pruebas automáticas de Java y de la interfaz. El creador ha confirmado la monitorización móvil mediante VPN privada en su configuración. Quedan pendientes pruebas con más dispositivos Android y firmwares. No garantizamos otros modelos o firmwares.

## Instalar

1. Descarga el APK firmado de la sección [**Releases** del repositorio](https://github.com/kokozero/ad5x-control-center/releases). Allí se ofrecerá también el código fuente correspondiente y la suma SHA-256 para comprobar la descarga.
2. En la impresora activa **Solo LAN** y conecta la tablet a la misma red doméstica de confianza.
3. Si Android lo pide, concede temporalmente el permiso de instalar este APK a la aplicación desde la que lo abres. Retíralo después. No desactives la protección de Android.
4. Abre **Ajustes** e introduce la IPv4 privada de tu propia impresora, número de serie (tal como aparece, con el prefijo SN incluido) y PIN/check code de LAN. Pulsa **Guardar y conectar**.
5. Comprueba primero la telemetría; permite las notificaciones para recibir avisos.
6. Pulsa **Personalizar** en el pie del panel para adaptarlo. En **Actualizaciones** puedes consultar versiones; los avisos automáticos están desactivados por defecto.

![Panel personalizado con lecturas simuladas](docs/custom-dashboard.png)

![Opciones de personalización con datos simulados](docs/personalisation.png)

![Aviso simulado de una versión futura, solo ilustrativo](docs/update-check.png)

![Vista grande con lecturas simuladas](docs/instruments.png)

![Comprobación de filamento con valores simulados](docs/filament-check.png)

![Calculadora de costes del Taller con valores simulados](docs/workshop.png)

## Uso responsable

- El panel no sustituye la supervisión presencial ni es un sistema de seguridad. Permanece junto a la impresora al calentar o enviar órdenes. En emergencia utiliza sus controles físicos.
- Se exige confirmación individual, datos recientes, validación nativa del estado y una nueva consulta antes de enviar. No se repite automáticamente una orden; verifica el resultado en la impresora. Las consultas y las órdenes no son atómicas si hay otros controladores.
- Detener el monitor **no** apaga los calentadores ni cancela impresiones. Android, la red, una desconexión o un reinicio pueden interrumpir el servicio.
- La API local usa HTTP sin cifrado. No abras los puertos de la impresora a Internet. Las credenciales se guardan en preferencias privadas de Android y el PIN se cifra con el almacén de claves de Android; las copias de seguridad están deshabilitadas. El historial y los datos del Taller pertenecen a cada dispositivo y no se sincronizan mediante la VPN; un móvil recién conectado no muestra trabajos anteriores registrados por otra tablet.
- La consulta opcional de versiones es independiente de la impresión, requiere Internet y usa solo metadatos públicos de GitHub por HTTPS. La consulta automática está desactivada por defecto y se realiza como máximo una vez cada 24 horas con el panel visible; la consulta manual tiene otro límite. GitHub recibe metadatos ordinarios de conexión como la IP de origen; no recibe datos de la impresora, credenciales, historial ni telemetría. La app no descarga ni instala APK; comprueba personalmente las publicaciones.
- Una VPN privada podría permitir usar la IPv4 privada existente, y el creador ha confirmado la monitorización en su configuración. No se garantiza el funcionamiento con otras VPN ni se habilitan nuevas órdenes remotas; con «Solo por VPN» únicamente se puede pausar. [Guía experimental de VPN](docs/VPN.md).
- La hora de finalización es orientativa; se oculta ante una pausa, datos antiguos o ausencia de tiempo restante.
- Los avisos de filamento son visuales, no mediciones de sensores ni pausas automáticas. Un stock total suficiente no garantiza que sobre material de cada color. Introduce los gramos previstos del laminador por ranura IFS para compararlos con el inventario; en la AD5X se rellenan solos si la impresora los da.
- Al terminar una impresión se descuentan los gramos estimados de cada bobina asignada; si hay dudas o se cancela, se pide confirmación. No son una medición y no está confirmado si incluyen la purga; el coste eléctrico se estima con tu potencia y tarifa, no con un medidor.
- El mantenimiento suma la duración de trabajos cerrados observados, no el contador interno de la impresora. Intervalo inicial de 1000 h, editable. Sigue también las indicaciones del manual de tu equipo.
- La cámara se activa a petición y no se consulta mientras la vista está oculta, salvo si activas «Vigilar con IA». Esa opción analiza las imágenes en el propio dispositivo, no las guarda ni las envía, y solo avisa. Puede fallar: no sustituye la supervisión ni protege contra incendios. La disponibilidad depende del firmware y del accesorio.

## Compilar y colaborar

Abre el proyecto en Android Studio con JDK 17, SDK 34, Gradle 8.9 y Android Gradle Plugin 8.7.3. Compila un APK debug con tu propia clave de desarrollo. Las versiones públicas deben firmarse por separado; **no hay claves privadas en el repositorio**. Los forks pueden desactivar o adaptar el repositorio de versiones en UpdateChecker y el patrón de nombres en ReleaseVersion; nunca deben emplear la clave privada oficial.

- [Compilación, firma y pruebas](docs/BUILD.md) (inglés).
- [Notas de API local](docs/API.md) (inglés).
- [Cómo colaborar](CONTRIBUTING.md) (bilingüe).
- [Política de seguridad](SECURITY.md) (bilingüe).
- [Cambios de versión](CHANGELOG.md).

## Licencia

[GNU General Public License v3 solamente (GPL-3.0-only)](LICENSE). Puedes usar, estudiar, modificar y redistribuir el software según la licencia. Las versiones cubiertas que distribuyas deben respetar las obligaciones de licencia y código fuente correspondiente. El uso comercial está permitido; este proyecto pretende ofrecer descargas gratuitas. Software sin garantía.

Los nombres de productos identifican equipos compatibles y no implican respaldo del fabricante. No se incluye firmware ni recursos propietarios de Flashforge.

Proyecto impulsado por [@KokoZero](https://github.com/KokoZero) y desarrollado con ayuda de ChatGPT. [Créditos](CREDITS.md).
