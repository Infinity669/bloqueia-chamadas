package com.daniel.bloqueiachamadas

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val fundo = Color.parseColor("#F7F4EE")
    private val tinta = Color.parseColor("#0E2A2E")
    private val verde = Color.parseColor("#0E7C66")
    private val secundario = Color.parseColor("#5C6B6A")
    private val borda = Color.parseColor("#E6E0D4")
    private var abaAtual = 0
    private lateinit var conteudo: LinearLayout
    private lateinit var barraAbas: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(fundo)
        }
        val rolagem = ScrollView(this)
        conteudo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(56, 56, 56, 40)
        }
        rolagem.addView(conteudo)
        raiz.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
        barraAbas = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(Color.WHITE)
            setPadding(16, 14, 16, 22)
        }
        raiz.addView(barraAbas)
        setContentView(raiz)
        desenharAbas()
        mostrarAba(0)
    }

    private fun prefs() = getSharedPreferences("bloqueio", Context.MODE_PRIVATE)

    private fun texto(t: String, tam: Float, cor: Int, negrito: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = tam; setTextColor(cor)
            if (negrito) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setLineSpacing(0f, 1.25f)
        }

    private fun cartao(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(44, 40, 44, 40)
        background = GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = 56f; setStroke(2, borda)
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 28 }
    }

    private fun botao(rotulo: String, fundoCor: Int, corTexto: Int, acao: () -> Unit) =
        Button(this).apply {
            text = rotulo; textSize = 17f; isAllCaps = false
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = GradientDrawable().apply { setColor(fundoCor); cornerRadius = 40f }
            setTextColor(corTexto); setPadding(0, 36, 0, 36)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
            setOnClickListener { v ->
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                    .withEndAction {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(OvershootInterpolator(2f)).start()
                    }.start()
                acao()
            }
        }

    private fun desenharAbas() {
        barraAbas.removeAllViews()
        listOf("⌂ Portaria", "◷ Histórico", "☰ Listas", "⚙ Regras").forEachIndexed { i, nome ->
            val ativo = i == abaAtual
            barraAbas.addView(Button(this).apply {
                text = nome; textSize = 15f; isAllCaps = false
                typeface = Typeface.create("sans-serif",
                    if (ativo) Typeface.BOLD else Typeface.NORMAL)
                background = GradientDrawable().apply {
                    setColor(if (ativo) verde else Color.TRANSPARENT); cornerRadius = 999f
                }
                setTextColor(if (ativo) Color.WHITE else secundario)
                setPadding(0, 24, 0, 24)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setOnClickListener { mostrarAba(i) }
            })
        }
    }

    private fun mostrarAba(i: Int) {
        abaAtual = i; desenharAbas(); conteudo.removeAllViews()
        conteudo.alpha = 0f; conteudo.translationY = 40f
        conteudo.animate().alpha(1f).translationY(0f).setDuration(420)
            .setInterpolator(DecelerateInterpolator()).start()
        when (i) { 0 -> abaPortaria(); 1 -> abaHistorico(); 2 -> abaListas(); else -> abaRegras() }
    }

    private fun cabecalho(titulo: String, subtitulo: String) {
        conteudo.addView(texto(titulo, 30f, tinta, true))
        conteudo.addView(texto(subtitulo, 16f, secundario).apply { setPadding(0, 6, 0, 30) })
    }

    private fun abaPortaria() {
        val p = prefs()
        val hist = p.getStringSet("historico", emptySet()) ?: emptySet()
        val hoje = hist.count {
            val t = it.substringBefore("|").toLongOrNull() ?: 0L
            System.currentTimeMillis() - t < 24 * 60 * 60 * 1000L
        }
        cabecalho("Porteiro", "Menos spam. Você decide quem passa.")
        val heroi = cartao().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#0B3B3A"), verde)).apply { cornerRadius = 64f }
            elevation = 18f
        }
        heroi.addView(texto("DE PLANTÃO", 13f, Color.parseColor("#FBEBC2"), true)
            .apply { letterSpacing = 0.2f })
        val numero = texto("0", 84f, Color.WHITE, true); heroi.addView(numero)
        heroi.addView(texto("barradas hoje", 16f, Color.parseColor("#DDF0E9")))
        heroi.addView(texto("▬▬▬▬▬▬▬▬▬▬  cancela abaixada", 15f,
            Color.parseColor("#E8A317"), true).apply { setPadding(0, 18, 0, 0) })
        heroi.addView(texto(
            if (hist.isEmpty()) "Portaria tranquila. Quando o spam tentar, aparece aqui com o motivo."
            else "Tentativas barradas ficam registradas no histórico.",
            16f, Color.parseColor("#DDF0E9")).apply { setPadding(0, 14, 0, 0) })
        conteudo.addView(heroi)
        if (hoje > 0) thread {
            for (n in 0..hoje) { runOnUiThread { numero.text = n.toString() }
                Thread.sleep(600L / hoje) }
        }
        conteudo.addView(botao("Ativar proteção", verde, Color.WHITE) { ativarProtecao() })
        val grade = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        grade.addView(botao("Abrir porteira 10 min", Color.WHITE, tinta) {
            p.edit().putLong("liberado_ate", System.currentTimeMillis() + 10 * 60 * 1000L).apply()
            aviso("Porteira aberta por 10 minutos")
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = 12 } })
        grade.addView(botao("Modo foco 1 hora", Color.WHITE, tinta) {
            p.edit().putLong("foco_ate", System.currentTimeMillis() + 60 * 60 * 1000L).apply()
            aviso("Modo foco ligado por 1 hora")
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = 12 } })
        conteudo.addView(grade)
        atualizar()
    }

    private fun abaHistorico() {
        cabecalho("Histórico", "Quem tentou ligar e foi barrado, com o motivo.")
        val hist = (prefs().getStringSet("historico", emptySet()) ?: emptySet()).sortedDescending()
        if (hist.isEmpty()) {
            val c = cartao()
            c.addView(texto("Nenhum spam tentou ainda.", 18f, tinta, true))
            c.addView(texto("Quando alguém for barrado, aparece aqui com hora e motivo.",
                16f, secundario).apply { setPadding(0, 8, 0, 0) })
            conteudo.addView(c)
        } else hist.take(50).forEach { item ->
            val c = cartao()
            c.addView(texto(item.substringAfter("|").ifEmpty { "Número oculto" }, 19f, tinta, true))
            c.addView(texto("Barrado pela portaria", 15f, secundario))
            conteudo.addView(c)
        }
    }

    private fun abaListas() {
        cabecalho("Listas", "Quem sempre cai, quem sempre passa e prefixos barrados.")
        val p = prefs()
        fun secao(titulo: String, explicacao: String, chave: String, padrao: Set<String>) {
            val c = cartao()
            c.addView(texto(titulo, 20f, tinta, true))
            c.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, 6, 0, 16) })
            val itens = p.getStringSet(chave, padrao) ?: padrao
            if (itens.isEmpty()) c.addView(texto("Nada aqui ainda.", 16f, secundario))
            else itens.sorted().forEach { c.addView(texto(it, 18f, tinta).apply { setPadding(0, 10, 0, 10) }) }
            val campo = EditText(this).apply {
                hint = "Adicionar número ou prefixo"; textSize = 16f
                inputType = android.text.InputType.TYPE_CLASS_PHONE
            }
            c.addView(campo)
            c.addView(botao("Adicionar", verde, Color.WHITE) {
                val v = campo.text.toString().trim()
                if (v.isNotEmpty()) {
                    val novo = (p.getStringSet(chave, padrao) ?: padrao).toMutableSet()
                    novo.add(v); p.edit().putStringSet(chave, novo).apply()
                    aviso("Adicionado à lista"); mostrarAba(2)
                }
            })
            conteudo.addView(c)
        }
        secao("Barrados", "Estes números nunca tocam.", "numeros", emptySet())
        secao("VIP", "Passam sempre, mesmo no modo foco e à noite.", "vip", emptySet())
        secao("Prefixos", "Todo número começando assim cai. 0800 e 0300 já vêm de fábrica.",
            "prefixos", setOf("0800", "0300"))
    }

    private fun abaRegras() {
        cabecalho("Regras", "Cada função explicada. Ligue só o que fizer sentido pra você.")
        val p = prefs()
        fun regra(titulo: String, explicacao: String, chave: String, padrao: Boolean) {
            val c = cartao()
            val linha = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            textos.addView(texto(titulo, 18f, tinta, true))
            textos.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, 6, 24, 0) })
            linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
            linha.addView(Switch(this).apply {
                isChecked = p.getBoolean(chave, padrao)
                trackTintList = android.content.res.ColorStateList.valueOf(verde)
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                setOnCheckedChangeListener { _, v -> p.edit().putBoolean(chave, v).apply() }
            })
            c.addView(linha); conteudo.addView(c)
        }
        regra("Só contatos podem me ligar",
            "Quem não está na agenda cai direto, sem tocar. Cuidado: entregador e banco também caem.",
            "so_contatos", false)
        regra("Bloquear números ocultos",
            "Ligação sem número não toca. Quem se esconde, não entra.", "ocultos", true)
        regra("Permitir repetidas",
            "Se o mesmo número ligar 2x em 5 minutos, na segunda toca. Pode ser emergência.",
            "repetidas", true)
        regra("Silêncio à noite", "Das 22h às 7h só contatos e VIP passam.",
            "silencio_noite", false)
        regra("Botão de pânico", "Barra todo mundo que não é contato, até você desligar.",
            "panico", false)
    }

    private fun ativarProtecao() {
        try {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 1)
            } else aviso("Proteção já ativa")
        } catch (e: Exception) { aviso("Não consegui ativar aqui") }
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun atualizar() {
        val versaoAtual = 12 // versao 1.2
        val aviso = texto("Procurando atualização...", 14f, secundario)
        conteudo.addView(aviso)
        thread {
            try {
                val json = URL("https://api.github.com/repos/Infinity669/bloqueia-chamadas/releases/latest").readText()
                val tag = Regex("tag_name[^0-9]*v?(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull() ?: versaoAtual
                val link = Regex("browser_download_url[^h]*(https[^\"]+apk)").find(json)?.groupValues?.get(1)
                runOnUiThread {
                    if (tag > versaoAtual && link != null) {
                        aviso.text = "Nova versão disponível. Toque para atualizar."
                        aviso.setTextColor(verde)
                        aviso.setOnClickListener {
                            aviso.text = "Baixando atualização..."
                            thread {
                                try {
                                    val arquivo = java.io.File(cacheDir, "atualizacao.apk")
                                    URL(link).openStream().use { entrada ->
                                        arquivo.outputStream().use { entrada.copyTo(it) }
                                    }
                                    val uri = Uri.fromFile(arquivo)
                                    runOnUiThread {
                                        aviso.text = "Download pronto. Toque para instalar."
                                        startActivity(Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, "application/vnd.android.package-archive")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        })
                                    }
                                } catch (e: Exception) {
                                    runOnUiThread { aviso.text = "Falhou o download. Tenta de novo." }
                                }
                            }
                        }
                    } else aviso.text = "Você está na versão mais nova, 1.2."
                }
            } catch (e: Exception) {
                runOnUiThread { aviso.text = "Sem conexão para procurar atualização." }
            }
        }
    }
}
