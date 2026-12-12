package cl.inacap.app1_firebase

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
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

class Acciones : AppCompatActivity() {

    private lateinit var tvusuacciones: TextView
    private lateinit var lvacciones: ListView
    private lateinit var btnvolacc: Button

    // Objeto donde se recibirá el objeto "usu".
    private var usu: Usuario? = null

    private val listaAcciones = mutableListOf<String>()
    private lateinit var adaptador: ArrayAdapter<String>

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_acciones)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvusuacciones = findViewById(R.id.tvusuacciones)
        lvacciones = findViewById(R.id.lvacciones)
        btnvolacc = findViewById(R.id.btnvolacc)

        // Se recibe el objeto enviado desde la actividad anterior.
        usu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("usu", Usuario::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("usu") as? Usuario
        }

        // Se muestra el dato solo si NO es NULL
        val nombreMostrar = usu?.nombre?.takeIf { it.isNotBlank() } ?: "Usuario"
        tvusuacciones.text = "Bienvenido(a) : $nombreMostrar"

        adaptador = ArrayAdapter(this, android.R.layout.simple_list_item_1, listaAcciones)
        lvacciones.adapter = adaptador

        cargarAccionesDesdeFirebase()
        volver()
        desactivarFlecha()
    } // Cierra el "onCreate".

    private fun cargarAccionesDesdeFirebase() {
        val refAcciones = FirebaseDatabase.getInstance().getReference("Acciones")
        refAcciones.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                listaAcciones.clear()
                val itemsTemporales = mutableListOf<String>()

                for (hijo in snapshot.children) {
                    val fecha = hijo.child("fecha").getValue()?.toString()?.trim().orEmpty()
                    val hora = hijo.child("hora").getValue()?.toString()?.trim().orEmpty()
                    val usuario = hijo.child("usuario").getValue()?.toString()?.trim().orEmpty()
                    val accion = hijo.child("accion").getValue()?.toString()?.trim().orEmpty()

                    if (fecha.isNotEmpty() || hora.isNotEmpty() || usuario.isNotEmpty() || accion.isNotEmpty()) {
                        val textoItem = buildString {
                            if (fecha.isNotEmpty() || hora.isNotEmpty()) {
                                append("Fecha/Hora: $fecha $hora".trim())
                                append("\n")
                            }
                            if (usuario.isNotEmpty()) {
                                append("Usuario: $usuario\n")
                            }
                            append("Acción: ${accion.ifEmpty { "Sin detalle" }}")
                        }
                        itemsTemporales.add(textoItem)
                    }
                }

                listaAcciones.addAll(itemsTemporales.reversed())
                if (listaAcciones.isEmpty()) {
                    listaAcciones.add("No hay acciones registradas en Firebase todavía.")
                }
                adaptador.notifyDataSetChanged()
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@Acciones,
                    "Error al cargar acciones: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    fun volver() {
        btnvolacc.setOnClickListener {
            val intent = Intent(this@Acciones, Menu::class.java)
            intent.putExtra("usu", usu)
            startActivity(intent)
        }
    }

    private fun desactivarFlecha() {
        onBackPressedDispatcher.addCallback(this) {
            // finish()
        }
    }
} // Cierra la clase "Acciones".