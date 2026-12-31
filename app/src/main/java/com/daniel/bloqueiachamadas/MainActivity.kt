package com.daniel.bloqueiachamadas

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

/** Cancela de portaria desenhada em Canvas: poste, pivô e braço listrado âmbar/osso. */
class CancelaView(ctx: Context, anguloInicial: Float) : View(ctx) {
    var angulo = anguloInicial
        set(v) { field = v; invalidate() }
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ambar = Color.parseColor("#E8A317")
    private val osso = Color.parseColor("#F7F4EE")
    private val petroleo = Color.parseColor("#0B3B3A")

    fun animarPara(alvo: Float) {
        ValueAnimator.ofFloat(angulo, alvo).apply {
            duration = 560
            interpolator = OvershootInterpolator(1.4f)
            addUpdateListener { angulo = it.animatedValue as Float }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) {
        val largura = MeasureSpec.getSize(w)
        setMeasuredDimension(largura, (largura * 0.34f).toInt().coerceIn(120, 300))
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        val baseY = height - 14f * dens
        val pivoX = 34f * dens
        val pivoY = baseY - 34f * dens
        // chão
        tinta.color = Color.argb(70, 247, 244, 238)
        tinta.strokeWidth = 3f * dens; tinta.style = Paint.Style.STROKE
        c.drawLine(8f * dens, baseY, width - 8f * dens, baseY, tinta)
        // poste da guarita
        tinta.style = Paint.Style.FILL; tinta.color = petroleo
        c.drawRoundRect(RectF(pivoX - 13f * dens, pivoY - 6f * dens,
            pivoX + 13f * dens, baseY), 6f * dens, 6f * dens, tinta)
        tinta.color = ambar
        c.drawRoundRect(RectF(pivoX - 17f * dens, pivoY - 20f * dens,
            pivoX + 17f * dens, pivoY - 4f * dens), 5f * dens, 5f * dens, tinta)
        // apoio do outro lado
        val apoioX = width - 30f * dens
        tinta.color = petroleo
        c.drawRoundRect(RectF(apoioX - 7f * dens, pivoY + 2f * dens,
            apoioX + 7f * dens, baseY), 5f * dens, 5f * dens, tinta)
        // braço listrado, girando no pivô (0 = abaixada, 38 = levantada)
        val comprimento = width - pivoX - 26f * dens
        val alturaBraco = 17f * dens
        c.save()
        c.rotate(-angulo, pivoX, pivoY)
        val segmentos = 7
        val seg = comprimento / segmentos
        for (i in 0 until segmentos) {
            tinta.color = if (i % 2 == 0) ambar else osso
            val esquerda = pivoX + i * seg
            val raio = if (i == segmentos - 1) alturaBraco / 2 else 0f
            c.drawRoundRect(RectF(esquerda, pivoY - alturaBraco / 2,
                esquerda + seg + 1f, pivoY + alturaBraco / 2), raio, raio, tinta)
        }
        c.restore()
        // pivô
        tinta.color = osso
        c.drawCircle(pivoX, pivoY, 10f * dens, tinta)
        tinta.color = petroleo
        c.drawCircle(pivoX, pivoY, 5f * dens, tinta)
    }
}

/** Ícone de linha próprio dentro de quadradinho pastel. */
class IconeView(ctx: Context, private val tipo: String, fundoCor: Int,
                private val traco: Int) : View(ctx) {
    private val fundoCor = fundoCor
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = (48 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(d, d)
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        p.style = Paint.Style.FILL; p.color = fundoCor
        c.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()),
            14f * dens, 14f * dens, p)
        p.style = Paint.Style.STROKE; p.color = traco; p.strokeWidth = 2.2f * dens
        val cx = width / 2f; val cy = height / 2f; val u = 7f * dens
        when (tipo) {
            "contatos" -> {
                c.drawCircle(cx, cy - u * 0.55f, u * 0.55f, p)
                val caminho = Path().apply {
                    moveTo(cx - u * 1.15f, cy + u * 1.25f)
                    quadTo(cx, cy - u * 0.1f, cx + u * 1.15f, cy + u * 1.25f)
                }
                c.drawPath(caminho, p)
            }
            "oculto" -> {
                val olho = Path().apply {
                    moveTo(cx - u * 1.5f, cy)
                    quadTo(cx, cy - u * 1.5f, cx + u * 1.5f, cy)
                    quadTo(cx, cy + u * 1.5f, cx - u * 1.5f, cy)
                }
                c.drawPath(olho, p)
                c.drawCircle(cx, cy, u * 0.42f, p)
                c.drawLine(cx - u * 1.4f, cy + u * 1.4f, cx + u * 1.4f, cy - u * 1.4f, p)
            }
            "repetidas" -> {
                c.drawArc(RectF(cx - u * 1.25f, cy - u * 1.25f, cx + u * 1.25f, cy + u * 1.25f),
                    -40f, 290f, false, p)
                val seta = Path().apply {
                    moveTo(cx + u * 1.25f, cy - u * 1.55f)
                    lineTo(cx + u * 1.3f, cy - u * 0.55f)
                    lineTo(cx + u * 0.45f, cy - u * 0.95f)
                }
                c.drawPath(seta, p)
            }
            "noite" -> {
                val lua = Path().apply {
                    moveTo(cx + u * 0.9f, cy - u * 1.35f)
                    quadTo(cx - u * 1.5f, cy - u * 0.4f, cx - u * 0.75f, cy + u * 0.85f)
                    quadTo(cx - u * 0.25f, cy + u * 1.55f, cx + u * 1.05f, cy + u * 1.15f)
                    quadTo(cx - u * 0.15f, cy + u * 0.35f, cx + u * 0.9f, cy - u * 1.35f)
                }
                c.drawPath(lua, p)
            }
            "panico" -> {
                c.drawArc(RectF(cx - u * 1.05f, cy - u * 0.9f, cx + u * 1.05f, cy + u * 1.2f),
                    180f, 180f, false, p)
                c.drawLine(cx - u * 1.35f, cy + u * 1.2f, cx + u * 1.35f, cy + u * 1.2f, p)
                for (a in listOf(-55f, 0f, 55f)) {
                    val rad = Math.toRadians(a.toDouble() - 90)
                    c.drawLine(cx + (cos(rad) * u * 1.45f).toFloat(),
                        cy + u * 0.15f + (sin(rad) * u * 1.45f).toFloat(),
                        cx + (cos(rad) * u * 1.85f).toFloat(),
                        cy + u * 0.15f + (sin(rad) * u * 1.85f).toFloat(), p)
                }
            }
            "porteira" -> {
                c.drawLine(cx - u * 1.4f, cy + u * 1.3f, cx - u * 1.4f, cy - u * 0.2f, p)
                c.drawLine(cx - u * 1.4f, cy + u * 0.45f, cx + u * 1.45f, cy - u * 1.25f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx - u * 1.4f, cy + u * 0.45f, u * 0.28f, p)
            }
            "foco" -> {
                c.drawCircle(cx, cy, u * 1.3f, p)
                c.drawCircle(cx, cy, u * 0.35f, p)
            }
            "som" -> {
                val alto = Path().apply {
                    moveTo(cx - u * 1.3f, cy - u * 0.45f); lineTo(cx - u * 0.55f, cy - u * 0.45f)
                    lineTo(cx + u * 0.35f, cy - u * 1.25f); lineTo(cx + u * 0.35f, cy + u * 1.25f)
                    lineTo(cx - u * 0.55f, cy + u * 0.45f); lineTo(cx - u * 1.3f, cy + u * 0.45f)
                    close()
                }
                c.drawPath(alto, p)
                c.drawArc(RectF(cx - u * 0.1f, cy - u * 0.85f, cx + u * 1.5f, cy + u * 0.85f),
                    -55f, 110f, false, p)
            }
            else -> { // vibracao
                c.drawRoundRect(RectF(cx - u * 0.62f, cy - u * 1.3f, cx + u * 0.62f, cy + u * 1.3f),
                    u * 0.3f, u * 0.3f, p)
                c.drawLine(cx - u * 1.25f, cy - u * 0.7f, cx - u * 1.25f, cy + u * 0.7f, p)
                c.drawLine(cx + u * 1.25f, cy - u * 0.7f, cx + u * 1.25f, cy + u * 0.7f, p)
            }
        }
    }
}

