// =====================================================================
//  SISTEMA DE SEGURIDAD ACTIVO Y CONFORT PARA CAJEROS (ESP32)
//  - Seguridad : sensor PIR (pin 33) + zumbador + LED + servo (pin 25)
//  - Confort   : sensor DHT22 + ventilador y humidificador (relés)
//  - Conexión  : WiFi + Firebase Realtime Database (control desde la app)
// =====================================================================

#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <time.h>
#include <Preferences.h>
#include <DHT.h>
#include <ESP32Servo.h>

// ===================== RED Y FIREBASE =====================
// En Wokwi la red WiFi virtual se llama "Wokwi-GUEST" y no tiene clave.
WiFiClientSecure clienteSeguro;

const char* WIFI_SSID = "Wokwi-GUEST";
const char* WIFI_PASS = "";

const String BASE_URL     = "https://appfirebaseproximidad-9a2f9-default-rtdb.firebaseio.com";
const String URL_CONTROL  = BASE_URL + "/Circuito/Control.json";   // La app escribe aquí (ACTIVO / INACTIVO).
const String URL_ACCIONES = BASE_URL + "/Acciones.json";           // El ESP32 registra eventos aquí.
const String URL_AMBIENTE = BASE_URL + "/Ambiente.json";           // Última lectura de temperatura y humedad.


// ===================== PINES =====================
const int PIN_PIR          = 33;   // Sensor de movimiento
const int PIN_BUZZER       = 32;   // Zumbador
const int PIN_LED          = 14;   // LED de alerta
const int PIN_SERVO        = 25;   // Servo que cierra la puerta
const int PIN_DHT          = 4;    // Sensor de temperatura y humedad
const int PIN_VENTILADOR   = 26;   // Relé del ventilador
const int PIN_HUMIDIFICADOR= 27;   // Relé del humidificador


// ===================== PARAMETROS DE CONFORT =====================
// Se usan dos umbrales distintos (histéresis) para que los equipos no se enciendan y apaguen sin parar.
const float TEMP_VENT_ENCENDER = 26.0;   // °C : enciende el ventilador
const float TEMP_VENT_APAGAR   = 24.0;   // °C : apaga el ventilador
const float HUM_HUMID_ENCENDER = 40.0;   // %  : enciende el humidificador
const float HUM_HUMID_APAGAR   = 50.0;   // %  : apaga el humidificador

const int ANGULO_PUERTA_ABIERTA = 0;
const int ANGULO_PUERTA_CERRADA = 90;


// ===================== TIEMPOS (en milisegundos) =====================
const unsigned long INTERVALO_CONTROL_MS    = 3000;    // Cada cuánto consulta el estado que manda la app.
const unsigned long INTERVALO_AMBIENTE_MS   = 5000;    // Cada cuánto mide y publica temperatura y humedad.
const unsigned long INTERVALO_ENVIO_MS      = 1000;    // Mínimo entre envíos de eventos pendientes.
const unsigned long INTERVALO_WIFI_MS       = 10000;   // Cada cuánto reintenta la conexión WiFi.
const unsigned long GRACIA_INICIO_PIR_MS    = 5000;    // Espera tras arrancar antes de vigilar movimiento.
const unsigned long CONFIRMACION_PIR_MS     = 250;     // Tiempo continuo en HIGH para confirmar movimiento.


// ===================== OBJETOS =====================
DHT dht(PIN_DHT, DHT22);
Servo puerta;
Preferences memoria;


// ===================== ESTADO DEL SISTEMA =====================
bool sistemaActivo          = true;    // true = seguridad armada.
bool alarmaActiva           = false;
bool ventiladorEncendido    = false;
bool humidificadorEncendido = false;
bool errorSensorReportado   = false;
bool wifiConectadoAntes     = false;
bool pendientePublicarControl = false;   // Se usa cuando el cambio de estado nace por comando Serial.
String usuarioPendiente     = "Serial";

unsigned long tControl   = 0;
unsigned long tAmbiente  = 0;
unsigned long tEnvio     = 0;
unsigned long tWifi      = 0;
unsigned long tInicioPir = 0;

String lineaSerial = "";


