package com.daniel.bloqueiachamadas

import android.app.role.RoleManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.app.Activity

class MainActivity : Activity() {
    private val asfalto = Color.parseColor("#141414")
    private val amarelo = Color.parseColor("#FFC400")
    private val osso = Color.parseColor("#F5F2EA")
    private val vermelho = Color.parseColor("#D92323")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("porteiro", Context.MODE_PRIVATE)
        val raiz = ScrollView(this).apply { setBackgroundColor(asfalto) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 72, 56, 72)
        }
        raiz.addView(col)

        fun texto(t: String, tam: Float, cor: Int, negrito: Boolean = false) =
            TextView(this).apply {
                text = t; textSize = tam; setTextColor(cor)
                if (negrito) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                letterSpacing = if (tam < 14) 0.18f else 0f
            }
        fun faixa() = TextView(this).apply {
            text = "////////////////////////////"
            setTextColor(amarelo); textSize = 13f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        fun interruptor(rotulo: String, chave: String, padrao: Boolean): Switch =
            Switch(this).apply {
                text = rotulo; textSize = 17f; setTextColor(osso)
                isChecked = prefs.getBoolean(chave, padrao)
                setPadding(0, 26, 0, 26)
                setOnCheckedChangeListener { _, v ->
                    prefs.edit().putBoolean(chave, v).apply()
                }
            }
        fun botao(rotulo: String, fundo: Int, corTexto: Int, acao: () -> Unit) =
            Button(this).apply {
                text = rotulo; textSize = 17f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                setBackgroundColor(fundo); setTextColor(corTexto)
                setPadding(0, 34, 0, 34)
                setOnClickListener { acao() }
            }

        col.addView(texto("PORTEIRO", 54f, osso, true))
        col.addView(texto("DE CHAMADAS", 20f, amarelo, true))
        col.addView(texto("1. Toque em Ativar protecao e aceite. " +
            "2. Libere os contatos. 3. Escolha as regras abaixo. Pronto, " +
            "o resto e com ele.", 15f, osso))
        col.addView(texto("QUEM ENTRA, QUEM FICA DE FORA", 12f, amarelo, true))
        col.addView(faixa())

        val hist = (prefs.getString("historico", "") ?: "")
            .lines().filter { it.isNotBlank() }
        val hoje = hist.count {
            val t = it.split("|").getOrNull(2)?.toLongOrNull() ?: 0L
            System.currentTimeMillis() - t < 24 * 60 * 60 * 1000L
        }
        col.addView(texto("BARRADAS HOJE", 12f, amarelo, true))
        col.addView(texto(hoje.toString(), 110f, amarelo, true))
        col.addView(texto("${hist.size} no total. Nenhuma expira, nenhum anuncio.", 15f, osso))
        col.addView(faixa())

        col.addView(texto("REGRAS DA PORTARIA", 12f, amarelo, true))
        col.addView(interruptor("So contatos podem me ligar", "so_contatos", false))
        col.addView(interruptor("Bloquear numeros ocultos", "bloquear_ocultos", true))
        col.addView(interruptor("Permitir repetidas, 2x em 5 min", "repetidas", true))
        col.addView(interruptor("Silencio a noite, 22h as 7h", "silencio_noite", false))
        col.addView(interruptor("Botao de panico ligado", "panico", false))
        col.addView(faixa())

        col.addView(botao("ATIVAR PROTECAO", amarelo, asfalto) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                startActivityForResult(
                    rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 1)
            } else Toast.makeText(this, "Protecao ja ativa", Toast.LENGTH_SHORT).show()
        })
        col.addView(botao("ABRIR A PORTEIRA POR 10 MIN", osso, asfalto) {
            prefs.edit().putLong("liberado_ate",
                System.currentTimeMillis() + 10 * 60 * 1000L).apply()
            Toast.makeText(this, "Porteira aberta por 10 minutos",
                Toast.LENGTH_SHORT).show()
        })
        col.addView(botao("MODO FOCO POR 1 HORA", vermelho, osso) {
            prefs.edit().putLong("foco_ate",
                System.currentTimeMillis() + 60 * 60 * 1000L).apply()
            Toast.makeText(this, "Foco ligado por 1 hora", Toast.LENGTH_SHORT).show()
        })
        col.addView(faixa())

        val campo = EditText(this).apply {
            hint = "Numero para barrar ou prefixo, ex 0800"
            setTextColor(osso); setHintTextColor(Color.GRAY); textSize = 17f
        }
        col.addView(campo)
        col.addView(botao("ADICIONAR A LISTA", amarelo, asfalto) {
            val v = campo.text.toString().filter { it.isDigit() }
            if (v.length <= 5) {
                val atual = prefs.getStringSet("prefixos", setOf("0800", "0300"))!!
                    .toMutableSet(); atual.add(v)
                prefs.edit().putStringSet("prefixos", atual).apply()
            } else {
                val atual = prefs.getStringSet("lista", emptySet())!!.toMutableSet()
                atual.add(v); prefs.edit().putStringSet("lista", atual).apply()
            }
            campo.setText("")
            Toast.makeText(this, "Na lista", Toast.LENGTH_SHORT).show()
        })
        col.addView(faixa())

        col.addView(texto("ULTIMAS BARRADAS", 12f, amarelo, true))
        if (hist.isEmpty()) col.addView(texto(
            "Nenhuma ainda. Quando o spam tentar, aparece aqui com o motivo.",
            15f, osso))
        hist.take(15).forEach { linha ->
            val p = linha.split("|")
            col.addView(texto(p.getOrNull(0) ?: linha, 19f, osso, true))
            col.addView(texto((p.getOrNull(1) ?: "").uppercase(), 11f, vermelho, true))
        }
        col.addView(faixa())
        col.addView(texto("Tudo fica no teu aparelho. Nenhum numero sai daqui.",
            13f, osso).apply { gravity = Gravity.START })
        setContentView(raiz)
    }
}