/** Mini gráfico de barras dos últimos 7 dias, com crescimento animado. */
class SemanaView(ctx: Context, private val valores: IntArray,
                 private val rotulos: List<String>) : View(ctx) {
    var progresso = 0f
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun animar() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 750; interpolator = DecelerateInterpolator()
            addUpdateListener { progresso = it.animatedValue as Float }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w),
            (86 * resources.displayMetrics.density).toInt())
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        val maximo = (valores.maxOrNull() ?: 0).coerceAtLeast(1)
        val areaBarra = height - 24f * dens
        val passo = width / 7f
        val larguraBarra = passo * 0.48f
        p.textAlign = Paint.Align.CENTER
        for (i in 0 until 7) {
            val cx = passo * i + passo / 2
            val alturaTotal = (valores[i].toFloat() / maximo) * (areaBarra - 16f * dens)
            val altura = (alturaTotal * progresso).coerceAtLeast(4f * dens)
            p.style = Paint.Style.FILL
            p.color = if (i == 6) Color.parseColor("#E8A317")
                      else Color.argb(190, 221, 240, 233)
            c.drawRoundRect(RectF(cx - larguraBarra / 2, areaBarra - altura,
                cx + larguraBarra / 2, areaBarra), 6f * dens, 6f * dens, p)
            if (valores[i] > 0) {
                p.color = Color.WHITE; p.textSize = 11f * dens
                p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                c.drawText(valores[i].toString(), cx, areaBarra - altura - 5f * dens, p)
            }
            p.color = Color.argb(200, 221, 240, 233); p.textSize = 11f * dens
            p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            c.drawText(rotulos[i], cx, height - 6f * dens, p)
        }
    }
}