// ===================== COLA DE EVENTOS (ALMACENAMIENTO TEMPORAL) =====================
// Si no hay conexión, los eventos se guardan aquí con su fecha y hora reales
// y se envían a Firebase cuando la conexión vuelve.
struct Evento {
  char fecha[11];
  char hora[9];
  char usuario[16];
  char accion[32];
};

const int MAX_EVENTOS = 20;
Evento cola[MAX_EVENTOS];
int colaInicio = 0;
int colaCantidad = 0;


// ---------------------------------------------------------------------
//  FECHA Y HORA
// ---------------------------------------------------------------------
void obtenerFechaHora(char* fecha, char* hora) {
  struct tm t;
  if (getLocalTime(&t, 10)) {
    strftime(fecha, 11, "%d-%m-%Y", &t);
    strftime(hora, 9, "%H:%M:%S", &t);
  } else {
    strcpy(fecha, "--");
    strcpy(hora, "--");
  }
}


// ---------------------------------------------------------------------
//  COMUNICACION HTTP CON FIREBASE
//  Devuelve el código HTTP (200 = correcto). La respuesta queda en "respuesta".
// ---------------------------------------------------------------------
int solicitar(const String& url, const char* metodo, const String& cuerpo, String& respuesta) {
  HTTPClient http;
  http.setTimeout(4000);
  http.begin(clienteSeguro, url);   // reutiliza el cliente seguro global

  if (strcmp(metodo, "GET") != 0) {
    http.addHeader("Content-Type", "application/json");
  }

  int codigo;
  if (strcmp(metodo, "GET") == 0) {
    codigo = http.GET();
  } else {
    codigo = http.sendRequest(metodo, cuerpo);
  }

  if (codigo > 0) {
    respuesta = http.getString();
  } else {
    respuesta = "";
  }

  http.end();
  return codigo;
}


// ---------------------------------------------------------------------
//  COLA DE EVENTOS
// ---------------------------------------------------------------------
void registrarEvento(const char* usuario, const char* accion) {
  Evento e;
  obtenerFechaHora(e.fecha, e.hora);
  snprintf(e.usuario, sizeof(e.usuario), "%s", usuario);
  snprintf(e.accion, sizeof(e.accion), "%s", accion);

  // Si la cola está llena se descarta el evento más antiguo.
  if (colaCantidad == MAX_EVENTOS) {
    colaInicio = (colaInicio + 1) % MAX_EVENTOS;
    colaCantidad--;
  }

  int posicion = (colaInicio + colaCantidad) % MAX_EVENTOS;
  cola[posicion] = e;
  colaCantidad++;

  Serial.printf("EVT|%s|%s|%s|%s\n", e.fecha, e.hora, e.usuario, e.accion);
}


void procesarCola() {
  if (colaCantidad == 0) return;
  if (WiFi.status() != WL_CONNECTED) return;
  if (millis() - tEnvio < INTERVALO_ENVIO_MS) return;
  tEnvio = millis();

  Evento& e = cola[colaInicio];
  String json = "{\"fecha\":\"" + String(e.fecha) + "\",\"hora\":\"" + String(e.hora) +
                "\",\"usuario\":\"" + String(e.usuario) + "\",\"accion\":\"" + String(e.accion) + "\"}";

  String respuesta;
  int codigo = solicitar(URL_ACCIONES, "POST", json, respuesta);

  // El evento solo se da por enviado si Firebase responde 200 y confirma con su identificador ("name").
  if (codigo == 200 && respuesta.indexOf("\"name\"") >= 0) {
    colaInicio = (colaInicio + 1) % MAX_EVENTOS;
    colaCantidad--;
    Serial.printf("ENVIADO|Pendientes: %d\n", colaCantidad);
  } else {
    Serial.printf("ERROR|Envio de evento (codigo %d). Se reintentara.\n", codigo);
  }
}


