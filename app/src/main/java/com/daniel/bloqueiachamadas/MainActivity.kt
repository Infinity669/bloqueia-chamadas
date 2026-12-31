package com.daniel.bloqueiachamadas

import android.app.role.RoleManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.animation.ObjectAnimator
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import java.net.URL
import kotlin.concurrent.thread
import android.view.animation.DecelerateInterpolator
import android.view.Gravity
import android.widget.*
import android.app.Activity

class MainActivity : Activity() {
    private val asfalto = Color.parseColor("#F7F4EE")
    private val amarelo = Color.parseColor("#0E7C66")
    private val osso = Color.parseColor("#0E2A2E")
    private val vermelho = Color.parseColor("#D92323")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("porteiro", Context.MODE_PRIVATE)
        val raiz = ScrollView(this).apply { setBackgroundColor(asfalto) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 64, 60, 64)
        }
        raiz.addView(col)
        val abas = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        col.addView(abas)
        listOf("Portaria","Histórico","Listas","Regras").forEach { nome ->
            abas.addView(Button(this).apply {
                text = nome; textSize = 14f
                setBackgroundColor(Color.TRANSPARENT); setTextColor(osso)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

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
        col.addView(texto("Menos spam. Você decide quem passa.", 15f, osso))
        col.addView(texto("DE PLANTÃO", 12f, amarelo, true))
        col.addView(faixa())

        val hist = (prefs.getString("historico", "") ?: "")
            .lines().filter { it.isNotBlank() }
        val hoje = hist.count {
            val t = it.split("|").getOrNull(2)?.toLongOrNull() ?: 0L
            System.currentTimeMillis() - t < 24 * 60 * 60 * 1000L
        }
        val cartao = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 40, 48, 40)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFFFFF")); cornerRadius = 48f
                setStroke(2, Color.parseColor("#E6E0D4"))
            }
        }
        col.addView(cartao)
        cartao.addView(texto("BARRADAS HOJE", 12f, amarelo, true))
        cartao.addView(texto(hoje.toString(), 88f, amarelo, true))
        cartao.addView(texto(if (hist.isEmpty()) "Portaria tranquila. Quando o spam tentar, aparece aqui com o motivo." else "${hist.size} no total. Nenhuma expira, nenhum anúncio.", 15f, osso))
        col.addView(faixa())

        col.addView(texto("REGRAS DA PORTARIA", 12f, amarelo, true))
        col.addView(interruptor("Só contatos podem me ligar", "so_contatos", false))
        col.addView(interruptor("Bloquear números ocultos", "bloquear_ocultos", true))
        col.addView(interruptor("Permitir repetidas, 2x em 5 min", "repetidas", true))
        col.addView(interruptor("Silêncio à noite, 22h as 7h", "silencio_noite", false))
        col.addView(interruptor("Botão de pânico ligado", "panico", false))
        col.addView(faixa())

        col.addView(botao("ATIVAR PROTEÇÃO", amarelo, asfalto) {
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
        col.addView(botao("MODO FOCO POR 1 HORA", osso, asfalto) {
            prefs.edit().putLong("foco_ate",
                System.currentTimeMillis() + 60 * 60 * 1000L).apply()
            Toast.makeText(this, "Foco ligado por 1 hora", Toast.LENGTH_SHORT).show()
        })
        col.addView(faixa())

        val campo = EditText(this).apply {
            hint = "Número para barrar ou prefixo, ex 0800"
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

        col.addView(texto("ÚLTIMAS BARRADAS", 12f, amarelo, true))
        if (hist.isEmpty()) col.addView(texto(
            "Portaria tranquila. Nenhuma chamada barrada ainda.",
            15f, osso))
        hist.take(15).forEach { linha ->
            val p = linha.split("|")
            col.addView(texto(p.getOrNull(0) ?: linha, 19f, osso, true))
            col.addView(texto((p.getOrNull(1) ?: "").uppercase(), 11f, vermelho, true))
        }
        col.addView(faixa())
        val versaoAtual = 5 // versao 0.5
        val aviso = texto("Procurando atualização...", 14f, osso)
        col.addView(aviso)
        thread {
            try {
                val json = URL("https://api.github.com/repos/Infinity669/bloqueia-chamadas/releases/latest")
                    .readText()
                val tag = Regex("\"tag_name\"\\s*:\\s*\"v?(\\d+)\"")
                    .find(json)?.groupValues?.get(1)?.toIntOrNull() ?: versaoAtual
                val link = Regex("browser_download_url[^h]*(https[^\"]+apk)")
                    .find(json)?.groupValues?.get(1)
                runOnUiThread {
                    if (tag > versaoAtual && link != null) {
                        aviso.text = "Nova versão disponível. Toque para atualizar."
                        aviso.setTextColor(amarelo)
                        aviso.setOnClickListener {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                        }
                    } else aviso.text = "Você está na versão mais nova."
                }
            } catch (e: Exception) {
                runOnUiThread { aviso.text = "Sem conexão para procurar atualização." }
            }
        }
        col.addView(texto("Tudo fica no teu aparelho. Nenhum numero sai daqui.",
            13f, osso).apply { gravity = Gravity.START })
        setContentView(raiz)
        col.alpha = 0f; col.translationY = 60f
        col.animate().alpha(1f).translationY(0f).setDuration(650)
            .setInterpolator(DecelerateInterpolator()).start()
        ObjectAnimator.ofFloat(cartao, "scaleX", 0.96f, 1f).apply {
            duration = 700; interpolator = DecelerateInterpolator(); start()
        }
        ObjectAnimator.ofFloat(cartao, "scaleY", 0.96f, 1f).apply {
            duration = 700; interpolator = DecelerateInterpolator(); start()
        }
    }
}
