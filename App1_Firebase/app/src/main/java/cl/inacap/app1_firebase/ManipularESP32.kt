package cl.inacap.app1_firebase

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ManipularESP32 : AppCompatActivity() {

    private lateinit var tvusumanipular: TextView
    private lateinit var btnvolman: Button
    private lateinit var btnon: Button
    private lateinit var btnoff: Button

    // Objeto donde se recibirá el objeto "usu".
    private var usu: Usuario? = null
    private var conectadoFirebase: Boolean = true

    private val database by lazy { FirebaseDatabase.getInstance() }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_manipular_esp32)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvusumanipular = findViewById(R.id.tvusumanipular)
        btnon = findViewById(R.id.btnon)
        btnoff = findViewById(R.id.btnoff)
        btnvolman = findViewById(R.id.btnvolman)

        // Se recibe el objeto enviado desde la actividad anterior.
        usu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("usu", Usuario::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("usu") as? Usuario
        }

        val nombreMostrar = usu?.nombre?.takeIf { it.isNotBlank() } ?: "Usuario"
        tvusumanipular.text = "Bienvenido(a) : $nombreMostrar"

        observarConexionFirebase()
        configurarBotonesControl()
        volver()
        desactivarFlecha()
    }

    private fun observarConexionFirebase() {
        database.getReference(".info/connected").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                conectadoFirebase = snapshot.getValue(Boolean::class.java) ?: false
            }

            override fun onCancelled(error: DatabaseError) {
                conectadoFirebase = false
            }
        })
    }

    private fun configurarBotonesControl() {
        btnon.setOnClickListener {
            if (!validarPermisoUsuario()) return@setOnClickListener
            enviarEstadoCircuito(estado = "ACTIVO", accionTexto = "Sistema Activado")
        }

        btnoff.setOnClickListener {
            if (!validarPermisoUsuario()) return@setOnClickListener
            enviarEstadoCircuito(estado = "INACTIVO", accionTexto = "Sistema Desactivado")
        }
    }

    private fun validarPermisoUsuario(): Boolean {
        val usuarioActual = usu
        if (usuarioActual == null || usuarioActual.rut.isBlank()) {
            Toast.makeText(
                this@ManipularESP32,
                "Sesión no válida. Inicie sesión nuevamente.",
                Toast.LENGTH_LONG
            ).show()
            return false
        }
        if (!usuarioActual.puedeManipularCircuito()) {
            Toast.makeText(
                this@ManipularESP32,
                "El cargo '${usuarioActual.cargo}' no tiene permisos para manipular el circuito.",
                Toast.LENGTH_LONG
            ).show()
            return false
        }
        return true
    }

    private fun enviarEstadoCircuito(estado: String, accionTexto: String) {
        val nombreUsuario = usu?.nombre?.takeIf { it.isNotBlank() }
            ?: usu?.rut?.takeIf { it.isNotBlank() }
            ?: "AppAndroid"

        if (!conectadoFirebase) {
            Toast.makeText(
                this@ManipularESP32,
                "Sin conexión a internet: la acción se encolará y sincronizará al reconectar.",
                Toast.LENGTH_LONG
            ).show()
        }

        val refControl = database.getReference("Circuito").child("Control")
        refControl.setValue(estado)
            .addOnSuccessListener {
                registrarAccionEnFirebase(usuario = nombreUsuario, accion = accionTexto)
                Toast.makeText(
                    this@ManipularESP32,
                    "Circuito enviado como $estado",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    this@ManipularESP32,
                    "Error al enviar estado: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun registrarAccionEnFirebase(usuario: String, accion: String) {
        val zonaChile = TimeZone.getTimeZone("America/Santiago")
        val ahora = Date()
        val fecha = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).apply {
            timeZone = zonaChile
        }.format(ahora)
        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).apply {
            timeZone = zonaChile
        }.format(ahora)

        val evento = mapOf(
            "fecha" to fecha,
            "hora" to hora,
            "usuario" to usuario,
            "accion" to accion
        )

        database.getReference("Acciones")
            .push()
            .setValue(evento)
    }

    fun volver() {
        btnvolman.setOnClickListener {
            val intent = Intent(this@ManipularESP32, Menu::class.java)
            intent.putExtra("usu", usu)
            startActivity(intent)
        }
    }

    private fun desactivarFlecha() {
        onBackPressedDispatcher.addCallback(this) {
            // finish()
        }
    }
}