// ---------------------------------------------------------------------
//  WIFI: RECONEXION AUTOMATICA
// ---------------------------------------------------------------------
void gestionarWiFi() {
  if (WiFi.status() == WL_CONNECTED) {
    if (!wifiConectadoAntes) {
      Serial.println("WIFI|CONECTADO");
      wifiConectadoAntes = true;

      // Escalonar los tiempos al conectar para no disparar 3 HTTPS a la vez en Wokwi
      unsigned long ahora = millis();
      tControl = ahora;
      tAmbiente = ahora;
      tEnvio = ahora;
    }
    return;
  }

  if (wifiConectadoAntes) {
    Serial.println("WIFI|DESCONECTADO - el sistema sigue funcionando en modo autonomo");
    wifiConectadoAntes = false;
  }

  if (millis() - tWifi >= INTERVALO_WIFI_MS) {
    tWifi = millis();
    Serial.println("WIFI|REINTENTANDO CONEXION");
    WiFi.disconnect();
    WiFi.begin(WIFI_SSID, WIFI_PASS, 6);
  }
}


// ---------------------------------------------------------------------
//  SEGURIDAD: ALARMA Y PUERTA
// ---------------------------------------------------------------------
void activarAlarma() {
  alarmaActiva = true;
  tone(PIN_BUZZER, 500);
  digitalWrite(PIN_LED, HIGH);
  puerta.write(ANGULO_PUERTA_CERRADA);
}


void apagarAlarma() {
  alarmaActiva = false;
  tInicioPir = 0;
  noTone(PIN_BUZZER);
  digitalWrite(PIN_LED, LOW);
  puerta.write(ANGULO_PUERTA_ABIERTA);
}


void actualizarSeguridad() {
  // Solo el sensor de movimiento (PIN_PIR) activa la alarma, y únicamente con el sistema armado.
  if (!sistemaActivo) {
    tInicioPir = 0;
    if (alarmaActiva) apagarAlarma();
    return;
  }

  // Espera inicial tras encender para evitar falsos disparos durante el arranque.
  if (millis() < GRACIA_INICIO_PIR_MS) {
    tInicioPir = 0;
    if (!alarmaActiva) {
      puerta.write(ANGULO_PUERTA_ABIERTA);
    }
    return;
  }

  bool movimiento = (digitalRead(PIN_PIR) == HIGH);

  if (movimiento) {
    if (tInicioPir == 0) {
      tInicioPir = millis();
    }
    if (!alarmaActiva && (millis() - tInicioPir >= CONFIRMACION_PIR_MS)) {
      activarAlarma();
      registrarEvento("Sistema", "Movimiento Detectado");
    }
  } else {
    tInicioPir = 0;
    if (alarmaActiva) {
      apagarAlarma();
    }
  }
}


// ---------------------------------------------------------------------
//  ESTADO DEL SISTEMA (ACTIVO / INACTIVO)
// ---------------------------------------------------------------------
void aplicarEstado(bool activo) {
  if (activo == sistemaActivo) return;

  sistemaActivo = activo;
  memoria.putBool("activo", sistemaActivo);   // Se recuerda aunque el ESP32 se reinicie sin conexión.

  if (!sistemaActivo) {
    apagarAlarma();
  }

  Serial.printf("ESTADO|%s\n", sistemaActivo ? "ACTIVO" : "INACTIVO");
}

void sincronizarControl() {
  if (WiFi.status() != WL_CONNECTED) return;

  String respuesta;

  // Si el cambio nació por comando Serial, primero se publica en Firebase para que la app lo vea.
  if (pendientePublicarControl) {
    String json = "{\"estado\":\"" + String(sistemaActivo ? "ACTIVO" : "INACTIVO") +
                  "\",\"usuario\":\"" + usuarioPendiente + "\"}";
    int codigo = solicitar(URL_CONTROL, "PUT", json, respuesta);
    if (codigo == 200) {
      pendientePublicarControl = false;
    } else {
      Serial.printf("ERROR|No se pudo publicar el estado (codigo %d)\n", codigo);
    }
    return;
  }

  int codigo = solicitar(URL_CONTROL, "GET", "", respuesta);

  if (codigo == 200) {
    bool nuevoActivo = sistemaActivo;

    if (respuesta.indexOf("\"INACTIVO\"") >= 0) {
      nuevoActivo = false;
    } else if (respuesta.indexOf("\"ACTIVO\"") >= 0) {
      nuevoActivo = true;
    }

    String usuario = "App";
    int idxUsu = respuesta.indexOf("\"usuario\":\"");
    if (idxUsu >= 0) {
      int inicio = idxUsu + 11;
      int fin = respuesta.indexOf("\"", inicio);
      if (fin > inicio) {
        usuario = respuesta.substring(inicio, fin);
      }
    }

    if (nuevoActivo != sistemaActivo) {
      aplicarEstado(nuevoActivo);
      registrarEvento(usuario.c_str(),
                      nuevoActivo ? "Sistema Activado" : "Sistema Desactivado");
    }
  } else {
    Serial.printf("ERROR|Lectura de estado (codigo %d). Se mantiene el ultimo estado conocido.\n", codigo);
  }
}

