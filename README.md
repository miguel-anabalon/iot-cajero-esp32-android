# Sistema IoT de Cierre de Emergencia para Cajeros

Proyecto de la asignatura Aplicaciones Móviles para IoT (TI3V42).
Aplicación Android en Kotlin + ESP32 (simulado en Wokwi) + Firebase Realtime Database.

## Integrantes
- Miguel Anabalón
- Valentina Ortiz

## Docente
Miguel Ángel López Jerez

## Estructura del repositorio
- `App1_Firebase/`: aplicación Android en Kotlin (Android Studio).
- `esp32_wokwi/`: código y diagrama del prototipo ESP32 para Wokwi.
- `.gitignore`: excluye archivos locales y credenciales.

## Funcionalidades
- Login y registro por RUT con contraseña almacenada como hash SHA-256.
- Control por cargo: Administrador, Operador y Cajero pueden armar/desarmar; Vendedor y Bodeguero solo consultan.
- Armado/desarmado del sistema desde la app escribiendo en `Circuito/Control`.
- Historial en tiempo real (`Acciones`) y estadísticas.
- ESP32: detección de movimiento por PIR (confirmación 250 ms), alarma con zumbador y LED, cierre de puerta con servo a 90°, control de ventilador y humidificador por temperatura/humedad.
- Cola de hasta 20 eventos sin Wi-Fi y recuperación de estado con `Preferences.h`.

## Configuración
1. Firebase Realtime Database con nodos `Usuario`, `Circuito/Control`, `Acciones`, `Ambiente`.
2. Descargar `google-services.json` desde la consola del proyecto Firebase propio (Configuración del proyecto > Tus apps > Android) y colocarlo en `App1_Firebase/app/`. El archivo es necesario para compilar localmente y queda excluido del repositorio mediante `.gitignore`.
3. En `esp32_wokwi/`, configurar SSID, contraseña y URL de Firebase.
4. Abrir el [proyecto de Wokwi](https://wokwi.com/projects/483116237475953665) o importar `sketch.ino`, `diagram.json` y `libraries.txt`. Simular con gateway IoT y ejecutar la app en un teléfono Android real.
5. Abrir `App1_Firebase/` en Android Studio, sincronizar Gradle y compilar la APK con la configuración local.

## Firmware EVA3 (19-12-2026)
- Confirmación PIR: 250 ms; gracia inicial: 5 s.
- Consulta de control: 3 s; ambiente: 5 s; envío de eventos pendientes: intervalo mínimo de 1 s; reconexión Wi-Fi: 10 s.
- Las tareas de red se alternan por turnos en el bucle principal; esto reduce la acumulación de operaciones HTTP, pero no garantiza latencia fija ni elimina esperas de red.
- Fecha y hora: NTP con UTC-3 fijo para la demostración de diciembre en Chile, sin ajuste automático estacional.
- Comandos seriales: `ACTIVAR`, `DESACTIVAR`, `ESTADO`, `AYUDA`.
- En la prueba A11 se confirmaron la desactivación (00:04:23) y la activación (00:04:37) en Wokwi y el segundo teléfono. El último evento de desactivación (00:04:51) no se confirmó en el historial del segundo equipo durante la grabación.

## Video de funcionamiento
[Video en YouTube](https://youtu.be/tmSuCouYhRI)

## Seguridad
- C4: `google-services.json` fue retirado del árbol de la rama `main` y se excluye de futuras incorporaciones mediante `.gitignore`. Los commits anteriores se conservan; la eliminación del árbol actual no borra copias históricas.
- No publicar contraseñas, tokens de acceso ni claves privadas. `google-services.json` contiene configuración del cliente Firebase, no debe utilizarse como mecanismo de control de acceso.
- Prototipo académico: el firmware usa `setInsecure()` en la conexión TLS de demostración, y el hash SHA-256 de contraseñas no es una solución adecuada para producción. Se requiere validar certificados, usar Firebase Authentication, revisar restricciones de acceso y aplicar reglas de mínimo privilegio.
- Las reglas de Firebase existentes no se modifican en esta entrega; ver la sección de seguridad del informe de Evaluación 3.
