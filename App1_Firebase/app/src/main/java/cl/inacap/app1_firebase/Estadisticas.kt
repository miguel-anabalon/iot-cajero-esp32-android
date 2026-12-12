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
import java.util.Locale

class Estadisticas : AppCompatActivity() {

    private lateinit var tvusuestad: TextView
    private lateinit var tvactivaciones: TextView
    private lateinit var tvdesactivaciones: TextView
    private lateinit var tvmovimientos: TextView
    private lateinit var tveventostotal: TextView
    private lateinit var btnvolestad: Button

    // Objeto donde se recibirá el objeto "usu".
    private var usu: Usuario? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_estadisticas)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvusuestad = findViewById(R.id.tvusuestad)
        tvactivaciones = findViewById(R.id.tvactivaciones)
        tvdesactivaciones = findViewById(R.id.tvdesactivaciones)
        tvmovimientos = findViewById(R.id.tvmovimientos)
        tveventostotal = findViewById(R.id.tveventostotal)
        btnvolestad = findViewById(R.id.btnvolestad)

        // Se recibe el objeto enviado desde la actividad anterior.
        usu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("usu", Usuario::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("usu") as? Usuario
        }

        // Se muestra el dato solo si NO es NULL
        val nombreMostrar = usu?.nombre?.takeIf { it.isNotBlank() } ?: "Usuario"
        tvusuestad.text = "Bienvenido(a) : $nombreMostrar"

        calcularEstadisticasDesdeFirebase()
        volver()
        desactivarFlecha()
    } // Cierra el "onCreate".

    private fun calcularEstadisticasDesdeFirebase() {
        val refAcciones = FirebaseDatabase.getInstance().getReference("Acciones")
        refAcciones.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var activaciones = 0
                var desactivaciones = 0
                var movimientos = 0
                var eventosConfort = 0
                var total = 0

                for (hijo in snapshot.children) {
                    val accion = hijo.child("accion").getValue()?.toString()?.trim().orEmpty()
                    if (accion.isEmpty()) continue

                    total++
                    val accionLower = accion.lowercase(Locale.getDefault())

                    when {
                        accionLower.contains("desactiv") -> desactivaciones++
                        accionLower.contains("activ") -> activaciones++
                    }

                    if (accionLower.contains("movimiento") || accionLower.contains("pir") || accionLower.contains("detecci")) {
                        movimientos++
                    }

                    if (accionLower.contains("ventilador") || accionLower.contains("humidificador") || accionLower.contains("temp") || accionLower.contains("humedad") || accionLower.contains("confort")) {
                        eventosConfort++
                    }
                }

                tvactivaciones.text = activaciones.toString()
                tvdesactivaciones.text = desactivaciones.toString()
                tvmovimientos.text = movimientos.toString()
                tveventostotal.text = "$eventosConfort / $total"
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@Estadisticas,
                    "Error al calcular estadísticas: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    fun volver() {
        btnvolestad.setOnClickListener {
            val intent = Intent(this@Estadisticas, Menu::class.java)
            intent.putExtra("usu", usu)
            startActivity(intent)
        }
    }

    private fun desactivarFlecha() {
        onBackPressedDispatcher.addCallback(this) {
            // finish()
        }
    }
} // Cierra la clase "Estadisticas".