// ---------------------------------------------------------------------
//  CONFORT: TEMPERATURA Y HUMEDAD
// ---------------------------------------------------------------------
void ajustarVentilador(bool encender) {
  ventiladorEncendido = encender;
  digitalWrite(PIN_VENTILADOR, encender ? HIGH : LOW);
  registrarEvento("Sistema", encender ? "Ventilador Encendido" : "Ventilador Apagado");
}


void ajustarHumidificador(bool encender) {
  humidificadorEncendido = encender;
  digitalWrite(PIN_HUMIDIFICADOR, encender ? HIGH : LOW);
  registrarEvento("Sistema", encender ? "Humidificador Encendido" : "Humidificador Apagado");
}


void actualizarAmbiente() {
  float temperatura = dht.readTemperature();
  float humedad = dht.readHumidity();

  // Validación: una lectura inválida nunca se usa para tomar decisiones ni se envía.
  if (isnan(temperatura) || isnan(humedad)) {
    Serial.println("ERROR|No se pudo leer el sensor DHT22");
    if (!errorSensorReportado) {
      registrarEvento("Sistema", "Error Sensor Ambiente");
      errorSensorReportado = true;
    }
    return;
  }
  errorSensorReportado = false;

  if (!ventiladorEncendido && temperatura >= TEMP_VENT_ENCENDER) {
    ajustarVentilador(true);
  } else if (ventiladorEncendido && temperatura <= TEMP_VENT_APAGAR) {
    ajustarVentilador(false);
  }

  if (!humidificadorEncendido && humedad <= HUM_HUMID_ENCENDER) {
    ajustarHumidificador(true);
  } else if (humidificadorEncendido && humedad >= HUM_HUMID_APAGAR) {
    ajustarHumidificador(false);
  }

  Serial.printf("AMB|Temperatura: %.1f C|Humedad: %.1f %%|Ventilador: %s|Humidificador: %s\n",
                temperatura, humedad,
                ventiladorEncendido ? "ON" : "OFF",
                humidificadorEncendido ? "ON" : "OFF");

  // Se publica solo la última lectura (no se acumula si no hay conexión).
  if (WiFi.status() == WL_CONNECTED) {
    char fecha[11];
    char hora[9];
    obtenerFechaHora(fecha, hora);

    String json = "{\"temperatura\":" + String(temperatura, 1) +
                  ",\"humedad\":" + String(humedad, 1) +
                  ",\"ventilador\":" + String(ventiladorEncendido ? "true" : "false") +
                  ",\"humidificador\":" + String(humidificadorEncendido ? "true" : "false") +
                  ",\"fecha\":\"" + String(fecha) + "\",\"hora\":\"" + String(hora) + "\"}";

    String respuesta;
    int codigo = solicitar(URL_AMBIENTE, "PUT", json, respuesta);
    if (codigo != 200) {
      Serial.printf("ERROR|Publicacion de ambiente (codigo %d)\n", codigo);
    }
  }
}


