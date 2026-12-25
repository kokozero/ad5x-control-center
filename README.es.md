# AD5X Control Center — Community Edition

Español · [🇬🇧 English](README.md)

**Una segunda vida para tu vieja tablet Android: conviértela en un panel de impresión 3D.**

Aplicación libre, gratuita y de red local para la Flashforge AD5X. Nació al reutilizar una Samsung Galaxy Tab A8. Una vez instalada no necesita ordenador, servidor en la nube, cuenta, suscripción ni conexión a Internet.

**Proyecto independiente de la comunidad. No está afiliado ni respaldado por Flashforge.**

![Panel de la edición comunitaria con datos simulados](docs/dashboard.png)

## Funciones

- Progreso, tiempo restante y transcurrido, capas, estado de impresión.
- Temperaturas reales y objetivos del extrusor y la cama, gráfica de 15 minutos que continúa mientras el servicio de monitorización en primer plano está activo.
- Datos de IFS, velocidad y ventilador de capa cuando los informa el firmware.
- Pausar, reanudar, cancelar, precalentar en reposo, apagar calentadores, ajustar velocidad y ventilador, con restricciones de estado y confirmación.
- Historial de hasta 200 trabajos observados y avisos de Android.
- **Taller**: calculadora de material y electricidad, inventario manual de bobinas, estadísticas, mantenimiento configurable, perfiles PLA/PETG/TPU editables y cámara LAN opcional.
- Demostración con datos ficticios; no emite órdenes.

Sin publicidad, analítica, telemetría en nube ni exportación a Excel.

## Compatibilidad

| Elemento | Estado |
|---|---|
| Impresora | Flashforge AD5X, modo Solo LAN |
| Android | 8.0 o posterior (API 26); SDK objetivo 34 |
| Equipo de referencia | Galaxy Tab A8 SM-X200 con Android 14 y AD5X, usado con la edición personal predecesora |
| Interfaz | Español; documentación en inglés y español |
| Cámara | Opcional, depende del accesorio y firmware |
| Versión | 0.4.0-ce.1, primera candidata comunitaria |

El identificador Android `es.ad5x.control.community` es independiente de la edición privada original. Puede coexistir con ella y empieza con sus propios ajustes e historial vacíos. La firma y el paquete son nuevos; queda comprobar la instalación real de esta edición. No garantizamos otros modelos o firmwares.

## Instalar

1. Descarga el APK firmado de la sección **Releases** del repositorio (cuando se publique). Allí se ofrecerá también el código fuente correspondiente y la suma SHA-256 para comprobar la descarga.
2. En la impresora activa **Solo LAN** y conecta la tablet a la misma red doméstica de confianza.
3. Si Android lo pide, concede temporalmente el permiso de instalar este APK a la aplicación desde la que lo abres. Retíralo después. No desactives la protección de Android.
4. Abre **Ajustes** e introduce la IPv4 privada de tu propia impresora, número de serie (SN) y PIN/check code de LAN. Pulsa **Guardar y conectar**.
5. Comprueba primero la telemetría; permite las notificaciones para recibir avisos.

![Calculadora de costes del Taller con valores simulados](docs/workshop.png)

## Uso responsable

- El panel no sustituye la supervisión presencial ni es un sistema de seguridad. Permanece junto a la impresora al calentar o enviar órdenes. En emergencia utiliza sus controles físicos.
- Se exige confirmación individual, datos recientes, validación nativa del estado y una nueva consulta antes de enviar. No se repite automáticamente una orden; verifica el resultado en la impresora. Las consultas y las órdenes no son atómicas si hay otros controladores.
- Detener el monitor **no** apaga los calentadores ni cancela impresiones. Android, la red, una desconexión o un reinicio pueden interrumpir el servicio.
- La API local usa HTTP sin cifrado. No abras los puertos de la impresora a Internet. Las credenciales se guardan en preferencias privadas de Android, sin cifrado adicional; las copias de seguridad están deshabilitadas.
- El inventario es manual, los gramos del firmware pueden estar incompletos (sobre todo en multicolor); el coste eléctrico se estima con tu potencia y tarifa, no con un medidor.
- El mantenimiento suma la duración de trabajos cerrados observados, no el contador interno de la impresora. Intervalo inicial de 1000 h, editable. Sigue también las indicaciones del manual de tu equipo.
- La cámara se activa a petición y no se consulta mientras la vista está oculta. La disponibilidad depende del firmware y del accesorio.

## Compilar y colaborar

Abre el proyecto en Android Studio con JDK 17, SDK 34, Gradle 8.9 y Android Gradle Plugin 8.7.3. Compila un APK debug con tu propia clave de desarrollo. Las versiones públicas deben firmarse por separado; **no hay claves privadas en el repositorio**.

- [Compilación, firma y pruebas](docs/BUILD.md) (inglés).
- [Notas de API local](docs/API.md) (inglés).
- [Cómo colaborar](CONTRIBUTING.md) (bilingüe).
- [Política de seguridad](SECURITY.md) (bilingüe).
- [Cambios de versión](CHANGELOG.md).

## Licencia

[GNU General Public License v3 solamente (GPL-3.0-only)](LICENSE). Puedes usar, estudiar, modificar y redistribuir el software según la licencia. Las versiones cubiertas que distribuyas deben respetar las obligaciones de licencia y código fuente correspondiente. El uso comercial está permitido; este proyecto pretende ofrecer descargas gratuitas. Software sin garantía.

Los nombres de productos identifican equipos compatibles y no implican respaldo del fabricante. No se incluye firmware ni recursos propietarios de Flashforge.

Proyecto impulsado por [@KokoZero](https://github.com/KokoZero) y desarrollado con ayuda de ChatGPT. [Créditos](CREDITS.md).
