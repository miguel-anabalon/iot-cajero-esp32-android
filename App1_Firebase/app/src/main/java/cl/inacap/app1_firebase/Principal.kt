package cl.inacap.app1_firebase

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class Principal : AppCompatActivity() {

    private lateinit var txtrut: EditText
    private lateinit var txtcon: EditText
    private lateinit var btnini: Button
    private lateinit var btncrear: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_principal)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        txtrut = findViewById(R.id.txtrut)
        txtcon = findViewById(R.id.txtcon)
        btnini = findViewById(R.id.btnini)
        btncrear = findViewById(R.id.btncrear)

        botonLogin()
        botonCrearCuenta()
        desactivarFlecha()
    } // Cierra el "onCreate".

    private fun botonLogin() {
        btnini.setOnClickListener {
            if (txtrut.getText().toString().trim().isEmpty()
                || txtcon.getText().toString().trim().isEmpty()
            ) {
                Toast.makeText(
                    this@Principal,
                    "¡ Complete Los Campos Faltantes !",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                val rut = normalizarRut(txtrut.getText().toString())
                val conIngresada = txtcon.getText().toString()
                val conHashIngresada = hashPasswordSHA256(conIngresada)

                if (!rutValido(rut)) {
                    errorLogin()
                    return@setOnClickListener
                }

                val dbref = FirebaseDatabase.getInstance().getReference("Usuario")
                dbref.child(rut).addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val conBD = snapshot.child("contraseña").getValue()?.toString()
                        val coincideHash = conBD != null && conBD == conHashIngresada
                        val coincideLegado = conBD != null && conBD == conIngresada

                        if (snapshot.exists() && (coincideHash || coincideLegado)) {
                            // Si estaba en texto plano en Firebase, actualiza automáticamente a SHA-256
                            if (coincideLegado && !coincideHash) {
                                snapshot.ref.child("contraseña").setValue(conHashIngresada)
                            }

                            val nom = snapshot.child("nombre").getValue()?.toString() ?: ""
                            val ape = snapshot.child("apellido").getValue()?.toString() ?: ""
                            val cor = snapshot.child("correo").getValue()?.toString() ?: ""
                            val car = snapshot.child("cargo").getValue()?.toString() ?: ""
                            val usu = Usuario(rut, nom, ape, cor, car, conHashIngresada)

                            val intent = Intent(this@Principal, Menu::class.java)
                            intent.putExtra("usu", usu)
                            startActivity(intent)
                        } else {
                            errorLogin()
                        } // Cierra el "if" de comprobación.
                    } // Cierra el onDataChange.

                    override fun onCancelled(error: DatabaseError) {
                        Toast.makeText(
                            this@Principal,
                            "¡ Error de Conexión : " + error.message + " !",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                })
            } // Cierra el if/else inicial.
        } // Cierra el evento onClick.
    } // Cierra la funcion "botonLogin".

    private fun errorLogin() {
        txtrut.setText("")
        txtcon.setText("")
        ocultarTeclado()
        Toast.makeText(
            this@Principal,
            "¡ Error de Rut y/o Contraseña !",
            Toast.LENGTH_SHORT
        ).show()
    } // Cierra la función "errorLogin".

    private fun botonCrearCuenta() {
        btncrear.setOnClickListener {
            val intent = Intent(this@Principal, CrearCuenta::class.java)
            startActivity(intent)
        }
    } // Cierra la función "botonCrearCuenta".

    private fun desactivarFlecha() {
        onBackPressedDispatcher.addCallback(this) {
        }
    } // Cierra la función "desactivarFlecha".

    private fun ocultarTeclado() {
        val view = currentFocus
        if (view != null) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }
} // Cierra la clase "Principal".