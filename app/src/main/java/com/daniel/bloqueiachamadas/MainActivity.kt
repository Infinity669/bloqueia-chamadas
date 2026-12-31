package com.daniel.bloqueiachamadas

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("bloqueio", MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }
        val titulo = TextView(this).apply { text = "Bloqueia Chamadas"; textSize = 28f }
        val status = TextView(this).apply { text = "Proteção contra spam e números ocultos" }
        val ocultos = Switch(this).apply {
            text = "Bloquear números ocultos"
            isChecked = prefs.getBoolean("ocultos", true)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("ocultos", v).apply() }
        }
        val soContatos = Switch(this).apply {
            text = "Só contatos podem me ligar"
            isChecked = prefs.getBoolean("so_contatos", false)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("so_contatos", v).apply() }
        }
        val repetidas = Switch(this).apply {
            text = "Permitir chamadas repetidas (2x em 5 min)"
            isChecked = prefs.getBoolean("repetidas", true)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("repetidas", v).apply() }
        }
        val campo = EditText(this).apply { hint = "Número para bloquear" }
        val adicionar = Button(this).apply {
            text = "Adicionar à lista de bloqueio"
            setOnClickListener {
                val numero = campo.text.toString().trim()
                if (numero.isNotEmpty()) {
                    val lista = prefs.getStringSet("numeros", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
                    lista.add(numero)
                    prefs.edit().putStringSet("numeros", lista).apply()
                    campo.text.clear()
                    Toast.makeText(this@MainActivity, "Número bloqueado", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val ativar = Button(this).apply {
            text = "Ativar proteção"
            setOnClickListener {
                val roleManager = getSystemService(RoleManager::class.java)
                if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    startActivityForResult(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 1)
                } else {
                    Toast.makeText(this@MainActivity, "Proteção já ativa", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val historico = TextView(this).apply {
            val itens = prefs.getStringSet("historico", emptySet()) ?: emptySet()
            text = if (itens.isEmpty()) "Nenhuma chamada bloqueada ainda"
                   else "Bloqueadas: ${itens.size}"
        }
        layout.addView(titulo); layout.addView(status); layout.addView(ocultos); layout.addView(soContatos); layout.addView(repetidas)
        layout.addView(campo); layout.addView(adicionar); layout.addView(ativar)
        layout.addView(historico)
        setContentView(layout)
    }
}
