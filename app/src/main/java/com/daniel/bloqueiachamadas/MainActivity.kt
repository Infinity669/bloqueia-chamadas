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
import android.graphics.DashPathEffect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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

/** Linha picotada de talão de portaria, usada como divisor com significado. */
class PicoteView(ctx: Context, private val cor: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w),
            (10 * resources.displayMetrics.density).toInt())
    }
    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        p.color = cor; p.strokeWidth = 2f * dens
        p.pathEffect = DashPathEffect(floatArrayOf(7f * dens, 7f * dens), 0f)
        c.drawLine(0f, height / 2f, width.toFloat(), height / 2f, p)
    }
}

/** Faixa listrada curta de sinalização, assinatura visual da guarita. */
class FaixaView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) {
        val dens = resources.displayMetrics.density
        setMeasuredDimension((64 * dens).toInt(), (7 * dens).toInt())
    }
    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        val cores = listOf("#E8A317", "#0B3336", "#E8A317", "#0B3336", "#E8A317")
        val passo = width / cores.size.toFloat()
        cores.forEachIndexed { i, cor ->
            p.color = Color.parseColor(cor)
            c.save()
            c.translate(i * passo, 0f)
            c.skew(-0.45f, 0f)
            c.drawRect(RectF(2f * dens, 0f, passo - 1f * dens, height.toFloat()), p)
            c.restore()
        }
    }
}

