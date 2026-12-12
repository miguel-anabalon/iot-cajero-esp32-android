package cl.inacap.app1_firebase

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class CrearCuenta : AppCompatActivity() {

    private lateinit var txtrut: EditText
    private lateinit var txtnom: EditText
    private lateinit var txtape: EditText
    private lateinit var txtema: EditText
    private lateinit var spcargo: Spinner
    private lateinit var txtcon: EditText
    private lateinit var txtrep: EditText
    private lateinit var btnreg: Button
    private lateinit var btnvol: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_crear_cuenta)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        txtrut = findViewById(R.id.txtrut)
        txtnom = findViewById(R.id.txtnom)
        txtape = findViewById(R.id.txtape)
        txtema = findViewById(R.id.txtema)
        spcargo = findViewById(R.id.spcargo)
        txtcon = findViewById(R.id.txtcon)
        txtrep = findViewById(R.id.txtrep)
        btnreg = findViewById(R.id.btnreg)
        btnvol = findViewById(R.id.btnvol)

        cargarCargos()
        botonRegistrar()
        botonVolver()
    } // Cierra el "onCreate".

    private fun cargarCargos() {
        val cargos = listOf("Cargo", "Operador", "Vendedor", "Cajero", "Bodeguero", "Administrador")
        val adaptador = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, cargos) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val vista = super.getView(position, convertView, parent) as TextView
                vista.setTextColor(Color.BLACK)
                vista.textSize = 20f
                vista.gravity = Gravity.CENTER
                return vista
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val vista = super.getDropDownView(position, convertView, parent) as TextView
                vista.setTextColor(Color.BLACK)
                vista.setBackgroundColor(Color.WHITE)
                vista.textSize = 20f
                vista.setPadding(24, 24, 24, 24)
                return vista
            }
        }
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spcargo.adapter = adaptador
    } // Cierra la función "cargarCargos".

    private fun botonRegistrar() {
        btnreg.setOnClickListener {
            val rut: String = normalizarRut(txtrut.getText().toString())
            val nom = txtnom.getText().toString().trim()
            val ape = txtape.getText().toString().trim()
            val ema = txtema.getText().toString().trim()
            val car = spcargo.selectedItem.toString()
            val con = txtcon.getText().toString()
            val rep = txtrep.getText().toString()

            if (rut.isEmpty() || nom.isEmpty() || ape.isEmpty() || ema.isEmpty()
                || spcargo.selectedItemPosition == 0 || con.isEmpty() || rep.isEmpty()
            ) {
                Toast.makeText(
                    this@CrearCuenta,
                    "¡ Complete Los Campos Faltantes !",
                    Toast.LENGTH_LONG
                ).show()
            } else if (!rutValido(rut)) {
                Toast.makeText(
                    this@CrearCuenta,
                    "¡ Rut Inválido ! Ejemplo : 11111111-1",
                    Toast.LENGTH_LONG
                ).show()
            } else if (con.length < 4) {
                Toast.makeText(
                    this@CrearCuenta,
                    "¡ La Contraseña Debe Tener Al Menos 4 Caracteres !",
                    Toast.LENGTH_LONG
                ).show()
            } else if (con != rep) {
                txtcon.setText("")
                txtrep.setText("")
                Toast.makeText(
                    this@CrearCuenta,
                    "¡ Las Contraseñas No Coinciden !",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                registrarUsuario(rut, nom, ape, ema, car, hashPasswordSHA256(con))
            } // Cierra el if/else de validaciones.
        } // Cierra el evento onClick.
    } // Cierra la función "botonRegistrar".

    private fun registrarUsuario(
        rut: String,
        nom: String,
        ape: String,
        ema: String,
        car: String,
        conHash: String
    ) {
        val dbref = FirebaseDatabase.getInstance().getReference("Usuario")
        dbref.child(rut).addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    Toast.makeText(
                        this@CrearCuenta,
                        "¡ El Rut Ya Está Registrado !",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val datos = hashMapOf(
                        "rut" to rut,
                        "nombre" to nom,
                        "apellido" to ape,
                        "correo" to ema,
                        "cargo" to car,
                        "contraseña" to conHash
                    )
                    dbref.child(rut).setValue(datos)
                        .addOnSuccessListener {
                            Toast.makeText(
                                this@CrearCuenta,
                                "¡ Cuenta Creada Con Éxito !",
                                Toast.LENGTH_LONG
                            ).show()
                            finish()
                        }
                        .addOnFailureListener {
                            Toast.makeText(
                                this@CrearCuenta,
                                "¡ Error Al Registrar La Cuenta !",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                } // Cierra el if/else de "snapshot.exists()".
            } // Cierra el onDataChange.

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@CrearCuenta,
                    "¡ Error de Conexión : " + error.message + " !",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    } // Cierra la función "registrarUsuario".

    private fun botonVolver() {
        btnvol.setOnClickListener {
            finish()
        }
    } // Cierra la función "botonVolver".
} // Cierra la clase "CrearCuenta".