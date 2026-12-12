package cl.inacap.app1_firebase

import java.io.Serializable
import java.security.MessageDigest

data class Usuario(
    val rut: String,
    val nombre: String,
    val apellido: String,
    val correo: String,
    val cargo: String,
    val contraseña: String
) : Serializable {
    fun puedeManipularCircuito(): Boolean {
        val cargoNormalizado = cargo.trim().lowercase()
        return cargoNormalizado in setOf("administrador", "operador", "cajero")
    }
}

// Quita puntos y espacios del Rut y deja la "K" en mayúscula. Ej: "11.111.111-1" -> "11111111-1"
fun normalizarRut(rut: String): String {
    return rut.replace(".", "").replace(" ", "").uppercase()
}

// Revisa que el Rut (ya normalizado) tenga el formato 11111111-1. Sirve también como clave segura para Firebase.
fun rutValido(rut: String): Boolean {
    return Regex("^\\d{7,8}-[0-9K]$").matches(rut)
}

// Genera hash SHA-256 en hexadecimal para proteger credenciales (ISO 27400)
fun hashPasswordSHA256(password: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}