// ---------------------------------------------------------------------
//  COMANDOS POR SERIAL (RECIBIR Y ENVIAR INSTRUCCIONES)
//  Se escriben en el monitor serial:  ACTIVAR | DESACTIVAR | ESTADO | AYUDA
// ---------------------------------------------------------------------
void ejecutarComando(String comando) {
  comando.trim();
  comando.toUpperCase();

  if (comando == "ACTIVAR") {
    aplicarEstado(true);
    pendientePublicarControl = true;
    usuarioPendiente = "Serial";
    registrarEvento("Serial", "Sistema Activado");

  } else if (comando == "DESACTIVAR") {
    aplicarEstado(false);
    pendientePublicarControl = true;
    usuarioPendiente = "Serial";
    registrarEvento("Serial", "Sistema Desactivado");

  } else if (comando == "ESTADO") {
    Serial.printf("RESUMEN|Sistema: %s|Alarma: %s|Ventilador: %s|Humidificador: %s|WiFi: %s|Eventos pendientes: %d\n",
                  sistemaActivo ? "ACTIVO" : "INACTIVO",
                  alarmaActiva ? "SI" : "NO",
                  ventiladorEncendido ? "ON" : "OFF",
                  humidificadorEncendido ? "ON" : "OFF",
                  WiFi.status() == WL_CONNECTED ? "CONECTADO" : "SIN CONEXION",
                  colaCantidad);

  } else if (comando == "AYUDA") {
    Serial.println("AYUDA|Comandos: ACTIVAR, DESACTIVAR, ESTADO, AYUDA");

  } else {
    Serial.println("ERROR|Comando no reconocido. Escriba AYUDA.");
  }
}


void procesarSerial() {
  while (Serial.available()) {
    char c = Serial.read();
    if (c == '\n' || c == '\r') {
      if (lineaSerial.length() > 0) {
        ejecutarComando(lineaSerial);
        lineaSerial = "";
      }
    } else if (lineaSerial.length() < 30) {
      lineaSerial += c;
    }
  }
}


// ---------------------------------------------------------------------
//  SETUP
// ---------------------------------------------------------------------
void setup() {
  Serial.begin(115200);
  clienteSeguro.setInsecure();   // Wokwi/demo: evita validación de certificado

  pinMode(PIN_PIR, INPUT);
  pinMode(PIN_BUZZER, OUTPUT);
  pinMode(PIN_LED, OUTPUT);
  pinMode(PIN_VENTILADOR, OUTPUT);
  pinMode(PIN_HUMIDIFICADOR, OUTPUT);
  digitalWrite(PIN_VENTILADOR, LOW);
  digitalWrite(PIN_HUMIDIFICADOR, LOW);
  noTone(PIN_BUZZER);
  digitalWrite(PIN_LED, LOW);

  puerta.setPeriodHertz(50);
  puerta.attach(PIN_SERVO, 500, 2400);
  puerta.write(ANGULO_PUERTA_ABIERTA);

  dht.begin();

  // Último estado conocido (si nunca se guardó, el sistema parte ACTIVO por seguridad).
  memoria.begin("cajeros", false);
  sistemaActivo = memoria.getBool("activo", true);

  // La conexión no bloquea el arranque: la seguridad funciona aunque no haya WiFi.
  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASS, 6);
  configTime(-3 * 3600, 0, "pool.ntp.org");   // Hora de Chile (UTC-3).

  Serial.println("SISTEMA|Iniciado");
  Serial.printf("ESTADO|%s\n", sistemaActivo ? "ACTIVO" : "INACTIVO");
  Serial.println("AYUDA|Comandos: ACTIVAR, DESACTIVAR, ESTADO, AYUDA");
}


// ---------------------------------------------------------------------
//  LOOP (sin delay largos: así el sensor de movimiento siempre se atiende)
// ---------------------------------------------------------------------
void loop() {
  procesarSerial();
  actualizarSeguridad();
  gestionarWiFi();

  static uint8_t turnoRed = 0;
  unsigned long ahora = millis();

  for (uint8_t i = 0; i < 3; i++) {
    uint8_t turno = (turnoRed + i) % 3;

    if (turno == 0 &&
        ahora - tControl >= INTERVALO_CONTROL_MS) {
      tControl = ahora;
      turnoRed = 1;
      sincronizarControl();
      break;
    }

    if (turno == 1 &&
        ahora - tAmbiente >= INTERVALO_AMBIENTE_MS) {
      tAmbiente = ahora;
      turnoRed = 2;
      actualizarAmbiente();
      break;
    }

    if (turno == 2 &&
        colaCantidad > 0 &&
        WiFi.status() == WL_CONNECTED &&
        ahora - tEnvio >= INTERVALO_ENVIO_MS) {
      turnoRed = 0;
      procesarCola();
      break;
    }
  }

  delay(50);
}
