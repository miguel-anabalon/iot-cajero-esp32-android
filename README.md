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
2. Colocar `google-services.json` en `App1_Firebase/app/` (no se versiona).
3. En `esp32_wokwi/`, configurar SSID, contraseña y URL de Firebase.
4. Simular en Wokwi con gateway IoT y ejecutar la app en teléfono Android real.

## Video de funcionamiento
[Video en YouTube](https://youtu.be/tmSuCouYhRI)

## Seguridad
Ver sección de seguridad del informe de Evaluación 3. Las reglas de Firebase actuales son transitorias y requieren migración a Firebase Authentication para producción.