/** Ícone de linha próprio dentro de quadradinho pastel. */
class IconeView(ctx: Context, private val tipo: String, fundoCor: Int,
                private val traco: Int, private val tamanhoDp: Int = 48) : View(ctx) {
    private val fundoCor = fundoCor
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = (tamanhoDp * resources.displayMetrics.density).toInt()
        setMeasuredDimension(d, d)
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        if (fundoCor != Color.TRANSPARENT) {
            p.style = Paint.Style.FILL; p.color = fundoCor
            c.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()),
                14f * dens, 14f * dens, p)
        }
        p.style = Paint.Style.STROKE; p.color = traco
        p.strokeWidth = (if (tamanhoDp <= 28) 2.4f else 2.2f) * dens
        val cx = width / 2f; val cy = height / 2f
        val u = (tamanhoDp / 48f * 7f) * dens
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
            "aba_portaria" -> {
                c.drawLine(cx - u * 1.35f, cy + u * 1.35f, cx - u * 1.35f, cy - u * 0.75f, p)
                c.drawLine(cx - u * 1.35f, cy - u * 0.15f, cx + u * 1.45f, cy - u * 0.15f, p)
                c.drawLine(cx - u * 1.35f, cy + u * 0.65f, cx + u * 1.45f, cy + u * 0.65f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx - u * 1.35f, cy - u * 0.15f, u * 0.3f, p)
            }
            "aba_historico" -> {
                c.drawCircle(cx, cy, u * 1.35f, p)
                c.drawLine(cx, cy, cx, cy - u * 0.85f, p)
                c.drawLine(cx, cy, cx + u * 0.65f, cy + u * 0.35f, p)
            }
            "aba_listas" -> {
                for (dy in listOf(-0.95f, 0f, 0.95f)) {
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx - u * 1.25f, cy + dy * u, u * 0.24f, p)
                    p.style = Paint.Style.STROKE
                    c.drawLine(cx - u * 0.55f, cy + dy * u, cx + u * 1.4f, cy + dy * u, p)
                }
            }
            "aba_regras" -> {
                for (dy in listOf(-0.85f, 0.85f)) {
                    c.drawLine(cx - u * 1.4f, cy + dy * u, cx + u * 1.4f, cy + dy * u, p)
                }
                p.style = Paint.Style.FILL; p.color = traco
                c.drawCircle(cx + u * 0.45f, cy - u * 0.85f, u * 0.42f, p)
                c.drawCircle(cx - u * 0.45f, cy + u * 0.85f, u * 0.42f, p)
                p.style = Paint.Style.STROKE; p.color = traco
                c.drawCircle(cx + u * 0.45f, cy - u * 0.85f, u * 0.42f, p)
                c.drawCircle(cx - u * 0.45f, cy + u * 0.85f, u * 0.42f, p)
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
    private var fundo = Color.parseColor("#F1EFE7")
    private var superficie = Color.parseColor("#FFFEF9")
    private var superficie2 = Color.parseColor("#E9E7DC")
    private var tinta = Color.parseColor("#102A2C")
    private var verde = Color.parseColor("#0B6B57")
    private var verdeEscuro = Color.parseColor("#084C3E")
    private var ativoBg = Color.parseColor("#D9ECE3")
    private val ambar = Color.parseColor("#E8A317")
    private var vermelho = Color.parseColor("#B93425")
    private var bordaBotao = Color.parseColor("#7D7460")
    private var secundario = Color.parseColor("#526664")
    private var borda = Color.parseColor("#DCD8C9")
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
            fundo = Color.parseColor("#0C1416")
            superficie = Color.parseColor("#162124")
            superficie2 = Color.parseColor("#1E2C2F")
            tinta = Color.parseColor("#F2EFE4")
            verde = Color.parseColor("#0B6B57") // branco em cima passa de 5:1
            vermelho = Color.parseColor("#FF9585")
            bordaBotao = Color.parseColor("#7E969C")
            verdeEscuro = Color.parseColor("#8FE0C9")
            ativoBg = Color.parseColor("#143E34")
            secundario = Color.parseColor("#AEBBB6")
            borda = Color.parseColor("#2B3B3E")
        }
        window.statusBarColor = fundo
        window.navigationBarColor = superficie
        if (!escuro) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        prepararSons()
        WidgetPorteiro.atualizarTodos(this)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(fundo)
        }
        val rolagem = ScrollView(this)
        conteudo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(20))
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
            typeface = if (negrito) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                       else Typeface.create("sans-serif", Typeface.NORMAL)
            setLineSpacing(0f, 1.28f)
            includeFontPadding = false
        }

    private fun cartao(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18))
        background = GradientDrawable().apply {
            setColor(superficie)
            // canto superior esquerdo mais aberto: placa de guarita, não cartão genérico
            cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(),
                dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(),
                dp(16).toFloat(), dp(16).toFloat())
            setStroke(dp(1), borda)
        }
        elevation = dp(1).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
    }

    /** Fundo de botão com lábio inferior, como tecla física de portaria. */
    private fun fundoBotao(fundoCor: Int): LayerDrawable {
        val principal = GradientDrawable().apply {
            setColor(fundoCor); cornerRadius = dp(15).toFloat()
            if (fundoCor == superficie) setStroke(dp(1) + 1, bordaBotao)
        }
        val labio = GradientDrawable().apply {
            setColor(if (fundoCor == superficie) bordaBotao
                     else Color.argb(255, 6, 51, 42))
            cornerRadius = dp(15).toFloat()
        }
        return LayerDrawable(arrayOf(labio, principal)).apply {
            setLayerInset(0, 0, dp(4), 0, 0)
            setLayerInset(1, 0, 0, 0, dp(4))
        }
    }

    private fun botao(rotulo: String, fundoCor: Int, corTexto: Int, acao: () -> Unit) =
        Button(this).apply {
            text = rotulo; textSize = 17f; isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.01f
            background = fundoBotao(fundoCor)
            stateListAnimator = null
            minHeight = dp(56)
            setTextColor(corTexto); setPadding(dp(12), dp(15), dp(12), dp(17))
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
        val abas = listOf(
            "aba_portaria" to "Portaria", "aba_historico" to "Histórico",
            "aba_listas" to "Listas", "aba_regras" to "Regras")
        abas.forEachIndexed { i, (icone, nome) ->
            val ativo = i == abaAtual
            val cor = if (ativo) Color.WHITE else secundario
            val aba = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(7), dp(4), dp(7))
                minimumHeight = dp(58)
                background = GradientDrawable().apply {
                    setColor(if (ativo) verde else Color.TRANSPARENT)
                    cornerRadius = dp(18).toFloat()
                }
                isClickable = true; isFocusable = true
                contentDescription = "Aba $nome" + if (ativo) ", selecionada" else ""
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (i > 0) leftMargin = dp(4)
                    if (i < 3) rightMargin = dp(4)
                }
                setOnClickListener { if (i != abaAtual) { tocarSom("tick"); mostrarAba(i) } }
            }
            aba.addView(IconeView(this, icone, Color.TRANSPARENT, cor, 26))
            aba.addView(texto(nome, 13f, cor, ativo).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0)
            })
            barraAbas.addView(aba)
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
        conteudo.addView(FaixaView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(7))
                .apply { bottomMargin = dp(12) }
        })
        conteudo.addView(texto(titulo, 34f, tinta, true).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            letterSpacing = 0.01f
        })
        conteudo.addView(texto(subtitulo, 16f, secundario).apply {
            setPadding(0, dp(5), dp(18), dp(20))
        })
    }

    private fun protecaoAtiva(): Boolean = try {
        val rm = getSystemService(RoleManager::class.java)
        rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    } catch (e: Exception) { false }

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
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B3336"))
                cornerRadii = floatArrayOf(dp(30).toFloat(), dp(30).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(),
                    dp(18).toFloat(), dp(18).toFloat())
                setStroke(dp(1), Color.parseColor("#17484B"))
            }
            elevation = dp(4).toFloat()
        }
        val selo = when {
            panico -> "BLOQUEIO TOTAL"
            porteiraAberta -> "PORTEIRA ABERTA"
            emFoco -> "MODO FOCO"
            else -> "DE PLANTÃO"
        }
        val topoHeroi = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val colunaNumero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        colunaNumero.addView(texto("●  $selo", 12f, Color.parseColor("#102A2C"), true).apply {
            letterSpacing = 0.14f
            background = GradientDrawable().apply {
                setColor(if (panico) Color.parseColor("#FFB4A6") else ambar)
                cornerRadius = dp(7).toFloat()
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
        })
        val numero = texto("0", 88f, Color.WHITE, true).apply {
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            setPadding(0, dp(4), 0, 0)
        }
        colunaNumero.addView(numero)
        colunaNumero.addView(texto("chamadas barradas hoje", 15f,
            Color.parseColor("#CDE8DD")))
        topoHeroi.addView(colunaNumero, LinearLayout.LayoutParams(0, -2, 1f))
        val pose = when {
            panico -> "panico"
            porteiraAberta -> "aberta"
            emFoco -> "foco"
            else -> "plantao"
        }
        val mascote = MascoteView(this, pose)
        topoHeroi.addView(mascote, LinearLayout.LayoutParams(dp(112), dp(112)))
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
            16f, Color.parseColor("#D9ECE3")).apply { setPadding(0, dp(6), 0, dp(8)) })
        heroi.addView(PicoteView(this, Color.argb(120, 205, 232, 221)))
        val nivelNome = when (p.getString("nivel", "equilibrado")) {
            "leve" -> "Leve"; "trancado" -> "Trancado"; else -> "Equilibrado"
        }
        val regrasLigadas = listOf("so_contatos" to false, "ocultos" to true,
            "repetidas" to true, "silencio_noite" to false, "panico" to false)
            .count { (chave, padrao) -> p.getBoolean(chave, padrao) }
        val resumo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(14))
        }
        fun dado(valor: String, rotulo: String, peso: Float) {
            val coluna = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            coluna.addView(texto(valor, 20f, Color.WHITE, true).apply {
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            })
            coluna.addView(texto(rotulo, 12f, Color.parseColor("#A9CFC2")))
            resumo.addView(coluna, LinearLayout.LayoutParams(0, -2, peso))
        }
        dado(hist.size.toString(), "no histórico", 1f)
        dado(nivelNome, "nível atual", 1.2f)
        dado("$regrasLigadas de 5", "regras ligadas", 1f)
        heroi.addView(resumo)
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
        heroi.addView(texto("ÚLTIMOS 7 DIAS", 11f, Color.parseColor("#D9ECE3"), true)
            .apply { letterSpacing = 0.18f })
        val semana = SemanaView(this, valores, rotulos)
        heroi.addView(semana)
        semana.post { semana.animar() }
        conteudo.addView(heroi)

        if (hoje > 0) thread {
            for (n in 0..hoje) { runOnUiThread { numero.text = n.toString() }
                Thread.sleep((600L / hoje).coerceAtLeast(16)) }
        }

        val ativa = protecaoAtiva()
        conteudo.addView(texto("Ações da guarita", 19f, tinta, true)
            .apply { setPadding(0, dp(4), 0, dp(4)) })
        conteudo.addView(texto(
            if (ativa) "Proteção ativa no Android. Ajuste o plantão sem sair daqui."
            else "Falta um passo: autorize o Porteiro a barrar chamadas no Android.",
            15f, secundario).apply { setPadding(0, 0, 0, dp(12)) })
        conteudo.addView(botao(
            if (ativa) "Proteção ativa · verificar" else "Ativar proteção",
            if (ativa) superficie else verde,
            if (ativa) verdeEscuro else Color.WHITE) {
            tocarSom("carimbo"); ativarProtecao()
        })

        // tiles de ação rápida 2x2
        fun tile(tipo: String, titulo: String, subtitulo: String, ativo: Boolean,
                 fundoIcone: Int, corIcone: Int, acao: () -> Unit): LinearLayout {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(15), dp(16), dp(16))
                minimumHeight = dp(132)
                background = GradientDrawable().apply {
                    setColor(if (ativo) ativoBg else superficie)
                    cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(),
                        dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(),
                        dp(14).toFloat(), dp(14).toFloat())
                    setStroke(if (ativo) dp(2) else dp(1), if (ativo) verde else borda)
                }
                elevation = dp(1).toFloat()
                isClickable = true; isFocusable = true
                contentDescription = "$titulo. $subtitulo"
                setOnClickListener { v ->
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                        .withEndAction {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(OvershootInterpolator(2f)).start()
                        }.start()
                    vibrar(); acao()
                }
            }
            val topoTile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            topoTile.addView(IconeView(this, tipo, fundoIcone, corIcone, 44))
            topoTile.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            if (ativo) topoTile.addView(texto("LIGADO", 10f,
                Color.parseColor("#102A2C"), true).apply {
                letterSpacing = 0.12f
                background = GradientDrawable().apply {
                    setColor(ambar); cornerRadius = dp(6).toFloat()
                }
                setPadding(dp(7), dp(4), dp(7), dp(4))
            })
            t.addView(topoTile)
            t.addView(texto(titulo, 17f, tinta, true).apply { setPadding(0, dp(11), 0, dp(3)) })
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
            Color.parseColor("#FBEBC2"), Color.parseColor("#7A5600")) {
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
            Color.parseColor("#D9ECE3"), Color.parseColor("#084C3E")) {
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
            Color.parseColor("#F8E3DF"), Color.parseColor("#B93425")) {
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
            "prefixo" -> "Prefixo de spam" to (Color.parseColor("#D9ECE3") to Color.parseColor("#084C3E"))
            "so_contatos" -> "Fora dos contatos" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "insistente" -> "Insistente" to (Color.parseColor("#F8E3DF") to Color.parseColor("#B93425"))
            "panico" -> "Pânico" to (Color.parseColor("#F8E3DF") to Color.parseColor("#B93425"))
            "foco" -> "Modo foco" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "noite" -> "Silêncio à noite" to (Color.parseColor("#DCE8EC") to Color.parseColor("#0E2A2E"))
            "lista" -> "Lista de barrados" to (Color.parseColor("#F8E3DF") to Color.parseColor("#B93425"))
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
            val agora = System.currentTimeMillis()
            val hoje = hist.count { agora - it.first < 24 * 60 * 60 * 1000L }
            val motivoTopo = hist.groupingBy { etiquetaMotivo(it.third, it.second).first }
                .eachCount().maxByOrNull { it.value }
            val resumo = cartao().apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0B3336"))
                    cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(),
                        dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(),
                        dp(16).toFloat(), dp(16).toFloat())
                }
            }
            resumo.addView(texto("$hoje hoje · ${hist.size} no total", 24f, Color.WHITE, true)
                .apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) })
            resumo.addView(texto(
                if (motivoTopo != null)
                    "Motivo mais comum: ${motivoTopo.key} (${motivoTopo.value}x). Toque numa chamada para permitir ou barrar sempre."
                else "Toque numa chamada para permitir ou barrar sempre.",
                15f, Color.parseColor("#CDE8DD")).apply { setPadding(0, dp(5), 0, 0) })
            conteudo.addView(resumo)

            val talao = cartao().apply { setPadding(dp(20), dp(6), dp(20), dp(6)) }
            val formato = SimpleDateFormat("dd/MM 'às' HH:mm", Locale("pt", "BR"))
            hist.take(50).forEachIndexed { indice, (quando, numero, motivo) ->
                if (indice > 0) talao.addView(PicoteView(this, borda))
                val (rotulo, cores) = etiquetaMotivo(motivo, numero)
                val linha = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(13), 0, dp(13)); minimumHeight = dp(64)
                    isClickable = true; isFocusable = true
                    contentDescription = "${numero.ifEmpty { "Número oculto" }}, motivo $rotulo. " +
                        "Toque para permitir ou barrar sempre."
                    setOnClickListener { tocarSom("tick"); folhaHistorico(quando, numero, motivo) }
                }
                val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                textos.addView(texto(numero.ifEmpty { "Número oculto" }, 18f, tinta, true).apply {
                    fontFeatureSettings = "tnum"
                })
                textos.addView(texto(
                    if (quando > 0) formato.format(java.util.Date(quando)) else "horário desconhecido",
                    14f, secundario).apply { setPadding(0, dp(3), 0, 0) })
                linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
                linha.addView(texto(rotulo, 12f, cores.second, true).apply {
                    background = GradientDrawable().apply {
                        setColor(cores.first); cornerRadius = dp(8).toFloat()
                    }
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                })
                talao.addView(linha)
            }
            conteudo.addView(talao)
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
                setColor(superficie); cornerRadius = dp(15).toFloat(); setStroke(dp(1), borda)
            }
            minHeight = dp(56)
            contentDescription = "Buscar nas listas"
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        }
        conteudo.addView(busca)
        val area = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        conteudo.addView(area)

        fun desenharSecoes() {
            area.removeAllViews()
            val termo = buscaListas.trim()
            fun secao(titulo: String, explicacao: String, chave: String, padrao: Set<String>,
                      icone: String, fundoIcone: Int, corIcone: Int) {
                val todos = (p.getStringSet(chave, padrao) ?: padrao).sorted()
                val itens = if (termo.isEmpty()) todos
                    else todos.filter { it.contains(termo, ignoreCase = true) }
                if (termo.isNotEmpty() && itens.isEmpty()) return
                val c = cartao()
                val topoSecao = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                }
                topoSecao.addView(IconeView(this, icone, fundoIcone, corIcone, 44).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                        .apply { rightMargin = dp(12) }
                })
                topoSecao.addView(texto(titulo, 21f, tinta, true),
                    LinearLayout.LayoutParams(0, -2, 1f))
                topoSecao.addView(texto(todos.size.toString(), 14f,
                    Color.parseColor("#102A2C"), true).apply {
                    background = GradientDrawable().apply {
                        setColor(ambar); cornerRadius = dp(7).toFloat()
                    }
                    setPadding(dp(9), dp(5), dp(9), dp(5))
                })
                c.addView(topoSecao)
                c.addView(texto(explicacao, 15f, secundario)
                    .apply { setPadding(0, dp(10), 0, dp(8)) })
                if (itens.isEmpty()) c.addView(texto("Nada aqui ainda.", 16f, secundario))
                else itens.forEachIndexed { indice, item ->
                    if (indice > 0) c.addView(PicoteView(this, borda))
                    val linha = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        minimumHeight = dp(52)
                    }
                    linha.addView(texto(item, 18f, tinta, true).apply {
                        fontFeatureSettings = "tnum"; setPadding(0, dp(7), 0, dp(7))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    linha.addView(texto("remover", 14f, vermelho, true).apply {
                        gravity = Gravity.CENTER
                        minHeight = dp(48); minWidth = dp(76)
                        contentDescription = "Remover $item de $titulo"
                        background = GradientDrawable().apply {
                            setColor(Color.TRANSPARENT); cornerRadius = dp(10).toFloat()
                            setStroke(dp(1), vermelho)
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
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
                    background = GradientDrawable().apply {
                        setColor(superficie2); cornerRadius = dp(13).toFloat()
                        setStroke(dp(1), borda)
                    }
                    minHeight = dp(54)
                    setPadding(dp(15), dp(13), dp(15), dp(13))
                    layoutParams = LinearLayout.LayoutParams(-1, -2)
                        .apply { topMargin = dp(12); bottomMargin = dp(10) }
                }
                c.addView(campo)
                c.addView(botao("Adicionar a $titulo", verde, Color.WHITE) {
                    val v = campo.text.toString().trim()
                    if (v.isNotEmpty()) {
                        val novo = (p.getStringSet(chave, padrao) ?: padrao).toMutableSet()
                        novo.add(v); p.edit().putStringSet(chave, novo).apply()
                        tocarSom("tick"); aviso("Adicionado à lista"); desenharSecoes()
                    }
                })
                area.addView(c)
            }
            secao("Barrados", "Estes números nunca tocam.", "numeros", emptySet(),
                "panico", Color.parseColor("#F8E3DF"), Color.parseColor("#B93425"))
            secao("VIP", "Passam sempre, mesmo no modo foco e à noite.", "vip", emptySet(),
                "contatos", Color.parseColor("#D9ECE3"), Color.parseColor("#084C3E"))
            secao("Prefixos", "Todo número começando assim cai. 0800 e 0300 já vêm de fábrica.",
                "prefixos", setOf("0800", "0300"),
                "porteira", Color.parseColor("#FBEBC2"), Color.parseColor("#7A5600"))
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
                minimumHeight = dp(118)
                background = GradientDrawable().apply {
                    setColor(if (selecionado) ativoBg else superficie)
                    cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(),
                        dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(),
                        dp(14).toFloat(), dp(14).toFloat())
                    setStroke(if (selecionado) dp(2) else dp(1),
                        if (selecionado) verde else borda)
                }
                isClickable = true; isFocusable = true
                contentDescription = "Nível $nome" + if (selecionado) ", selecionado" else ""
                setOnClickListener {
                    aplicarNivel(chave); tocarSom("carimbo"); vibrar(30)
                    aviso("Nível $nome aplicado"); mostrarAba(3)
                }
            }
            val (iconeNivel, fundoNivel, corNivel) = when (chave) {
                "leve" -> Triple("porteira", Color.parseColor("#FBEBC2"),
                    Color.parseColor("#7A5600"))
                "trancado" -> Triple("panico", Color.parseColor("#F8E3DF"),
                    Color.parseColor("#B93425"))
                else -> Triple("foco", Color.parseColor("#D9ECE3"),
                    Color.parseColor("#084C3E"))
            }
            caixa.addView(IconeView(this, iconeNivel, fundoNivel, corNivel, 44))
            caixa.addView(texto(nome, 16f, tinta, true)
                .apply { setPadding(0, dp(9), 0, dp(2)) })
            caixa.addView(texto(
                when {
                    selecionado -> "selecionado"
                    chave == "equilibrado" -> "recomendado"
                    else -> "toque p/ usar"
                }, 12f, if (selecionado || chave == "equilibrado") verdeEscuro else secundario,
                selecionado || chave == "equilibrado"))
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
            linha.addView(IconeView(this, tipoIcone, fundoIcone, corIcone, 44).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                    .apply { rightMargin = dp(13) }
            })
            val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            textos.addView(texto(titulo, 18f, tinta, true))
            textos.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(4), dp(12), 0) })
            linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
            linha.addView(Switch(this).apply {
                isChecked = p.getBoolean(chave, padrao)
                contentDescription = titulo
                minHeight = dp(48)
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
        fun grupo(titulo: String) {
            conteudo.addView(texto(titulo, 17f, tinta, true)
                .apply { setPadding(0, dp(8), 0, dp(10)) })
        }
        grupo("Quem pode ligar")
        regra("Só contatos podem me ligar",
            "Quem não está na agenda cai direto, sem tocar. Cuidado: entregador e banco também caem.",
            "so_contatos", false, "contatos",
            Color.parseColor("#D9ECE3"), Color.parseColor("#084C3E"))
        regra("Bloquear números ocultos",
            "Ligação sem número não toca. Quem se esconde, não entra.", "ocultos", true,
            "oculto", Color.parseColor("#E6E1F2"), Color.parseColor("#5B4A8A"))
        regra("Permitir repetidas",
            "Se o mesmo número ligar 2x em 5 minutos, na segunda toca. Pode ser emergência.",
            "repetidas", true, "repetidas",
            Color.parseColor("#FBEBC2"), Color.parseColor("#7A5600"))
        grupo("Horário e emergência")
        regra("Silêncio à noite", "Das 22h às 7h só contatos e VIP passam.",
            "silencio_noite", false, "noite",
            Color.parseColor("#DCE8EC"), Color.parseColor("#0E2A2E"))
        regra("Botão de pânico", "Barra todo mundo que não é contato, até você desligar.",
            "panico", false, "panico",
            Color.parseColor("#F8E3DF"), Color.parseColor("#B93425"))
        grupo("Guarita")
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
        conteudo.gravity = Gravity.NO_GRAVITY
        conteudo.addView(FaixaView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(7))
                .apply { bottomMargin = dp(14) }
        })
        val topo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val textosTopo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textosTopo.addView(texto("Porteiro de\nChamadas", 36f, tinta, true).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        })
        textosTopo.addView(texto("Menos spam. Você decide quem passa. Três passos e a guarita abre.",
            16f, secundario).apply { setPadding(0, dp(8), dp(10), 0) })
        topo.addView(textosTopo, LinearLayout.LayoutParams(0, -2, 1f))
        val mascote = MascoteView(this, "plantao")
        topo.addView(mascote, LinearLayout.LayoutParams(dp(118), dp(118)))
        mascote.post { mascote.animar() }
        conteudo.addView(topo)
        conteudo.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(18))
        })

        fun passo(numeroPasso: String, titulo: String, explicacao: String): LinearLayout {
            val c = cartao()
            val cabeca = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            cabeca.addView(texto(numeroPasso, 15f, Color.parseColor("#102A2C"), true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(ambar); cornerRadius = dp(9).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    .apply { rightMargin = dp(12) }
            })
            cabeca.addView(texto(titulo, 19f, tinta, true))
            c.addView(cabeca)
            c.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(10), 0, dp(12)) })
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
                b.background = fundoBotao(if (sel) ativoBg else superficie)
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
            gravity = Gravity.CENTER; minHeight = dp(52)
            setPadding(0, dp(14), 0, dp(16))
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
        val versaoAtual = 17 // versao 1.7
        val aviso = texto("Procurando atualização...", 14f, secundario)
        conteudo.addView(aviso)
        thread {
            try {
                val conexao = URL(
                    "https://api.github.com/repos/Infinity669/bloqueia-chamadas/releases/latest")
                    .openConnection().apply {
                        setRequestProperty("User-Agent", "PorteiroDeChamadas/1.7")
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
                                        setRequestProperty("User-Agent", "PorteiroDeChamadas/1.7")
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
                    } else aviso.text = "Você está na versão mais nova, 1.7."
                }
            } catch (e: Exception) {
                runOnUiThread { aviso.text = "Sem conexão para procurar atualização." }
            }
        }
    }
}