class MainActivity : Activity() {
    // paleta resolvida no onCreate conforme o modo escuro
    private var escuro = false
    private var fundo = Color.parseColor("#F7F4EE")
    private var superficie = Color.WHITE
    private var tinta = Color.parseColor("#0E2A2E")
    private var verde = Color.parseColor("#0E7C66")
    private var verdeEscuro = Color.parseColor("#0A5F4F")
    private var ativoBg = Color.parseColor("#DDF0E9")
    private val ambar = Color.parseColor("#E8A317")
    private var vermelho = Color.parseColor("#C0392B")
    private var bordaBotao = Color.parseColor("#8A7F63")
    private var secundario = Color.parseColor("#5C6B6A")
    private var borda = Color.parseColor("#E6E0D4")
    private var buscaListas = ""
    private var abaAtual = 0
    private lateinit var conteudo: LinearLayout
    private lateinit var barraAbas: LinearLayout
    private var sons: SoundPool? = null
    private val somIds = mutableMapOf<String, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        escuro = prefs().getBoolean("tema_escuro",
            (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES)
        if (escuro) {
            fundo = Color.parseColor("#10181A")
            superficie = Color.parseColor("#182224")
            tinta = Color.parseColor("#F0EDE4")
            verde = Color.parseColor("#0E7C66") // branco em cima: 5,13:1 (era 3,74:1)
            vermelho = Color.parseColor("#FF8A7A")
            bordaBotao = Color.parseColor("#6E858C")
            verdeEscuro = Color.parseColor("#7FD8C0")
            ativoBg = Color.parseColor("#16453A")
            secundario = Color.parseColor("#A8B5B2")
            borda = Color.parseColor("#2A383A")
        }
        prepararSons()
        WidgetPorteiro.atualizarTodos(this)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(fundo)
        }
        val rolagem = ScrollView(this)
        conteudo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(24), dp(20), dp(18))
        }
        rolagem.addView(conteudo)
        raiz.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
        barraAbas = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(superficie)
            setPadding(dp(8), dp(8), dp(8), dp(14)); elevation = dp(8).toFloat()
        }
        raiz.addView(barraAbas)
        setContentView(raiz)
        desenharAbas()
        if (!prefs().getBoolean("onboarding_visto", false)) mostrarOnboarding()
        else mostrarAba(0)
    }

    override fun onDestroy() { sons?.release(); super.onDestroy() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun prefs() = getSharedPreferences("bloqueio", Context.MODE_PRIVATE)

    private fun prepararSons() {
        try {
            val pool = SoundPool.Builder().setMaxStreams(3)
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build()
            for (nome in listOf("tick", "cancela", "carimbo")) {
                val id = resources.getIdentifier(nome, "raw", packageName)
                if (id != 0) somIds[nome] = pool.load(this, id, 1)
            }
            sons = pool
        } catch (e: Exception) { sons = null }
    }

    private fun tocarSom(nome: String) {
        if (!prefs().getBoolean("sons", true)) return
        somIds[nome]?.let { sons?.play(it, 0.5f, 0.5f, 1, 0, 1f) }
    }

    private fun vibrar(ms: Long = 18) {
        if (!prefs().getBoolean("vibracao", true)) return
        try {
            getSystemService(Vibrator::class.java)
                ?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) { }
    }

    private fun texto(t: String, tam: Float, cor: Int, negrito: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = tam; setTextColor(cor)
            if (negrito) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setLineSpacing(0f, 1.25f)
        }

    private fun cartao(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18))
        background = GradientDrawable().apply {
            setColor(superficie); cornerRadius = dp(22).toFloat(); setStroke(2, borda)
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
    }

    private fun botao(rotulo: String, fundoCor: Int, corTexto: Int, acao: () -> Unit) =
        Button(this).apply {
            text = rotulo; textSize = 17f; isAllCaps = false
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(fundoCor); cornerRadius = dp(18).toFloat()
                // botao secundario sobre cartao/folha da mesma cor sumia (1,00:1);
                // contorno forte separa do fundo nos temas claro e escuro
                if (fundoCor == superficie) setStroke(dp(1) + 1, bordaBotao)
            }
            setTextColor(corTexto); setPadding(0, dp(15), 0, dp(15))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
            setOnClickListener { v ->
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                    .withEndAction {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(OvershootInterpolator(2f)).start()
                    }.start()
                vibrar(); acao()
            }
        }

    private fun desenharAbas() {
        barraAbas.removeAllViews()
        listOf("⌂ Portaria", "◷ Histórico", "☰ Listas", "⚙ Regras").forEachIndexed { i, nome ->
            val ativo = i == abaAtual
            barraAbas.addView(Button(this).apply {
                text = nome; textSize = 14f; isAllCaps = false
                typeface = Typeface.create("sans-serif",
                    if (ativo) Typeface.BOLD else Typeface.NORMAL)
                background = GradientDrawable().apply {
                    setColor(if (ativo) verde else Color.TRANSPARENT); cornerRadius = 999f
                }
                setTextColor(if (ativo) Color.WHITE else secundario)
                setPadding(0, dp(11), 0, dp(11))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setOnClickListener { if (i != abaAtual) { tocarSom("tick"); mostrarAba(i) } }
            })
        }
    }

    private fun mostrarAba(i: Int) {
        abaAtual = i; desenharAbas(); conteudo.removeAllViews()
        conteudo.alpha = 0f; conteudo.translationY = dp(16).toFloat()
        conteudo.animate().alpha(1f).translationY(0f).setDuration(380)
            .setInterpolator(DecelerateInterpolator()).start()
        when (i) { 0 -> abaPortaria(); 1 -> abaHistorico(); 2 -> abaListas(); else -> abaRegras() }
    }

    private fun cabecalho(titulo: String, subtitulo: String) {
        conteudo.addView(texto(titulo, 29f, tinta, true))
        conteudo.addView(texto(subtitulo, 16f, secundario).apply {
            setPadding(0, dp(4), 0, dp(18))
        })
    }

    private fun historico(): List<Triple<Long, String, String>> =
        (prefs().getStringSet("historico", emptySet()) ?: emptySet()).map { item ->
            val partes = item.split("|")
            Triple(partes.getOrNull(0)?.toLongOrNull() ?: 0L,
                partes.getOrNull(1) ?: "", partes.getOrNull(2) ?: "")
        }.sortedByDescending { it.first }

    private fun abaPortaria() {
        val p = prefs()
        val hist = historico()
        val agora = System.currentTimeMillis()
        val hoje = hist.count { agora - it.first < 24 * 60 * 60 * 1000L }
        val porteiraAberta = agora < p.getLong("liberado_ate", 0L)
        val emFoco = agora < p.getLong("foco_ate", 0L)
        val panico = p.getBoolean("panico", false)

        cabecalho("Porteiro", "Menos spam. Você decide quem passa.")

        val heroi = cartao().apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#0B3B3A"), verde)).apply {
                cornerRadius = dp(28).toFloat()
            }
            elevation = dp(6).toFloat()
        }
        val (selo, corSelo) = when {
            panico -> "BLOQUEIO TOTAL" to Color.parseColor("#F8E3DF")
            porteiraAberta -> "PORTEIRA ABERTA" to Color.parseColor("#FBEBC2")
            emFoco -> "MODO FOCO" to Color.parseColor("#FBEBC2")
            else -> "DE PLANTÃO" to Color.parseColor("#FBEBC2")
        }
        val topoHeroi = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val colunaNumero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        colunaNumero.addView(texto(selo, 13f, corSelo, true).apply { letterSpacing = 0.2f })
        val numero = texto("0", 76f, Color.WHITE, true).apply {
            fontFeatureSettings = "tnum"
        }
        colunaNumero.addView(numero)
        colunaNumero.addView(texto("barradas hoje", 16f, Color.parseColor("#DDF0E9")))
        topoHeroi.addView(colunaNumero, LinearLayout.LayoutParams(0, -2, 1f))
        val pose = when {
            panico -> "panico"
            porteiraAberta -> "aberta"
            emFoco -> "foco"
            else -> "plantao"
        }
        val mascote = MascoteView(this, pose)
        topoHeroi.addView(mascote, LinearLayout.LayoutParams(dp(118), dp(118)))
        mascote.post { mascote.animar() }
        heroi.addView(topoHeroi)
        val cancela = CancelaView(this, if (porteiraAberta) 0f else 38f)
        heroi.addView(cancela)
        cancela.post { cancela.animarPara(if (porteiraAberta) 38f else 0f) }
        heroi.addView(texto(
            when {
                panico -> "Pânico ligado: só contatos e VIP passam."
                porteiraAberta -> "Todo mundo passa por enquanto. A cancela desce sozinha ao acabar o tempo."
                emFoco -> "Foco ligado: só contatos e VIP passam."
                hist.isEmpty() -> "Portaria tranquila. Quando o spam tentar, aparece aqui com o motivo."
                else -> "Tentativas barradas ficam registradas no histórico."
            },
            16f, Color.parseColor("#DDF0E9")).apply { setPadding(0, dp(6), 0, dp(10)) })
        // gráfico da semana
        val cal = Calendar.getInstance()
        val valores = IntArray(7); val rotulos = mutableListOf<String>()
        val letras = listOf("D", "S", "T", "Q", "Q", "S", "S")
        for (i in 6 downTo 0) {
            val dia = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -i)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val inicio = dia.timeInMillis
            valores[6 - i] = hist.count { it.first in inicio until inicio + 24 * 60 * 60 * 1000L }
            rotulos.add(letras[dia.get(Calendar.DAY_OF_WEEK) - 1])
        }
        heroi.addView(texto("ÚLTIMOS 7 DIAS", 11f, Color.parseColor("#DDF0E9"), true)
            .apply { letterSpacing = 0.18f })
        val semana = SemanaView(this, valores, rotulos)
        heroi.addView(semana)
        semana.post { semana.animar() }
        conteudo.addView(heroi)

        if (hoje > 0) thread {
            for (n in 0..hoje) { runOnUiThread { numero.text = n.toString() }
                Thread.sleep((600L / hoje).coerceAtLeast(16)) }
        }

        conteudo.addView(botao("Ativar proteção", verde, Color.WHITE) {
            tocarSom("carimbo"); ativarProtecao()
        })

        // tiles de ação rápida 2x2
        fun tile(tipo: String, titulo: String, subtitulo: String, ativo: Boolean,
                 fundoIcone: Int, corIcone: Int, acao: () -> Unit): LinearLayout {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16))
                background = GradientDrawable().apply {
                    setColor(if (ativo) ativoBg else superficie)
                    cornerRadius = dp(20).toFloat()
                    setStroke(if (ativo) 3 else 2, if (ativo) verde else borda)
                }
                isClickable = true; isFocusable = true
                setOnClickListener { v ->
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                        .withEndAction {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(OvershootInterpolator(2f)).start()
                        }.start()
                    vibrar(); acao()
                }
            }
            t.addView(IconeView(this, tipo, fundoIcone, corIcone))
            t.addView(texto(titulo, 17f, tinta, true).apply { setPadding(0, dp(10), 0, 0) })
            t.addView(texto(subtitulo, 14f, if (ativo) verdeEscuro else secundario))
            return t
        }
        fun restante(ate: Long): String {
            val min = ((ate - agora) / 60000).coerceAtLeast(1)
            return if (min >= 60) "faltam ${min / 60}h${if (min % 60 > 0) " ${min % 60}min" else ""}"
                   else "faltam $min min"
        }
        val linha1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linha1.addView(tile("porteira", "Abrir porteira",
            if (porteiraAberta) restante(p.getLong("liberado_ate", 0L)) + " · toque p/ fechar"
            else "10 min, todo mundo passa", porteiraAberta,
            Color.parseColor("#FBEBC2"), Color.parseColor("#9A6B00")) {
            if (porteiraAberta) {
                p.edit().putLong("liberado_ate", 0L).apply()
                tocarSom("cancela"); aviso("Porteira fechada")
            } else {
                p.edit().putLong("liberado_ate", agora + 10 * 60 * 1000L).apply()
                tocarSom("cancela"); aviso("Porteira aberta por 10 minutos")
            }
            mostrarAba(0)
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            .apply { rightMargin = dp(6); bottomMargin = dp(12) } })
        linha1.addView(tile("foco", "Modo foco",
            if (emFoco) restante(p.getLong("foco_ate", 0L)) + " · toque p/ encerrar"
            else "1 hora, só contatos", emFoco,
            Color.parseColor("#DDF0E9"), Color.parseColor("#0A5F4F")) {
            if (emFoco) {
                p.edit().putLong("foco_ate", 0L).apply(); aviso("Modo foco encerrado")
            } else {
                p.edit().putLong("foco_ate", agora + 60 * 60 * 1000L).apply()
                tocarSom("tick"); aviso("Modo foco ligado por 1 hora")
            }
            mostrarAba(0)
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            .apply { leftMargin = dp(6); bottomMargin = dp(12) } })
        conteudo.addView(linha1)

        val noite = p.getBoolean("silencio_noite", false)
        val linha2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linha2.addView(tile("noite", "Silêncio à noite",
            if (noite) "ligado · 22h às 7h" else "22h às 7h, só contatos", noite,
            Color.parseColor("#DCE8EC"), Color.parseColor("#0E2A2E")) {
            p.edit().putBoolean("silencio_noite", !noite).apply(); tocarSom("tick")
            aviso(if (!noite) "Silêncio à noite ligado" else "Silêncio à noite desligado")
            mostrarAba(0)
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            .apply { rightMargin = dp(6); bottomMargin = dp(12) } })
        linha2.addView(tile("panico", "Pânico",
            if (panico) "ligado · toque p/ desligar" else "barra todo não-contato", panico,
            Color.parseColor("#F8E3DF"), Color.parseColor("#C0392B")) {
            p.edit().putBoolean("panico", !panico).apply()
            tocarSom(if (!panico) "carimbo" else "tick"); vibrar(40)
            aviso(if (!panico) "Pânico ligado" else "Pânico desligado")
            mostrarAba(0)
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            .apply { leftMargin = dp(6); bottomMargin = dp(12) } })
        conteudo.addView(linha2)

        atualizar()
    }

    private fun etiquetaMotivo(motivo: String, numero: String): Pair<String, Pair<Int, Int>> {
        val m = motivo.ifEmpty {
            when {
                numero.filter { it.isDigit() }.isEmpty() -> "oculto"
                numero.filter { it.isDigit() }.removePrefix("55")
                    .let { it.startsWith("0800") || it.startsWith("0300") } -> "prefixo"
                else -> "barrado"
            }
        }
        return when (m) {
            "oculto" -> "Oculto" to (Color.parseColor("#FBEBC2") to Color.parseColor("#7A5600"))
            "prefixo" -> "Prefixo de spam" to (Color.parseColor("#DDF0E9") to Color.parseColor("#0A5F4F"))
            "so_contatos" -> "Fora dos contatos" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "insistente" -> "Insistente" to (Color.parseColor("#F8E3DF") to Color.parseColor("#C0392B"))
            "panico" -> "Pânico" to (Color.parseColor("#F8E3DF") to Color.parseColor("#C0392B"))
            "foco" -> "Modo foco" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "noite" -> "Silêncio à noite" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "lista" -> "Lista de barrados" to (Color.parseColor("#F8E3DF") to Color.parseColor("#C0392B"))
            else -> "Barrado" to (Color.parseColor("#F1EAD9") to Color.parseColor("#0E2A2E"))
        }
    }

    private fun abaHistorico() {
        cabecalho("Histórico", "Quem tentou ligar e foi barrado, com o motivo.")
        val hist = historico()
        if (hist.isEmpty()) {
            val c = cartao().apply { gravity = Gravity.CENTER_HORIZONTAL }
            val dormindo = MascoteView(this, "dormindo")
            c.addView(dormindo, LinearLayout.LayoutParams(dp(130), dp(130)))
            dormindo.post { dormindo.animar() }
            c.addView(texto("Nenhum spam tentou ainda.", 18f, tinta, true))
            c.addView(texto("Quando alguém for barrado, aparece aqui com hora e motivo. A guarita segue de olho.",
                16f, secundario).apply { setPadding(0, dp(6), 0, 0) })
            conteudo.addView(c)
        } else {
            val formato = SimpleDateFormat("dd/MM 'às' HH:mm", Locale("pt", "BR"))
            hist.take(50).forEach { (quando, numero, motivo) ->
                val c = cartao()
                val linha = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                }
                val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                textos.addView(texto(numero.ifEmpty { "Número oculto" }, 18f, tinta, true))
                textos.addView(texto(
                    if (quando > 0) formato.format(java.util.Date(quando)) else "horário desconhecido",
                    14f, secundario))
                linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
                val (rotulo, cores) = etiquetaMotivo(motivo, numero)
                linha.addView(texto(rotulo, 12f, cores.second, true).apply {
                    background = GradientDrawable().apply {
                        setColor(cores.first); cornerRadius = dp(8).toFloat()
                    }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                })
                c.addView(linha)
                c.isClickable = true; c.isFocusable = true
                c.setOnClickListener { tocarSom("tick"); folhaHistorico(quando, numero, motivo) }
                conteudo.addView(c)
            }
            conteudo.addView(texto("Toque numa chamada para permitir ou barrar sempre.",
                14f, secundario).apply { setPadding(0, dp(2), 0, dp(10)) })
        }
    }

    private fun abaListas() {
        cabecalho("Listas", "Quem sempre cai, quem sempre passa e prefixos barrados.")
        val p = prefs()
        val busca = EditText(this).apply {
            hint = "Buscar nas listas"; textSize = 16f
            setTextColor(tinta); setHintTextColor(secundario)
            setText(buscaListas); setSelection(text.length)
            background = GradientDrawable().apply {
                setColor(superficie); cornerRadius = dp(16).toFloat(); setStroke(2, borda)
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        }
        conteudo.addView(busca)
        val area = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        conteudo.addView(area)

        fun desenharSecoes() {
            area.removeAllViews()
            val termo = buscaListas.trim()
            fun secao(titulo: String, explicacao: String, chave: String, padrao: Set<String>) {
                val todos = (p.getStringSet(chave, padrao) ?: padrao).sorted()
                val itens = if (termo.isEmpty()) todos
                    else todos.filter { it.contains(termo, ignoreCase = true) }
                if (termo.isNotEmpty() && itens.isEmpty()) return
                val c = cartao()
                c.addView(texto("$titulo (${todos.size})", 20f, tinta, true))
                c.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(4), 0, dp(10)) })
                if (itens.isEmpty()) c.addView(texto("Nada aqui ainda.", 16f, secundario))
                else itens.forEach { item ->
                    val linha = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    }
                    linha.addView(texto(item, 18f, tinta).apply { setPadding(0, dp(7), 0, dp(7)) },
                        LinearLayout.LayoutParams(0, -2, 1f))
                    linha.addView(texto("remover", 14f, vermelho, true).apply {
                        setPadding(dp(12), dp(8), dp(4), dp(8))
                        setOnClickListener {
                            val novo = (p.getStringSet(chave, padrao) ?: padrao).toMutableSet()
                            novo.remove(item); p.edit().putStringSet(chave, novo).apply()
                            tocarSom("tick"); aviso("Removido de $titulo"); desenharSecoes()
                        }
                    })
                    c.addView(linha)
                }
                val campo = EditText(this).apply {
                    hint = "Adicionar número ou prefixo"; textSize = 16f
                    setTextColor(tinta); setHintTextColor(secundario)
                    inputType = android.text.InputType.TYPE_CLASS_PHONE
                }
                c.addView(campo)
                c.addView(botao("Adicionar", verde, Color.WHITE) {
                    val v = campo.text.toString().trim()
                    if (v.isNotEmpty()) {
                        val novo = (p.getStringSet(chave, padrao) ?: padrao).toMutableSet()
                        novo.add(v); p.edit().putStringSet(chave, novo).apply()
                        tocarSom("tick"); aviso("Adicionado à lista"); desenharSecoes()
                    }
                })
                area.addView(c)
            }
            secao("Barrados", "Estes números nunca tocam.", "numeros", emptySet())
            secao("VIP", "Passam sempre, mesmo no modo foco e à noite.", "vip", emptySet())
            secao("Prefixos", "Todo número começando assim cai. 0800 e 0300 já vêm de fábrica.",
                "prefixos", setOf("0800", "0300"))
            if (area.childCount == 0) {
                val c = cartao()
                c.addView(texto("Nada encontrado para \"$termo\".", 17f, tinta, true))
                c.addView(texto("Confira os dígitos ou limpe a busca.",
                    15f, secundario).apply { setPadding(0, dp(4), 0, 0) })
                area.addView(c)
            }
        }
        desenharSecoes()
        busca.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(t: Editable?) {
                buscaListas = t?.toString() ?: ""
                desenharSecoes()
            }
        })
    }

    private fun aplicarNivel(nivel: String) {
        val p = prefs()
        val e = p.edit().putString("nivel", nivel)
        when (nivel) {
            "leve" -> e.putBoolean("ocultos", true).putBoolean("so_contatos", false)
                .putBoolean("repetidas", true).putBoolean("silencio_noite", false)
                .putBoolean("panico", false)
            "trancado" -> e.putBoolean("ocultos", true).putBoolean("so_contatos", true)
                .putBoolean("repetidas", false)
            else -> {
                e.putBoolean("ocultos", true).putBoolean("so_contatos", false)
                    .putBoolean("repetidas", true)
                val prefixos = (p.getStringSet("prefixos", setOf("0800", "0300"))
                    ?: setOf("0800", "0300")).toMutableSet()
                prefixos.addAll(listOf("0800", "0300"))
                e.putStringSet("prefixos", prefixos)
            }
        }
        e.apply()
    }

    private fun abaRegras() {
        cabecalho("Regras", "Cada função explicada. Ligue só o que fizer sentido pra você.")
        val p = prefs()

        // nível de proteção
        val nivelAtual = p.getString("nivel", "equilibrado") ?: "equilibrado"
        conteudo.addView(texto("Nível de proteção", 19f, tinta, true)
            .apply { setPadding(0, 0, 0, dp(4)) })
        conteudo.addView(texto("Um toque e as regras se ajustam sozinhas. Dá pra refinar embaixo.",
            15f, secundario).apply { setPadding(0, 0, 0, dp(12)) })
        val niveis = listOf(
            Triple("leve", "Leve", "Só ocultos e sua lista. Quase nada escapa por engano."),
            Triple("equilibrado", "Equilibrado", "Ocultos, prefixos de spam e insistentes. Contatos passam."),
            Triple("trancado", "Trancado", "Só contatos e VIP ligam. O resto cai direto."))
        val linhaNiveis = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        niveis.forEachIndexed { idx, (chave, nome, _) ->
            val selecionado = chave == nivelAtual
            val caixa = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(14), dp(8), dp(14))
                background = GradientDrawable().apply {
                    setColor(if (selecionado) ativoBg else superficie)
                    cornerRadius = dp(18).toFloat()
                    setStroke(if (selecionado) 4 else 2, if (selecionado) verde else borda)
                }
                isClickable = true; isFocusable = true
                setOnClickListener {
                    aplicarNivel(chave); tocarSom("carimbo"); vibrar(30)
                    aviso("Nível $nome aplicado"); mostrarAba(3)
                }
            }
            caixa.addView(texto(when (chave) { "leve" -> "╱"; "trancado" -> "▬"; else -> "╲" },
                22f, if (selecionado) verdeEscuro
                     else if (escuro) ambar else Color.parseColor("#9A6B00"), true))
            caixa.addView(texto(nome, 16f, tinta, true))
            if (chave == "equilibrado") caixa.addView(
                texto("recomendado", 12f, verdeEscuro, true))
            linhaNiveis.addView(caixa, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (idx > 0) leftMargin = dp(6)
                if (idx < 2) rightMargin = dp(6)
                bottomMargin = dp(10)
            })
        }
        conteudo.addView(linhaNiveis)
        conteudo.addView(texto(niveis.first { it.first == nivelAtual }.third,
            15f, secundario).apply { setPadding(0, 0, 0, dp(18)) })

        fun regra(titulo: String, explicacao: String, chave: String, padrao: Boolean,
                  tipoIcone: String, fundoIcone: Int, corIcone: Int) {
            val c = cartao()
            val linha = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            linha.addView(IconeView(this, tipoIcone, fundoIcone, corIcone).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                    .apply { rightMargin = dp(14) }
            })
            val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            textos.addView(texto(titulo, 18f, tinta, true))
            textos.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(4), dp(12), 0) })
            linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
            linha.addView(Switch(this).apply {
                isChecked = p.getBoolean(chave, padrao)
                trackTintList = android.content.res.ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(verde,
                        if (escuro) Color.parseColor("#54686C")
                        else Color.parseColor("#9AA8A3")))
                thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                setOnCheckedChangeListener { _, v ->
                    p.edit().putBoolean(chave, v).apply(); tocarSom("tick"); vibrar()
                }
            })
            c.addView(linha); conteudo.addView(c)
        }
        regra("Só contatos podem me ligar",
            "Quem não está na agenda cai direto, sem tocar. Cuidado: entregador e banco também caem.",
            "so_contatos", false, "contatos",
            Color.parseColor("#DDF0E9"), Color.parseColor("#0A5F4F"))
        regra("Bloquear números ocultos",
            "Ligação sem número não toca. Quem se esconde, não entra.", "ocultos", true,
            "oculto", Color.parseColor("#E6E1F2"), Color.parseColor("#5B4A8A"))
        regra("Permitir repetidas",
            "Se o mesmo número ligar 2x em 5 minutos, na segunda toca. Pode ser emergência.",
            "repetidas", true, "repetidas",
            Color.parseColor("#FBEBC2"), Color.parseColor("#9A6B00"))
        regra("Silêncio à noite", "Das 22h às 7h só contatos e VIP passam.",
            "silencio_noite", false, "noite",
            Color.parseColor("#DCE8EC"), Color.parseColor("#0E2A2E"))
        regra("Botão de pânico", "Barra todo mundo que não é contato, até você desligar.",
            "panico", false, "panico",
            Color.parseColor("#F8E3DF"), Color.parseColor("#C0392B"))
        regra("Sons da portaria", "Clique de cancela e carimbo nas ações. Respeita o silencioso.",
            "sons", true, "som",
            Color.parseColor("#F1EAD9"), Color.parseColor("#0E2A2E"))
        regra("Vibração", "Toque curto de confirmação ao ligar e desligar regras.",
            "vibracao", true, "vibracao",
            Color.parseColor("#F1EAD9"), Color.parseColor("#0E2A2E"))
        regra("Modo escuro", "Guarita à noite: fundo escuro, mesmo verde de plantão.",
            "tema_escuro", escuro, "noite",
            Color.parseColor("#DCE8EC"), Color.parseColor("#0E2A2E"))
        // a regra acima grava a preferência; recria a tela para aplicar na hora
        conteudo.getChildAt(conteudo.childCount - 1).let { cartaoTema ->
            (cartaoTema as? LinearLayout)?.let { c ->
                (c.getChildAt(0) as? LinearLayout)?.let { linha ->
                    (linha.getChildAt(2) as? Switch)?.setOnCheckedChangeListener { _, v ->
                        p.edit().putBoolean("tema_escuro", v).apply()
                        tocarSom("tick"); vibrar(); recreate()
                    }
                }
            }
        }

        // backup das regras
        conteudo.addView(texto("Backup das regras", 19f, tinta, true)
            .apply { setPadding(0, dp(10), 0, dp(4)) })
        conteudo.addView(texto(
            "Exporte suas regras e listas num arquivo e importe em outro aparelho. O histórico não vai junto.",
            15f, secundario).apply { setPadding(0, 0, 0, dp(12)) })
        val linhaBackup = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linhaBackup.addView(botao("Exportar", verde, Color.WHITE) { exportarRegras() }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { rightMargin = dp(6) } })
        linhaBackup.addView(botao("Importar", superficie, tinta) { importarRegras() }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { leftMargin = dp(6) } })
        conteudo.addView(linhaBackup)

        conteudo.addView(texto("Tudo fica neste aparelho. Nenhum número sai daqui.",
            14f, secundario).apply { setPadding(0, dp(6), 0, dp(10)) })
    }

    /** Folha inferior ao tocar numa chamada barrada: permitir ou barrar sempre. */
    private fun folhaHistorico(quando: Long, numero: String, motivo: String) {
        val p = prefs()
        val dialogo = Dialog(this)
        val folha = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(14), dp(24), dp(24))
            background = GradientDrawable().apply {
                setColor(superficie)
                cornerRadii = floatArrayOf(dp(28).toFloat(), dp(28).toFloat(),
                    dp(28).toFloat(), dp(28).toFloat(), 0f, 0f, 0f, 0f)
            }
        }
        folha.addView(View(this).apply {
            background = GradientDrawable().apply {
                setColor(borda); cornerRadius = 999f
            }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(5)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16)
            }
        })
        folha.addView(texto(numero.ifEmpty { "Número oculto" }, 24f, tinta, true))
        val formato = SimpleDateFormat("dd/MM 'às' HH:mm", Locale("pt", "BR"))
        val (rotulo, _) = etiquetaMotivo(motivo, numero)
        folha.addView(texto(
            (if (quando > 0) formato.format(java.util.Date(quando)) + " · " else "") +
                "motivo: $rotulo",
            15f, secundario).apply { setPadding(0, dp(4), 0, dp(18)) })
        if (numero.filter { it.isDigit() }.isEmpty()) {
            folha.addView(texto(
                "Chamada sem número não dá pra colocar em lista. A regra de números ocultos cuida dela.",
                16f, secundario).apply { setPadding(0, 0, 0, dp(14)) })
        } else {
            folha.addView(botao("Permitir sempre", verde, Color.WHITE) {
                val vip = (p.getStringSet("vip", emptySet()) ?: emptySet()).toMutableSet()
                vip.add(numero)
                val barrados = (p.getStringSet("numeros", emptySet()) ?: emptySet()).toMutableSet()
                barrados.remove(numero)
                p.edit().putStringSet("vip", vip).putStringSet("numeros", barrados).apply()
                tocarSom("carimbo"); aviso("$numero agora é VIP e passa sempre")
                dialogo.dismiss()
            })
            folha.addView(botao("Barrar sempre", superficie, vermelho) {
                val barrados = (p.getStringSet("numeros", emptySet()) ?: emptySet()).toMutableSet()
                barrados.add(numero)
                val vip = (p.getStringSet("vip", emptySet()) ?: emptySet()).toMutableSet()
                vip.remove(numero)
                p.edit().putStringSet("numeros", barrados).putStringSet("vip", vip).apply()
                tocarSom("cancela"); vibrar(30); aviso("$numero entrou na lista de barrados")
                dialogo.dismiss()
            })
        }
        folha.addView(botao("Fechar", superficie, secundario) { dialogo.dismiss() })
        dialogo.setContentView(folha)
        dialogo.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setLayout(-1, -2)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(android.R.style.Animation_InputMethod)
        }
        dialogo.show()
    }

    // ---- exportar / importar regras (JSON via seletor de arquivos do Android) ----
    private fun regrasParaJson(): String {
        val p = prefs()
        val json = JSONObject()
        json.put("app", "porteiro-de-chamadas")
        json.put("versao_backup", 1)
        for (chave in listOf("ocultos", "so_contatos", "repetidas", "silencio_noite",
            "panico", "sons", "vibracao", "tema_escuro")) {
            if (p.contains(chave)) json.put(chave, p.getBoolean(chave, false))
        }
        json.put("nivel", p.getString("nivel", "equilibrado"))
        for (chave in listOf("numeros", "vip", "prefixos")) {
            val itens = p.getStringSet(chave, emptySet()) ?: emptySet()
            json.put(chave, JSONArray(itens.sorted()))
        }
        return json.toString(2)
    }

    private fun aplicarJsonRegras(textoJson: String): Boolean {
        return try {
            val json = JSONObject(textoJson)
            if (json.optString("app") != "porteiro-de-chamadas") return false
            val e = prefs().edit()
            for (chave in listOf("ocultos", "so_contatos", "repetidas", "silencio_noite",
                "panico", "sons", "vibracao", "tema_escuro")) {
                if (json.has(chave)) e.putBoolean(chave, json.optBoolean(chave))
            }
            if (json.has("nivel")) e.putString("nivel", json.optString("nivel", "equilibrado"))
            for (chave in listOf("numeros", "vip", "prefixos")) {
                val arr = json.optJSONArray(chave) ?: continue
                val itens = mutableSetOf<String>()
                for (i in 0 until arr.length()) itens.add(arr.optString(i))
                e.putStringSet(chave, itens)
            }
            e.apply()
            true
        } catch (ex: Exception) { false }
    }

    private fun exportarRegras() {
        try {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "porteiro-regras.json")
            }, 41)
        } catch (e: Exception) { aviso("Não consegui abrir o seletor de arquivos") }
    }

    private fun importarRegras() {
        try {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, 42)
        } catch (e: Exception) { aviso("Não consegui abrir o seletor de arquivos") }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        thread {
            try {
                if (requestCode == 41) {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(regrasParaJson().toByteArray(Charsets.UTF_8))
                    }
                    runOnUiThread { tocarSom("carimbo"); aviso("Regras exportadas") }
                } else if (requestCode == 42) {
                    val textoJson = contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText() ?: ""
                    val ok = aplicarJsonRegras(textoJson)
                    runOnUiThread {
                        if (ok) {
                            tocarSom("carimbo"); aviso("Regras importadas")
                            WidgetPorteiro.atualizarTodos(this)
                            recreate()
                        } else aviso("Esse arquivo não é um backup do Porteiro")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { aviso("Não consegui concluir. Tenta de novo.") }
            }
        }
    }

    /** Primeira abertura: checklist curto, sem carrossel, com "Agora não". */
    private fun mostrarOnboarding() {
        barraAbas.visibility = View.GONE
        conteudo.removeAllViews()
        conteudo.gravity = Gravity.CENTER_HORIZONTAL
        val mascote = MascoteView(this, "plantao")
        conteudo.addView(mascote, LinearLayout.LayoutParams(dp(170), dp(170)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        mascote.post { mascote.animar() }
        conteudo.addView(texto("Porteiro de Chamadas", 30f, tinta, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
        })
        conteudo.addView(texto("Menos spam. Você decide quem passa.\nTrês passos e a guarita abre.",
            16f, secundario).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(22))
        })

        fun passo(numeroPasso: String, titulo: String, explicacao: String): LinearLayout {
            val c = cartao()
            c.addView(texto("$numeroPasso · $titulo", 18f, tinta, true))
            c.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(4), 0, dp(12)) })
            conteudo.addView(c)
            return c
        }
        val passo1 = passo("1", "Ativar a proteção",
            "O Android vai pedir permissão pra o Porteiro barrar chamadas. Sem isso, ele só olha.")
        passo1.addView(botao("Ativar proteção", verde, Color.WHITE) {
            tocarSom("carimbo"); ativarProtecao()
        })
        val passo2 = passo("2", "Escolher o nível",
            "Equilibrado barra ocultos, prefixos de spam e insistentes. Dá pra mudar depois em Regras.")
        val linhaNiveis = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val botoesNivel = mutableListOf<Pair<String, Button>>()
        fun estilizarNivel() {
            val atual = prefs().getString("nivel", "equilibrado")
            botoesNivel.forEach { (chave, b) ->
                val sel = chave == atual
                b.background = GradientDrawable().apply {
                    setColor(if (sel) ativoBg else superficie)
                    cornerRadius = dp(18).toFloat()
                    setStroke(if (sel) dp(2) else dp(1) + 1,
                        if (sel) verde else bordaBotao)
                }
                b.setTextColor(if (sel) verdeEscuro else tinta)
            }
        }
        listOf("leve" to "Leve", "equilibrado" to "Equilibrado", "trancado" to "Trancado")
            .forEachIndexed { idx, (chave, nome) ->
                val b = botao(nome, superficie, tinta) {
                    aplicarNivel(chave); tocarSom("tick"); aviso("Nível $nome escolhido")
                    estilizarNivel()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (idx > 0) leftMargin = dp(5)
                        if (idx < 2) rightMargin = dp(5)
                    }
                }
                botoesNivel.add(chave to b)
                linhaNiveis.addView(b)
            }
        estilizarNivel()
        passo2.addView(linhaNiveis)
        val passo3 = passo("3", "Pronto",
            "Contatos sempre passam. Quem for barrado aparece no histórico, com o motivo, e você recebe notificação.")
        passo3.addView(botao("Começar", verde, Color.WHITE) {
            prefs().edit().putBoolean("onboarding_visto", true).apply()
            tocarSom("carimbo"); vibrar(30)
            conteudo.gravity = Gravity.NO_GRAVITY
            barraAbas.visibility = View.VISIBLE
            mostrarAba(0)
        })
        conteudo.addView(texto("Agora não", 16f, secundario, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(16))
            setOnClickListener {
                prefs().edit().putBoolean("onboarding_visto", true).apply()
                conteudo.gravity = Gravity.NO_GRAVITY
                barraAbas.visibility = View.VISIBLE
                mostrarAba(0)
            }
        })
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
        val versaoAtual = 16 // versao 1.6
        val aviso = texto("Procurando atualização...", 14f, secundario)
        conteudo.addView(aviso)
        thread {
            try {
                val conexao = URL(
                    "https://api.github.com/repos/Infinity669/bloqueia-chamadas/releases/latest")
                    .openConnection().apply {
                        setRequestProperty("User-Agent", "PorteiroDeChamadas/1.6")
                        connectTimeout = 8000; readTimeout = 8000
                    }
                val json = conexao.getInputStream().bufferedReader().readText()
                val tag = Regex("tag_name[^0-9]*v?(\\d+)").find(json)
                    ?.groupValues?.get(1)?.toIntOrNull() ?: versaoAtual
                val link = Regex("browser_download_url[^h]*(https[^\"]+apk)").find(json)
                    ?.groupValues?.get(1)
                runOnUiThread {
                    if (tag > versaoAtual && link != null) {
                        aviso.text = "Nova versão disponível. Toque para baixar e atualizar."
                        aviso.setTextColor(verde)
                        aviso.setPadding(0, dp(10), 0, dp(10))
                        aviso.setOnClickListener {
                            aviso.text = "Baixando atualização..."
                            thread {
                                try {
                                    val arquivo = java.io.File(cacheDir, "atualizacao.apk")
                                    val dl = URL(link).openConnection().apply {
                                        setRequestProperty("User-Agent", "PorteiroDeChamadas/1.6")
                                    }
                                    dl.getInputStream().use { entrada ->
                                        arquivo.outputStream().use { entrada.copyTo(it) }
                                    }
                                    // content:// via ArquivosProvider. file:// derruba
                                    // o app com FileUriExposedException (targetSdk 34).
                                    val uri = Uri.parse(
                                        "content://com.daniel.bloqueiachamadas.arquivos/atualizacao.apk")
                                    runOnUiThread {
                                        try {
                                            if (!packageManager.canRequestPackageInstalls()) {
                                                aviso.text = "Permita instalar pelo Porteiro e toque de novo."
                                                startActivity(Intent(
                                                    android.provider.Settings
                                                        .ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    Uri.parse("package:$packageName")))
                                            } else {
                                                aviso.text = "Download pronto. Abrindo instalação..."
                                                startActivity(Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri,
                                                        "application/vnd.android.package-archive")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                })
                                            }
                                        } catch (e: Exception) {
                                            aviso.text = "Não consegui abrir a instalação. Tenta de novo."
                                        }
                                    }
                                } catch (e: Exception) {
                                    runOnUiThread { aviso.text = "Falhou o download. Tenta de novo." }
                                }
                            }
                        }
                    } else aviso.text = "Você está na versão mais nova, 1.6."
                }
            } catch (e: Exception) {
                runOnUiThread { aviso.text = "Sem conexão para procurar atualização." }
            }
        }
    }
}
