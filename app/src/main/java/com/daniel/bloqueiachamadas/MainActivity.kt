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
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.DashPathEffect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.concurrent.thread

/** Cancela de portaria desenhada em Canvas: poste, pivô e braço listrado âmbar/osso. */
class CancelaView(ctx: Context, anguloInicial: Float) : View(ctx) {
    var angulo = anguloInicial
        set(v) { field = v; invalidate() }
    private var brilho = 0.35f
        set(v) { field = v; invalidate() }
    private var animadorBrilho: ValueAnimator? = null
    private var animadorBraco: ValueAnimator? = null
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ambar = Color.parseColor("#FFC400")
    private val osso = Color.parseColor("#F7F4EE")
    private val petroleo = Color.parseColor("#141414")

    /** Estado real da porteira, pra saber pra onde voltar se o arrasto cancelar. */
    var aberta = anguloInicial > 19f
        set(v) { field = v; invalidate() }
    /** Cor do clima do estado: plantão âmbar, aberta verde, foco azul, pânico vermelho. */
    var corEstado = Color.parseColor("#FFC400")
        set(v) { field = v; invalidate() }
    /** Chamado ao soltar o arrasto ou tocar: true = levantou, false = baixou. */
    var aoSoltar: ((Boolean) -> Unit)? = null
    private var toqueY = 0f
    private var anguloNoToque = 0f
    private var arrastou = false

    init {
        isClickable = true
        contentDescription = "Cancela da portaria. Arraste para cima para abrir, " +
            "para baixo para fechar, ou toque para alternar."
    }

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        val dens = resources.displayMetrics.density
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animadorBraco?.cancel()
                toqueY = evento.y; anguloNoToque = angulo; arrastou = false
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = (toqueY - evento.y) / dens
                if (kotlin.math.abs(dy) > 6f) arrastou = true
                // o braço segue o dedo, com resistência nas pontas
                angulo = (anguloNoToque + dy * 0.55f).coerceIn(-3f, 44f)
                return true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val alvoAberta = if (!arrastou) !aberta else angulo > 19f
                animarPara(if (alvoAberta) 38f else 0f)
                aoSoltar?.invoke(alvoAberta)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                animarPara(if (aberta) 38f else 0f)
                return true
            }
        }
        return super.onTouchEvent(evento)
    }

    fun animarPara(alvo: Float) {
        animadorBraco?.cancel()
        animadorBraco = ValueAnimator.ofFloat(angulo, alvo).apply {
            duration = 760
            interpolator = OvershootInterpolator(1.9f)
            addUpdateListener { angulo = it.animatedValue as Float }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animadorBrilho?.cancel()
        animadorBrilho = ValueAnimator.ofFloat(0.2f, 1f).apply {
            duration = 900
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = DecelerateInterpolator()
            addUpdateListener { brilho = it.animatedValue as Float }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animadorBrilho?.cancel(); animadorBraco?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(w: Int, h: Int) {
        val largura = MeasureSpec.getSize(w)
        setMeasuredDimension(largura, (largura * 0.40f).toInt().coerceIn(140, 330))
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        val baseY = height - 16f * dens
        val pivoX = 40f * dens
        val pivoY = baseY - 42f * dens
        // sombra projetada no chão, acompanha o braço levantando
        tinta.style = Paint.Style.FILL
        tinta.color = Color.argb(70, 0, 0, 0)
        val sombraLarg = (width - pivoX - 30f * dens) * (1f - angulo / 70f)
        c.drawOval(RectF(pivoX - 6f * dens, baseY - 3f * dens,
            pivoX + sombraLarg, baseY + 7f * dens), tinta)
        // chão
        tinta.color = Color.argb(90, 247, 244, 238)
        tinta.strokeWidth = 3f * dens; tinta.style = Paint.Style.STROKE
        c.drawLine(8f * dens, baseY, width - 8f * dens, baseY, tinta)
        // poste da guarita, mais robusto, com faixa do estado
        tinta.style = Paint.Style.FILL; tinta.color = Color.parseColor("#232320")
        c.drawRoundRect(RectF(pivoX - 16f * dens, pivoY - 8f * dens,
            pivoX + 16f * dens, baseY), 5f * dens, 5f * dens, tinta)
        tinta.color = corEstado
        c.drawRect(RectF(pivoX - 16f * dens, baseY - 20f * dens,
            pivoX + 16f * dens, baseY - 12f * dens), tinta)
        // caixa do mecanismo
        tinta.color = ambar
        c.drawRoundRect(RectF(pivoX - 21f * dens, pivoY - 24f * dens,
            pivoX + 21f * dens, pivoY - 4f * dens), 5f * dens, 5f * dens, tinta)
        tinta.color = petroleo
        for (dx in listOf(-14f, 14f)) for (dy in listOf(-19f, -9f))
            c.drawCircle(pivoX + dx * dens, pivoY + dy * dens, 2.2f * dens, tinta)
        // luz de sinalização no topo: cor do estado, halo pulsante
        tinta.color = Color.argb((60 + 120 * brilho).toInt(),
            Color.red(corEstado), Color.green(corEstado), Color.blue(corEstado))
        c.drawCircle(pivoX, pivoY - 34f * dens, (9f + 6f * brilho) * dens, tinta)
        tinta.color = petroleo
        c.drawRoundRect(RectF(pivoX - 8f * dens, pivoY - 42f * dens,
            pivoX + 8f * dens, pivoY - 24f * dens), 4f * dens, 4f * dens, tinta)
        tinta.color = Color.argb((170 + 85 * brilho).toInt(),
            Color.red(corEstado), Color.green(corEstado), Color.blue(corEstado))
        c.drawCircle(pivoX, pivoY - 33f * dens, 5.5f * dens, tinta)
        tinta.color = Color.argb(220, 255, 255, 255)
        c.drawCircle(pivoX - 1.8f * dens, pivoY - 35f * dens, 1.7f * dens, tinta)
        // apoio do outro lado, com garfo onde o braço descansa
        val apoioX = width - 32f * dens
        tinta.color = Color.parseColor("#232320")
        c.drawRoundRect(RectF(apoioX - 8f * dens, pivoY + 6f * dens,
            apoioX + 8f * dens, baseY), 4f * dens, 4f * dens, tinta)
        tinta.color = corEstado
        c.drawRect(RectF(apoioX - 8f * dens, baseY - 20f * dens,
            apoioX + 8f * dens, baseY - 12f * dens), tinta)
        // braço grosso listrado, girando no pivô (0 = abaixada, 38 = levantada)
        val comprimento = width - pivoX - 28f * dens
        val alturaBraco = 26f * dens
        c.save()
        c.rotate(-angulo, pivoX, pivoY)
        // sombra do braço deslocada, dá profundidade sem brilho
        tinta.color = Color.argb(80, 0, 0, 0)
        c.drawRoundRect(RectF(pivoX - 14f * dens, pivoY - alturaBraco / 2 + 5f * dens,
            pivoX + comprimento, pivoY + alturaBraco / 2 + 5f * dens),
            alturaBraco / 2, alturaBraco / 2, tinta)
        // contrapeso atrás do pivô
        tinta.color = petroleo
        c.drawRoundRect(RectF(pivoX - 30f * dens, pivoY - 11f * dens,
            pivoX - 8f * dens, pivoY + 11f * dens), 5f * dens, 5f * dens, tinta)
        val segmentos = 7
        val seg = comprimento / segmentos
        for (i in 0 until segmentos) {
            tinta.color = if (i % 2 == 0) ambar else osso
            val esquerda = pivoX + i * seg
            val raio = if (i == segmentos - 1) alturaBraco / 2 else 0f
            c.drawRoundRect(RectF(esquerda, pivoY - alturaBraco / 2,
                esquerda + seg + 1f, pivoY + alturaBraco / 2), raio, raio, tinta)
        }
        // contorno e refletores no centro de cada listra
        tinta.style = Paint.Style.STROKE; tinta.strokeWidth = 2f * dens
        tinta.color = Color.argb(160, 20, 20, 20)
        c.drawRoundRect(RectF(pivoX, pivoY - alturaBraco / 2,
            pivoX + comprimento, pivoY + alturaBraco / 2),
            alturaBraco / 2, alturaBraco / 2, tinta)
        tinta.style = Paint.Style.FILL
        for (i in 0 until segmentos) {
            tinta.color = if (i % 2 == 0) osso else ambar
            c.drawCircle(pivoX + seg * i + seg / 2, pivoY, 3.4f * dens, tinta)
        }
        c.restore()
        // pivô com parafuso
        tinta.color = osso
        c.drawCircle(pivoX, pivoY, 12f * dens, tinta)
        tinta.color = petroleo
        c.drawCircle(pivoX, pivoY, 6.5f * dens, tinta)
        tinta.color = ambar
        c.drawCircle(pivoX, pivoY, 2.6f * dens, tinta)
    }
}


/** Textura sutil de papel (claro) e asfalto (escuro): grão determinístico,
 *  sem brilho nem gradiente. Fica por cima da cor base com alfa baixo. */
class TexturaDrawable(private val base: Int, private val escuro: Boolean) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c: Canvas) {
        val b = bounds
        p.style = Paint.Style.FILL; p.color = base
        c.drawRect(b, p)
        val dens = 2f // grão em px, escala aproximada
        var semente = 1234567L
        fun rand(): Float { semente = (semente * 1103515245L + 12345L) and 0x7fffffffL
            return (semente % 10000L) / 10000f }
        val area = (b.width() * b.height()).toFloat() / (dens * dens)
        val pontos = (area / 260f).toInt().coerceIn(120, 1400)
        for (i in 0 until pontos) {
            val x = b.left + rand() * b.width()
            val y = b.top + rand() * b.height()
            val claro = rand() > 0.5f
            p.color = when {
                escuro && claro -> Color.argb(16, 245, 242, 234)
                escuro -> Color.argb(26, 0, 0, 0)
                claro -> Color.argb(20, 255, 255, 255)
                else -> Color.argb(14, 74, 66, 44)
            }
            val r = (0.7f + rand() * 1.1f) * dens
            c.drawCircle(x, y, r, p)
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f * dens
        for (i in 0 until pontos / 7) {
            val x = b.left + rand() * b.width(); val y = b.top + rand() * b.height()
            val comp = (4f + rand() * 7f) * dens; val ang = rand() * 3.14159f
            p.color = if (escuro) Color.argb(13, 245, 242, 234)
                      else Color.argb(13, 110, 96, 62)
            c.drawLine(x, y, x + kotlin.math.cos(ang) * comp,
                y + kotlin.math.sin(ang) * comp, p)
        }
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/** Linha picotada de talão de portaria, usada como divisor com significado. */
class PicoteView(ctx: Context, private val cor: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private var fase = 0f
        set(v) { field = v; invalidate() }
    private var animador: ValueAnimator? = null
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animador?.cancel()
        animador = ValueAnimator.ofFloat(0f, 14f).apply {
            duration = 2600; repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { fase = it.animatedValue as Float }
            start()
        }
    }
    override fun onDetachedFromWindow() { animador?.cancel(); super.onDetachedFromWindow() }
    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w),
            (10 * resources.displayMetrics.density).toInt())
    }
    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        p.color = cor; p.strokeWidth = 2f * dens
        p.pathEffect = DashPathEffect(floatArrayOf(7f * dens, 7f * dens), fase * dens)
        c.drawLine(0f, height / 2f, width.toFloat(), height / 2f, p)
    }
}

/** Faixa listrada curta de sinalização, assinatura visual da guarita. */
class FaixaView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var fase = 0f
        set(v) { field = v; invalidate() }
    private var animador: ValueAnimator? = null
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animador?.cancel()
        animador = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1400; repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { fase = it.animatedValue as Float }
            start()
        }
    }
    override fun onDetachedFromWindow() { animador?.cancel(); super.onDetachedFromWindow() }
    override fun onMeasure(w: Int, h: Int) {
        val dens = resources.displayMetrics.density
        setMeasuredDimension((64 * dens).toInt(), (7 * dens).toInt())
    }
    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        val cores = listOf("#FFC400", "#141414")
        val passo = width / 5f
        // listras marchando devagar, como faixa de sinalização viva
        val desloc = fase * passo * 2f
        for (i in -2 until 7) {
            p.color = Color.parseColor(cores[((i % 2) + 2) % 2])
            c.save()
            c.translate(i * passo + desloc, 0f)
            c.skew(-0.45f, 0f)
            c.drawRect(RectF(2f * dens, 0f, passo - 1f * dens, height.toFloat()), p)
            c.restore()
        }
    }
}

/** Ícone Lucide (licença ISC, ver docs/icones-lucide) dentro de quadradinho pastel.
 *  O desenho vem de res/drawable/ic_<tipo>.xml; a cor do traço é aplicada aqui,
 *  então o mesmo ícone serve nos temas claro e escuro. */
class IconeView(ctx: Context, private val tipo: String, fundoCor: Int,
                private val traco: Int, private val tamanhoDp: Int = 48) : View(ctx) {
    private val fundoCor = fundoCor
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val desenho = run {
        val id = resources.getIdentifier("ic_$tipo", "drawable", ctx.packageName)
        if (id != 0) ctx.getDrawable(id)?.mutate()?.apply { setTint(traco) } else null
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = (tamanhoDp * resources.displayMetrics.density).toInt()
        setMeasuredDimension(d, d)
    }

    override fun onDraw(c: Canvas) {
        val dens = resources.displayMetrics.density
        if (fundoCor != Color.TRANSPARENT) {
            p.style = Paint.Style.FILL; p.color = fundoCor
            c.drawRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * dens; p.color = traco
            c.drawRect(RectF(dens, dens, width - dens, height - dens), p)
        }
        // glifo de 24dp centrado: respiro maior dentro do quadradinho pastel,
        // quase cheio nas abas (fundo transparente)
        val margem = ((if (fundoCor == Color.TRANSPARENT) 5 else 11) * dens).toInt()
        desenho?.setBounds(margem, margem, width - margem, height - margem)
        desenho?.draw(c)
    }
}

/** Mini gráfico de barras dos últimos 7 dias, com crescimento animado. */
class SemanaView(ctx: Context, private val valores: IntArray,
                 private val rotulos: List<String>) : View(ctx) {
    var progresso = 0f
        set(v) { field = v; invalidate() }
    /** Barra tocada pelo dedo, destacada no desenho. */
    var selecionado = 6
        set(v) { field = v; invalidate() }
    var aoTocarBarra: ((Int, Int, String) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        contentDescription = "Gráfico dos últimos 7 dias. Toque numa barra para ver o valor."
    }

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        if (evento.actionMasked == MotionEvent.ACTION_DOWN ||
            evento.actionMasked == MotionEvent.ACTION_MOVE) {
            parent?.requestDisallowInterceptTouchEvent(true)
            val indice = (evento.x / (width / 7f)).toInt().coerceIn(0, 6)
            if (indice != selecionado) {
                selecionado = indice
                aoTocarBarra?.invoke(indice, valores[indice], rotulos[indice])
            }
            return true
        }
        if (evento.actionMasked == MotionEvent.ACTION_UP ||
            evento.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
            return true
        }
        return super.onTouchEvent(evento)
    }

    private var animador: ValueAnimator? = null
    fun animar() {
        animador?.cancel()
        animador = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1050; interpolator = DecelerateInterpolator()
            addUpdateListener { progresso = it.animatedValue as Float }
            start()
        }
    }
    override fun onDetachedFromWindow() { animador?.cancel(); super.onDetachedFromWindow() }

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
            // cada barra nasce um pouquinho depois da anterior, com mola no fim
            val local = ((progresso * 1.45f - i * 0.07f).coerceIn(0f, 1f))
            val mola = 1f + 0.12f * kotlin.math.sin(local * Math.PI).toFloat() * (1f - local)
            val altura = (alturaTotal * local * mola).coerceAtLeast(4f * dens)
            p.style = Paint.Style.FILL
            p.color = when {
                i == selecionado -> Color.parseColor("#FFC400")
                i == 6 -> Color.argb(235, 232, 163, 23)
                else -> Color.argb(150, 245, 242, 234)
            }
            val largura = if (i == selecionado) larguraBarra * 1.22f else larguraBarra
            c.drawRoundRect(RectF(cx - largura / 2, areaBarra - altura,
                cx + largura / 2, areaBarra), 2f * dens, 2f * dens, p)
            if (i == selecionado) {
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f * dens
                p.color = Color.parseColor("#F7F4EE")
                c.drawRoundRect(RectF(cx - largura / 2, areaBarra - altura,
                    cx + largura / 2, areaBarra), 2f * dens, 2f * dens, p)
                p.style = Paint.Style.FILL
            }
            if ((valores[i] > 0 || i == selecionado) && local > 0.55f) {
                p.color = Color.argb(((local - 0.55f) / 0.45f * 255).toInt(), 255, 255, 255)
                p.textSize = 11f * dens
                p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                c.drawText(valores[i].toString(), cx, areaBarra - altura - 5f * dens, p)
            }
            p.color = Color.argb(200, 245, 242, 234); p.textSize = 11f * dens
            p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            c.drawText(rotulos[i], cx, height - 6f * dens, p)
        }
    }
}

class MainActivity : Activity() {
    // paleta resolvida no onCreate conforme o modo escuro
    private var escuro = false
    private var fundo = Color.parseColor("#F5F2EA")
    private var superficie = Color.parseColor("#FFFFFF")
    private var superficie2 = Color.parseColor("#EAE4D3")
    private var tinta = Color.parseColor("#141414")
    private var verde = Color.parseColor("#0B6B57")
    private var verdeEscuro = Color.parseColor("#084C3E")
    private var ativoBg = Color.parseColor("#FFE9A8")
    private val ambar = Color.parseColor("#FFC400")
    private var vermelho = Color.parseColor("#B93425")
    private var bordaBotao = Color.parseColor("#141414")
    private var secundario = Color.parseColor("#4A4A44")
    private var borda = Color.parseColor("#C9C2AC")
    private var buscaListas = ""
    private var abaAtual = 0
    private lateinit var conteudo: LinearLayout
    private lateinit var barraAbas: LinearLayout
    private lateinit var rolagem: ScrollView
    private val relogio = android.os.Handler(android.os.Looper.getMainLooper())
    private var tarefaContagem: Runnable? = null
    // deslize horizontal entre abas, seguindo o dedo
    private var toqueX = 0f
    private var toqueY = 0f
    private var arrastandoAba = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        escuro = prefs().getBoolean("tema_escuro",
            (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES)
        if (escuro) {
            fundo = Color.parseColor("#141414")
            superficie = Color.parseColor("#1F1F1D")
            superficie2 = Color.parseColor("#2B2B27")
            tinta = Color.parseColor("#F5F2EA")
            verde = Color.parseColor("#0B6B57") // branco em cima passa de 5:1
            vermelho = Color.parseColor("#FF9585")
            bordaBotao = Color.parseColor("#F5F2EA")
            verdeEscuro = Color.parseColor("#8FE0C9")
            ativoBg = Color.parseColor("#3D3405")
            secundario = Color.parseColor("#B8B2A2")
            borda = Color.parseColor("#3D3D37")
        }
        window.statusBarColor = fundo
        window.navigationBarColor = superficie
        if (!escuro) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        WidgetPorteiro.atualizarTodos(this)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = TexturaDrawable(fundo, escuro)
        }
        rolagem = ScrollView(this)
        conteudo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        rolagem.addView(conteudo)
        raiz.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
        barraAbas = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = TexturaDrawable(superficie, escuro)
            setPadding(dp(8), dp(8), dp(8), dp(14)); elevation = 0f
        }
        raiz.addView(barraAbas)
        setContentView(raiz)
        desenharAbas()
        if (!prefs().getBoolean("onboarding_visto", false)) mostrarOnboarding()
        else mostrarAba(0)
    }

    override fun onDestroy() {
        tarefaContagem?.let { relogio.removeCallbacks(it) }
        super.onDestroy()
    }

    /** Deslizar o dedo pro lado troca de aba, com a tela seguindo o dedo.
     *  Só assume o gesto quando ele é claramente horizontal, pra não brigar
     *  com a rolagem vertical, com a cancela arrastável nem com interruptores. */
    override fun dispatchTouchEvent(evento: MotionEvent): Boolean {
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                toqueX = evento.x; toqueY = evento.y; arrastandoAba = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = evento.x - toqueX
                val dy = evento.y - toqueY
                if (!arrastandoAba && barraAbas.visibility == View.VISIBLE &&
                    kotlin.math.abs(dx) > dp(46) &&
                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.9f) {
                    arrastandoAba = true
                    // cancela o toque nos filhos pra nada ficar pressionado
                    val cancelar = MotionEvent.obtain(evento).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    super.dispatchTouchEvent(cancelar); cancelar.recycle()
                }
                if (arrastandoAba) {
                    conteudo.translationX = dx * 0.5f
                    conteudo.alpha = 1f -
                        (kotlin.math.abs(dx) / dp(640).toFloat()).coerceAtMost(0.28f)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (arrastandoAba) {
                    val dx = evento.x - toqueX
                    arrastandoAba = false
                    when {
                        dx < -dp(84) && abaAtual < 3 -> { feedback("tick"); mostrarAba(abaAtual + 1) }
                        dx > dp(84) && abaAtual > 0 -> { feedback("tick"); mostrarAba(abaAtual - 1) }
                        else -> conteudo.animate().translationX(0f).alpha(1f)
                            .setDuration(300)
                            .setInterpolator(OvershootInterpolator(1.6f)).start()
                    }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(evento)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun prefs() = getSharedPreferences("bloqueio", Context.MODE_PRIVATE)

    /** Vibração que dá pra sentir de verdade: batida dupla forte, com uso de
     *  notificação. Sem declarar o uso, o Android trata como vibração de
     *  toque e some se a intensidade de toque do aparelho estiver baixa ou
     *  desligada, que era o que acontecia no moto g34. */
    private fun vibrar(padrao: String = "tick", forcar: Boolean = false) {
        if (!forcar && !prefs().getBoolean("vibracao", true)) return
        try {
            val vibrador = if (Build.VERSION.SDK_INT >= 31) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
            } ?: throw IllegalStateException("sem vibrador")
            if (!vibrador.hasVibrator()) throw IllegalStateException("sem vibrador")
            val efeito = when (padrao) {
                "carimbo" -> VibrationEffect.createWaveform(
                    longArrayOf(0, 85, 60, 120), intArrayOf(0, 255, 0, 255), -1)
                "cancela" -> VibrationEffect.createWaveform(
                    longArrayOf(0, 60, 45, 60, 45, 95),
                    intArrayOf(0, 255, 0, 255, 0, 255), -1)
                else -> VibrationEffect.createWaveform(
                    longArrayOf(0, 65, 40, 65), intArrayOf(0, 255, 0, 255), -1)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                vibrador.vibrate(efeito, VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_NOTIFICATION).build())
            } else {
                vibrador.vibrate(efeito)
            }
        } catch (e: Exception) {
            // caminho reserva: haptico da propria tela
            try {
                window.decorView.performHapticFeedback(
                    HapticFeedbackConstants.LONG_PRESS,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
            } catch (e2: Exception) { }
        }
    }

    /** Só vibração: Daniel mandou remover o som das ações na 2.3. */
    private fun feedback(nome: String = "tick", forcar: Boolean = false) {
        vibrar(nome, forcar)
    }

    /** Toque com mola: afunda ao encostar o dedo e volta com overshoot. */
    private fun pressionavel(v: View) {
        v.setOnTouchListener { vista, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN -> vista.animate().scaleX(0.96f).scaleY(0.96f)
                    .setDuration(90).setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> vista.animate()
                    .scaleX(1f).scaleY(1f).setDuration(320)
                    .setInterpolator(OvershootInterpolator(2.6f)).start()
            }
            false
        }
    }

    /** Entrada escalonada: cada bloco sobe e assenta com mola, um apos o outro. */
    private fun animarEntrada(direcao: Int = 0) {
        for (i in 0 until conteudo.childCount) {
            val filho = conteudo.getChildAt(i)
            filho.alpha = 0f
            filho.translationY = dp(18).toFloat()
            filho.translationX = (direcao * dp(22)).toFloat()
            filho.scaleX = 1f; filho.scaleY = 1f
            filho.animate().alpha(1f).translationY(0f).translationX(0f)
                .scaleX(1f).scaleY(1f)
                .setStartDelay((minOf(i, 11) * 52).toLong())
                .setDuration(540)
                .setInterpolator(OvershootInterpolator(1.15f))
                .start()
        }
    }

    private fun texto(t: String, tam: Float, cor: Int, negrito: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = tam; setTextColor(cor)
            // negrito em condensada de placa; corpo segue legível
            typeface = if (negrito) Typeface.create("sans-serif-condensed", Typeface.BOLD)
                       else Typeface.create("sans-serif", Typeface.NORMAL)
            if (negrito) letterSpacing = 0.015f
            setLineSpacing(0f, 1.28f)
            includeFontPadding = false
        }

    private fun cartao(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18))
        background = LayerDrawable(arrayOf(GradientDrawable().apply {
            setColor(superficie)
            // canto superior esquerdo mais aberto: placa de guarita, não cartão genérico
            cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
            setStroke(dp(1), borda)
        }, TexturaDrawable(Color.TRANSPARENT, escuro)))
        elevation = 0f
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
    }

    /** Fundo de botão com lábio inferior, como tecla física de portaria. */
    private fun fundoBotao(fundoCor: Int): LayerDrawable {
        val principal = GradientDrawable().apply {
            setColor(fundoCor); cornerRadius = dp(4).toFloat()
            if (fundoCor == superficie) setStroke(dp(1) + 1, bordaBotao)
        }
        val labio = GradientDrawable().apply {
            setColor(if (fundoCor == superficie) bordaBotao
                     else Color.argb(255, 6, 51, 42))
            cornerRadius = dp(4).toFloat()
        }
        return LayerDrawable(arrayOf(labio, principal)).apply {
            setLayerInset(0, 0, dp(4), 0, 0)
            setLayerInset(1, 0, 0, 0, dp(4))
        }
    }

    private fun botao(rotulo: String, fundoCor: Int, corTexto: Int, acao: () -> Unit) =
        Button(this).apply {
            text = rotulo; textSize = 17f; isAllCaps = false
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            letterSpacing = 0.05f
            background = fundoBotao(fundoCor)
            stateListAnimator = null
            minHeight = dp(56)
            setTextColor(corTexto); setPadding(dp(12), dp(15), dp(12), dp(17))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
            pressionavel(this)
            setOnClickListener { vibrar(); acao() }
        }

    private fun desenharAbas() {
        barraAbas.removeAllViews()
        val abas = listOf(
            "aba_portaria" to "Portaria", "aba_historico" to "Histórico",
            "aba_listas" to "Listas", "aba_regras" to "Regras")
        abas.forEachIndexed { i, (icone, nome) ->
            val ativo = i == abaAtual
            val cor = if (ativo) Color.parseColor("#141414") else secundario
            val aba = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                minimumHeight = dp(70)
                clipChildren = false; clipToPadding = false
                background = GradientDrawable().apply {
                    setColor(if (ativo) ambar else Color.TRANSPARENT)
                    cornerRadius = dp(4).toFloat()
                }
                isClickable = true; isFocusable = true
                contentDescription = "Aba $nome" + if (ativo) ", selecionada" else ""
                layoutParams = LinearLayout.LayoutParams(0, dp(70), 1f).apply {
                    if (i > 0) leftMargin = dp(4)
                    if (i < 3) rightMargin = dp(4)
                }
                setOnClickListener {
                    if (i != abaAtual) { feedback("tick"); mostrarAba(i) }
                    else {
                        feedback("tick")
                        rolagem.smoothScrollTo(0, 0)
                        animate().scaleX(1.1f).scaleY(1.1f).setDuration(130)
                            .withEndAction {
                                animate().scaleX(1f).scaleY(1f).setDuration(320)
                                    .setInterpolator(OvershootInterpolator(2.8f)).start()
                            }.start()
                    }
                }
            }
            pressionavel(aba)
            if (ativo) aba.post {
                aba.scaleX = 0.92f; aba.scaleY = 0.92f
                aba.animate().scaleX(1f).scaleY(1f).setDuration(380)
                    .setInterpolator(OvershootInterpolator(2.8f)).start()
            }
            // Caixa de tamanho fixo e centrada: sem isto, o LinearLayout
            // vertical estica a caixa pra largura toda da aba e o icone cola
            // na esquerda, brigando com o nome centrado embaixo.
            val caixaIcone = FrameLayout(this).apply {
                clipChildren = false; clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(36)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            }
            caixaIcone.addView(IconeView(this, icone, Color.TRANSPARENT, cor, 30).apply {
                layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER)
            })
            if (i == 1) {
                val agoraMs = System.currentTimeMillis()
                val hojeQtd = historico().count { agoraMs - it.first < 24 * 60 * 60 * 1000L }
                if (hojeQtd > 0) caixaIcone.addView(
                    texto(hojeQtd.toString(), 10f, Color.parseColor("#141414"), true).apply {
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            setColor(ambar); cornerRadius = 999f
                        }
                        setPadding(dp(5), dp(1), dp(5), dp(1))
                        layoutParams = FrameLayout.LayoutParams(-2, -2).apply {
                            gravity = Gravity.TOP or Gravity.END
                            topMargin = -dp(4); rightMargin = -dp(2)
                        }
                    })
            }
            aba.addView(caixaIcone)
            aba.addView(texto(nome, 13f, cor, ativo).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0)
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            })
            barraAbas.addView(aba)
        }
    }

    private fun mostrarAba(i: Int) {
        tarefaContagem?.let { relogio.removeCallbacks(it) }
        tarefaContagem = null
        val direcao = when {
            i > abaAtual -> 1
            i < abaAtual -> -1
            else -> 0
        }
        abaAtual = i; desenharAbas(); conteudo.removeAllViews()
        conteudo.alpha = 1f; conteudo.translationY = 0f; conteudo.translationX = 0f
        when (i) { 0 -> abaPortaria(); 1 -> abaHistorico(); 2 -> abaListas(); else -> abaRegras() }
        animarEntrada(direcao)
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
        var agora = System.currentTimeMillis()
        val hoje = hist.count { agora - it.first < 24 * 60 * 60 * 1000L }
        var porteiraAberta = agora < p.getLong("liberado_ate", 0L)
        var emFoco = agora < p.getLong("foco_ate", 0L)
        var panico = p.getBoolean("panico", false)
        var noite = p.getBoolean("silencio_noite", false)

        cabecalho("Porteiro", "Menos spam. Você decide quem passa.")

        val heroi = cartao().apply {
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141414"))
                cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
                setStroke(dp(2), ambar)
            }
            elevation = 0f
        }
        fun corClima() = when {
            panico -> Color.parseColor("#E5482E")
            porteiraAberta -> Color.parseColor("#1FA36B")
            emFoco -> Color.parseColor("#3E7CB1")
            else -> ambar
        }
        fun corSelo() = when {
            panico -> Color.parseColor("#FFB4A6")
            porteiraAberta -> Color.parseColor("#9FE3C2")
            emFoco -> Color.parseColor("#B9D9EF")
            else -> ambar
        }
        fun seloAtual() = when {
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
        val seloView = texto("●  ${seloAtual()}", 12f, Color.parseColor("#141414"), true).apply {
            letterSpacing = 0.14f
            background = GradientDrawable().apply {
                setColor(corSelo()); cornerRadius = dp(4).toFloat()
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
        }
        colunaNumero.addView(seloView)
        val numero = texto("0", 88f, Color.WHITE, true).apply {
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            setPadding(0, dp(4), 0, 0)
        }
        colunaNumero.addView(numero)
        // selo de plantao respirando
        seloView.post {
            seloView.animate().scaleX(1.07f).scaleY(1.07f).setDuration(750)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        seloView.animate().scaleX(1f).scaleY(1f).setDuration(750)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }.start()
        }
        colunaNumero.addView(texto("chamadas barradas hoje", 15f,
            Color.parseColor("#E8E2D2")))
        seloView.isClickable = true
        seloView.contentDescription = "Estado da portaria. Toque para ouvir o porteiro."
        seloView.setOnClickListener {
            feedback("carimbo")
            seloView.animate().scaleX(1.16f).scaleY(1.16f).setDuration(120)
                .withEndAction {
                    seloView.animate().scaleX(1f).scaleY(1f).setDuration(340)
                        .setInterpolator(OvershootInterpolator(3f)).start()
                }.start()
            aviso(when {
                panico -> "Bloqueio total: só contatos e VIP"
                porteiraAberta -> "Porteira aberta, todo mundo passa"
                emFoco -> "Modo foco: só contatos e VIP"
                else -> "De plantão, barrando spam"
            })
        }
        numero.isClickable = true
        numero.contentDescription = "Chamadas barradas hoje. Toque para contar de novo."
        numero.setOnClickListener {
            feedback("tick")
            numero.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120)
                .withEndAction {
                    numero.animate().scaleX(1f).scaleY(1f).setDuration(320)
                        .setInterpolator(OvershootInterpolator(2.6f)).start()
                }.start()
            if (hoje > 0) ValueAnimator.ofInt(0, hoje).apply {
                duration = 700; interpolator = DecelerateInterpolator()
                addUpdateListener { numero.text = (it.animatedValue as Int).toString() }
                start()
            }
        }
        topoHeroi.addView(colunaNumero, LinearLayout.LayoutParams(0, -2, 1f))
        fun poseAtual() = when {
            panico -> "panico"
            porteiraAberta -> "aberta"
            emFoco -> "foco"
            else -> "plantao"
        }
        val mascote = MascoteView(this, poseAtual())
        topoHeroi.addView(mascote, LinearLayout.LayoutParams(dp(112), dp(112)))
        mascote.post { mascote.animar() }
        heroi.addView(topoHeroi)
        // balão de fala do porteiro: ensina os gestos e reage ao toque
        val fala = texto("Arraste a cancela com o dedo. Toque em mim também.",
            14f, Color.parseColor("#141414"), true).apply {
            background = GradientDrawable().apply {
                setColor(ambar); cornerRadius = dp(4).toFloat()
            }
            setPadding(dp(13), dp(9), dp(13), dp(9))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
                .apply { gravity = Gravity.END; bottomMargin = dp(2) }
        }
        heroi.addView(fala)
        var indiceFala = 0
        mascote.aoTocar = {
            feedback("tick")
            val frases = when {
                panico -> listOf("Ninguém passa sem estar na agenda.",
                    "Pânico ligado. Eu seguro a porta.", "Contato e VIP, só.")
                porteiraAberta -> listOf("Porteira aberta, pode entrar!",
                    "A cancela desce sozinha quando acabar o tempo.",
                    "Arrasta a cancela pra baixo pra fechar antes.")
                emFoco -> listOf("Shhh. Modo foco, só contatos.",
                    "Volto em 1 hora. Quer dizer, eles voltam.",
                    "Spam agora não, obrigado.")
                hist.isEmpty() -> listOf("Portaria tranquila por aqui.",
                    "Nenhum spam tentou ainda. Tô de olho.",
                    "Arrasta a cancela pra cima e vê o que acontece.")
                else -> listOf("Já barrei $hoje hoje. Segue o plantão.",
                    "Quem foi barrado tá no histórico, com o motivo.",
                    "Desliza o dedo pro lado pra trocar de aba.")
            }
            fala.text = frases[indiceFala % frases.size]; indiceFala++
            fala.alpha = 0f; fala.scaleX = 0.9f; fala.scaleY = 0.9f
            fala.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(340)
                .setInterpolator(OvershootInterpolator(2.2f)).start()
        }
        var acaoPorteira: ((Boolean) -> Unit)? = null
        val cancela = CancelaView(this, if (porteiraAberta) 38f else 0f)
        cancela.aberta = porteiraAberta
        cancela.corEstado = corClima()
        heroi.background = LayerDrawable(arrayOf(GradientDrawable().apply {
            setColor(Color.parseColor("#141414"))
            cornerRadius = dp(4).toFloat(); setStroke(dp(2), corClima())
        }, TexturaDrawable(Color.TRANSPARENT, true)))
        fala.background = GradientDrawable().apply {
            setColor(corSelo()); cornerRadius = dp(4).toFloat()
        }
        cancela.aoSoltar = { aberta -> acaoPorteira?.invoke(aberta) }
        heroi.addView(cancela)
        cancela.post {
            // aceno de entrada: sobe um pouquinho e assenta no estado real
            cancela.animarPara(if (porteiraAberta) 38f else 9f)
            cancela.postDelayed({
                cancela.animarPara(if (porteiraAberta) 38f else 0f)
            }, 620)
        }
        fun descricaoAtual() = when {
            panico -> "Pânico ligado: só contatos e VIP passam."
            porteiraAberta -> "Todo mundo passa por enquanto. A cancela desce sozinha ao acabar o tempo."
            emFoco -> "Foco ligado: só contatos e VIP passam."
            hist.isEmpty() -> "Portaria tranquila. Quando o spam tentar, aparece aqui com o motivo."
            else -> "Tentativas barradas ficam registradas no histórico."
        }
        val descricaoHeroi = texto(descricaoAtual(), 16f, Color.parseColor("#E8E2D2"))
            .apply { setPadding(0, dp(6), 0, dp(8)) }
        heroi.addView(descricaoHeroi)
        heroi.addView(PicoteView(this, Color.argb(120, 245, 242, 234)))
        val nivelNome = when (p.getString("nivel", "equilibrado")) {
            "leve" -> "Leve"; "trancado" -> "Trancado"; else -> "Equilibrado"
        }
        fun contarRegras() = listOf("so_contatos" to false, "ocultos" to true,
            "repetidas" to true, "silencio_noite" to false, "panico" to false)
            .count { (chave, padrao) -> p.getBoolean(chave, padrao) }
        val resumo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(14))
        }
        fun dado(valor: String, rotulo: String, peso: Float): TextView {
            val coluna = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val valorView = texto(valor, 20f, Color.WHITE, true).apply {
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
            coluna.addView(valorView)
            coluna.addView(texto(rotulo, 12f, Color.parseColor("#C9C2AC")))
            resumo.addView(coluna, LinearLayout.LayoutParams(0, -2, peso))
            return valorView
        }
        dado(hist.size.toString(), "no histórico", 1f)
        dado(nivelNome, "nível atual", 1.2f)
        val regrasValor = dado("${contarRegras()} de 5", "regras ligadas", 1f)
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
        heroi.addView(texto("ÚLTIMOS 7 DIAS · TOQUE NUMA BARRA", 11f,
            Color.parseColor("#E8E2D2"), true).apply { letterSpacing = 0.18f })
        val semana = SemanaView(this, valores, rotulos)
        heroi.addView(semana)
        semana.post { semana.animar() }
        val legendaSemana = texto("Hoje: $hoje barrada${if (hoje == 1) "" else "s"}.",
            13f, Color.parseColor("#E8E2D2"))
        heroi.addView(legendaSemana)
        semana.aoTocarBarra = { indice, valor, rotulo ->
            feedback("tick")
            val quando = if (indice == 6) "Hoje" else "Dia $rotulo"
            legendaSemana.text = "$quando: $valor barrada${if (valor == 1) "" else "s"}."
            legendaSemana.alpha = 0.3f
            legendaSemana.animate().alpha(1f).setDuration(260).start()
        }
        conteudo.addView(heroi)

        if (hoje > 0) {
            numero.post {
                ValueAnimator.ofInt(0, hoje).apply {
                    duration = 850; interpolator = DecelerateInterpolator()
                    addUpdateListener { numero.text = (it.animatedValue as Int).toString() }
                    start()
                }
            }
        } else numero.text = "0"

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
            feedback("carimbo"); ativarProtecao()
        })

        // tiles de ação rápida 2x2. Tocar num tile atualiza só o estado no
        // lugar (selo, mascote, descrição, cancela e os tiles); nada de
        // mostrarAba(0) aqui, que apagava a tela, reconstruía tudo e
        // reiniciava a animação de entrada a cada toque na cancela.
        class TileRefs(val raiz: LinearLayout, val topo: LinearLayout,
                       val subtitulo: TextView, val titulo: String) {
            var selo: TextView? = null
        }
        fun fundoTile(ativo: Boolean) = GradientDrawable().apply {
            setColor(if (ativo) ativoBg else superficie)
            cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
            setStroke(if (ativo) dp(2) else dp(1), if (ativo) verde else borda)
        }
        fun seloLigado() = texto("LIGADO", 10f, Color.parseColor("#141414"), true).apply {
            letterSpacing = 0.12f
            background = GradientDrawable().apply {
                setColor(ambar); cornerRadius = dp(4).toFloat()
            }
            setPadding(dp(7), dp(4), dp(7), dp(4))
        }
        fun tile(tipo: String, titulo: String, subtitulo: String, ativo: Boolean,
                 fundoIcone: Int, corIcone: Int, acao: () -> Unit): TileRefs {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(15), dp(16), dp(16))
                minimumHeight = dp(132)
                background = fundoTile(ativo)
                elevation = 0f
                isClickable = true; isFocusable = true
                contentDescription = "$titulo. $subtitulo"
                pressionavel(this)
                setOnClickListener { acao() }
            }
            val topoTile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            topoTile.addView(IconeView(this, tipo, fundoIcone, corIcone, 44))
            topoTile.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            val subtituloView = texto(subtitulo, 14f, if (ativo) verdeEscuro else secundario)
            val refs = TileRefs(t, topoTile, subtituloView, titulo)
            if (ativo) { refs.selo = seloLigado(); topoTile.addView(refs.selo) }
            t.addView(topoTile)
            // ícone flutuando de leve, cada tile no seu ritmo
            topoTile.getChildAt(0)?.post {
                val iconeTile = topoTile.getChildAt(0)
                ValueAnimator.ofFloat(0f, -dp(3).toFloat()).apply {
                    duration = 1500 + (titulo.length % 5) * 180L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                    interpolator = DecelerateInterpolator()
                    addUpdateListener {
                        iconeTile.translationY = it.animatedValue as Float
                    }
                    start()
                }
            }
            t.addView(texto(titulo, 17f, tinta, true).apply { setPadding(0, dp(11), 0, dp(3)) })
            t.addView(subtituloView)
            return refs
        }
        /** Repinta um tile já na tela: fundo, subtítulo e selo, sem recriar a vista. */
        fun pintarTile(refs: TileRefs, subtitulo: String, ativo: Boolean) {
            refs.raiz.background = fundoTile(ativo)
            refs.subtitulo.text = subtitulo
            refs.subtitulo.setTextColor(if (ativo) verdeEscuro else secundario)
            refs.raiz.contentDescription = "${refs.titulo}. $subtitulo"
            if (ativo && refs.selo == null) {
                refs.selo = seloLigado(); refs.topo.addView(refs.selo)
                refs.selo?.apply {
                    scaleX = 0.4f; scaleY = 0.4f; alpha = 0f
                    animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(380)
                        .setInterpolator(OvershootInterpolator(3f)).start()
                }
                refs.topo.getChildAt(0)?.apply {
                    animate().rotation(-9f).setDuration(110).withEndAction {
                        animate().rotation(7f).setDuration(110).withEndAction {
                            animate().rotation(0f).setDuration(160)
                                .setInterpolator(OvershootInterpolator(2.4f)).start()
                        }.start()
                    }.start()
                }
            } else if (!ativo && refs.selo != null) {
                refs.topo.removeView(refs.selo); refs.selo = null
            }
        }
        fun restante(ate: Long): String {
            val min = ((ate - agora) / 60000).coerceAtLeast(1)
            return if (min >= 60) "faltam ${min / 60}h${if (min % 60 > 0) " ${min % 60}min" else ""}"
                   else "faltam $min min"
        }
        lateinit var tilePorteira: TileRefs
        lateinit var tileFoco: TileRefs
        lateinit var tileNoite: TileRefs
        lateinit var tilePanico: TileRefs
        /** Atualiza só o que o estado muda, nas vistas que já estão na tela.
         *  A cancela anima a partir do ângulo atual; mascote, gráfico, número
         *  e entrada escalonada seguem sem reiniciar. */
        fun atualizarEstado(animarCancela: Boolean = true) {
            agora = System.currentTimeMillis()
            val seloNovo = "●  ${seloAtual()}"
            if (seloView.text != seloNovo) {
                seloView.text = seloNovo
                seloView.rotation = -5f
                seloView.animate().scaleX(1.3f).scaleY(1.3f).rotation(2f).setDuration(150)
                    .withEndAction {
                        seloView.animate().scaleX(1f).scaleY(1f).rotation(-1.5f).setDuration(360)
                            .setInterpolator(OvershootInterpolator(3f)).start()
                    }.start()
            }
            seloView.background = GradientDrawable().apply {
                setColor(corSelo()); cornerRadius = dp(4).toFloat()
            }
            // o clima inteiro muda: moldura da placa, bilhete e luz da cancela
            heroi.background = LayerDrawable(arrayOf(GradientDrawable().apply {
                setColor(Color.parseColor("#141414"))
                cornerRadius = dp(4).toFloat(); setStroke(dp(2), corClima())
            }, TexturaDrawable(Color.TRANSPARENT, true)))
            fala.background = GradientDrawable().apply {
                setColor(corSelo()); cornerRadius = dp(4).toFloat()
            }
            cancela.corEstado = corClima()
            mascote.pose = poseAtual()
            val descricaoNova = descricaoAtual()
            if (descricaoHeroi.text != descricaoNova) {
                descricaoHeroi.animate().alpha(0f).translationY(dp(6).toFloat())
                    .setDuration(150).withEndAction {
                        descricaoHeroi.text = descricaoNova
                        descricaoHeroi.animate().alpha(1f).translationY(0f)
                            .setDuration(320)
                            .setInterpolator(OvershootInterpolator(1.4f)).start()
                    }.start()
            }
            regrasValor.text = "${contarRegras()} de 5"
            cancela.aberta = porteiraAberta
            if (animarCancela) cancela.animarPara(if (porteiraAberta) 38f else 0f)
            pintarTile(tilePorteira,
                if (porteiraAberta) restante(p.getLong("liberado_ate", 0L)) + " · toque p/ fechar"
                else "10 min, todo mundo passa", porteiraAberta)
            pintarTile(tileFoco,
                if (emFoco) restante(p.getLong("foco_ate", 0L)) + " · toque p/ encerrar"
                else "1 hora, só contatos", emFoco)
            pintarTile(tileNoite,
                if (noite) "ligado · 22h às 7h" else "22h às 7h, só contatos", noite)
            pintarTile(tilePanico,
                if (panico) "ligado · toque p/ desligar" else "barra todo não-contato", panico)
            WidgetPorteiro.atualizarTodos(this)
        }
        /** Um caminho só pra abrir/fechar: tile, toque e arrasto da cancela. */
        fun definirPorteira(abrir: Boolean) {
            agora = System.currentTimeMillis()
            if (abrir == porteiraAberta) { atualizarEstado(); return }
            if (abrir) {
                p.edit().putLong("liberado_ate", agora + 10 * 60 * 1000L).apply()
                porteiraAberta = true
                feedback("cancela"); aviso("Porteira aberta por 10 minutos")
                mascote.reagir()
            } else {
                p.edit().putLong("liberado_ate", 0L).apply(); porteiraAberta = false
                feedback("cancela"); aviso("Porteira fechada")
            }
            atualizarEstado()
        }
        acaoPorteira = { aberta -> definirPorteira(aberta) }
        val linha1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tilePorteira = tile("porteira", "Abrir porteira",
            if (porteiraAberta) restante(p.getLong("liberado_ate", 0L)) + " · toque p/ fechar"
            else "10 min, todo mundo passa", porteiraAberta,
            Color.parseColor("#FBEBC2"), Color.parseColor("#7A5600")) {
            definirPorteira(!porteiraAberta)
        }
        linha1.addView(tilePorteira.raiz.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { rightMargin = dp(6); bottomMargin = dp(12) } })
        tileFoco = tile("foco", "Modo foco",
            if (emFoco) restante(p.getLong("foco_ate", 0L)) + " · toque p/ encerrar"
            else "1 hora, só contatos", emFoco,
            Color.parseColor("#E8E2D2"), Color.parseColor("#084C3E")) {
            agora = System.currentTimeMillis()
            if (emFoco) {
                p.edit().putLong("foco_ate", 0L).apply(); emFoco = false
                feedback("tick"); aviso("Modo foco encerrado")
            } else {
                p.edit().putLong("foco_ate", agora + 60 * 60 * 1000L).apply(); emFoco = true
                feedback("tick"); aviso("Modo foco ligado por 1 hora")
            }
            atualizarEstado()
        }
        linha1.addView(tileFoco.raiz.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { leftMargin = dp(6); bottomMargin = dp(12) } })
        conteudo.addView(linha1)

        val linha2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tileNoite = tile("noite", "Silêncio à noite",
            if (noite) "ligado · 22h às 7h" else "22h às 7h, só contatos", noite,
            Color.parseColor("#DCE8EC"), Color.parseColor("#0E2A2E")) {
            noite = !noite
            p.edit().putBoolean("silencio_noite", noite).apply(); feedback("tick")
            aviso(if (noite) "Silêncio à noite ligado" else "Silêncio à noite desligado")
            atualizarEstado()
        }
        linha2.addView(tileNoite.raiz.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { rightMargin = dp(6); bottomMargin = dp(12) } })
        tilePanico = tile("panico", "Pânico",
            if (panico) "ligado · toque p/ desligar" else "barra todo não-contato", panico,
            Color.parseColor("#F8E3DF"), Color.parseColor("#B93425")) {
            panico = !panico
            p.edit().putBoolean("panico", panico).apply()
            feedback(if (panico) "carimbo" else "tick")
            aviso(if (panico) "Pânico ligado" else "Pânico desligado")
            atualizarEstado()
        }
        linha2.addView(tilePanico.raiz.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { leftMargin = dp(6); bottomMargin = dp(12) } })
        conteudo.addView(linha2)
        // toque longo: porteira por 30 min, foco por 2 horas
        tilePorteira.raiz.setOnLongClickListener {
            agora = System.currentTimeMillis()
            p.edit().putLong("liberado_ate", agora + 30 * 60 * 1000L).apply()
            porteiraAberta = true; feedback("cancela")
            aviso("Porteira aberta por 30 minutos"); mascote.reagir()
            atualizarEstado(); true
        }
        tileFoco.raiz.setOnLongClickListener {
            agora = System.currentTimeMillis()
            p.edit().putLong("foco_ate", agora + 2 * 60 * 60 * 1000L).apply()
            emFoco = true; feedback("carimbo")
            aviso("Modo foco por 2 horas"); atualizarEstado(); true
        }

        // plantão vivo: a cada 20s o tempo restante anda e o que expirou
        // desce sozinho, tudo atualizado no lugar, sem recarregar a tela
        val tarefa = object : Runnable {
            override fun run() {
                if (abaAtual != 0) return
                agora = System.currentTimeMillis()
                var mudou = false
                if (porteiraAberta && agora >= p.getLong("liberado_ate", 0L)) {
                    porteiraAberta = false; mudou = true
                    feedback("cancela"); aviso("Porteira fechou sozinha")
                }
                if (emFoco && agora >= p.getLong("foco_ate", 0L)) {
                    emFoco = false; mudou = true
                    aviso("Modo foco terminou")
                }
                atualizarEstado(animarCancela = mudou)
                relogio.postDelayed(this, 20000)
            }
        }
        tarefaContagem = tarefa
        relogio.postDelayed(tarefa, 20000)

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
            "prefixo" -> "Prefixo de spam" to (Color.parseColor("#E8E2D2") to Color.parseColor("#084C3E"))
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
            dormindo.aoTocar = {
                feedback("tick")
                aviso("Ele dorme, mas a guarita não. Spam cai do mesmo jeito.")
            }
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
                    setColor(Color.parseColor("#141414"))
                    cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
                }
            }
            val tituloResumo = texto("0 hoje · ${hist.size} no total", 24f, Color.WHITE, true)
                .apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
            resumo.addView(tituloResumo)
            tituloResumo.post {
                ValueAnimator.ofInt(0, hoje).apply {
                    duration = 800; interpolator = DecelerateInterpolator()
                    addUpdateListener {
                        tituloResumo.text = "${it.animatedValue} hoje · ${hist.size} no total"
                    }
                    start()
                }
            }
            resumo.addView(texto(
                if (motivoTopo != null)
                    "Motivo mais comum: ${motivoTopo.key} (${motivoTopo.value}x). Toque numa chamada para permitir ou barrar sempre."
                else "Toque numa chamada para permitir ou barrar sempre.",
                15f, Color.parseColor("#E8E2D2")).apply { setPadding(0, dp(5), 0, 0) })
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
                    pressionavel(this)
                    setOnClickListener { feedback("tick"); folhaHistorico(quando, numero, motivo) }
                }
                val textos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                textos.addView(texto(numero.ifEmpty { "Número oculto" }, 18f, tinta, true).apply {
                    fontFeatureSettings = "tnum"
                })
                textos.addView(texto(
                    if (quando > 0) formato.format(java.util.Date(quando)) else "horário desconhecido",
                    14f, secundario).apply { setPadding(0, dp(3), 0, 0) })
                linha.addView(textos, LinearLayout.LayoutParams(0, -2, 1f))
                val etiqueta = texto(rotulo, 12f, cores.second, true).apply {
                    background = GradientDrawable().apply {
                        setColor(cores.first); cornerRadius = dp(4).toFloat()
                    }
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                }
                linha.addView(etiqueta)
                etiqueta.scaleX = 0.5f; etiqueta.scaleY = 0.5f; etiqueta.alpha = 0f
                etiqueta.animate().scaleX(1f).scaleY(1f).alpha(1f)
                    .setStartDelay((minOf(indice, 12) * 48 + 160).toLong())
                    .setDuration(380)
                    .setInterpolator(OvershootInterpolator(2.8f)).start()
                talao.addView(linha)
                linha.alpha = 0f; linha.translationX = dp(26).toFloat()
                linha.animate().alpha(1f).translationX(0f)
                    .setStartDelay((minOf(indice, 12) * 48).toLong())
                    .setDuration(460)
                    .setInterpolator(OvershootInterpolator(1.2f)).start()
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
                setColor(superficie); cornerRadius = dp(4).toFloat(); setStroke(dp(1), borda)
            }
            minHeight = dp(56)
            contentDescription = "Buscar nas listas"
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        }
        busca.setOnFocusChangeListener { _, temFoco ->
            busca.background = GradientDrawable().apply {
                setColor(superficie); cornerRadius = dp(4).toFloat()
                setStroke(if (temFoco) dp(2) else dp(1), if (temFoco) verde else borda)
            }
            busca.animate().scaleX(if (temFoco) 1.015f else 1f)
                .scaleY(if (temFoco) 1.015f else 1f).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.6f)).start()
        }
        conteudo.addView(busca)
        val area = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        conteudo.addView(area)

        fun desenharSecoes(animar: Boolean = false) {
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
                    isClickable = true
                    contentDescription = "Seção $titulo"
                    setOnClickListener {
                        feedback("tick")
                        animate().rotation(-12f).scaleX(1.2f).scaleY(1.2f)
                            .setDuration(140).withEndAction {
                                animate().rotation(0f).scaleX(1f).scaleY(1f)
                                    .setDuration(380)
                                    .setInterpolator(OvershootInterpolator(2.8f)).start()
                            }.start()
                    }
                })
                topoSecao.addView(texto(titulo, 21f, tinta, true),
                    LinearLayout.LayoutParams(0, -2, 1f))
                topoSecao.addView(texto(todos.size.toString(), 14f,
                    Color.parseColor("#102A2C"), true).apply {
                    background = GradientDrawable().apply {
                        setColor(ambar); cornerRadius = dp(4).toFloat()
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
                            setColor(Color.TRANSPARENT); cornerRadius = dp(4).toFloat()
                            setStroke(dp(1), vermelho)
                        }
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        pressionavel(this)
                        setOnClickListener {
                            val novo = (p.getStringSet(chave, padrao) ?: padrao).toMutableSet()
                            novo.remove(item); p.edit().putStringSet(chave, novo).apply()
                            feedback("tick"); aviso("Removido de $titulo")
                            linha.animate().alpha(0f).translationX(dp(60).toFloat())
                                .setDuration(240)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction { desenharSecoes() }.start()
                        }
                    })
                    c.addView(linha)
                }
                val campo = EditText(this).apply {
                    hint = "Adicionar número ou prefixo"; textSize = 16f
                    setTextColor(tinta); setHintTextColor(secundario)
                    inputType = android.text.InputType.TYPE_CLASS_PHONE
                    background = GradientDrawable().apply {
                        setColor(superficie2); cornerRadius = dp(4).toFloat()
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
                        feedback("carimbo"); aviso("Adicionado à lista")
                        desenharSecoes(animar = true)
                    }
                })
                area.addView(c)
            }
            secao("Barrados", "Estes números nunca tocam.", "numeros", emptySet(),
                "barrados", Color.parseColor("#F8E3DF"), Color.parseColor("#B93425"))
            secao("VIP", "Passam sempre, mesmo no modo foco e à noite.", "vip", emptySet(),
                "vip", Color.parseColor("#E8E2D2"), Color.parseColor("#084C3E"))
            secao("Prefixos", "Todo número começando assim cai. 0800 e 0300 já vêm de fábrica.",
                "prefixos", setOf("0800", "0300"),
                "prefixos", Color.parseColor("#FBEBC2"), Color.parseColor("#7A5600"))
            if (animar) {
                for (i in 0 until area.childCount) {
                    val secaoView = area.getChildAt(i)
                    secaoView.alpha = 0f; secaoView.translationY = dp(22).toFloat()
                    secaoView.animate().alpha(1f).translationY(0f)
                        .setStartDelay((i * 70).toLong()).setDuration(460)
                        .setInterpolator(OvershootInterpolator(1.25f)).start()
                }
            }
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
        // referências pra trocar de nível no lugar, sem reconstruir a tela
        val caixasNivel = mutableListOf<Triple<String, LinearLayout, TextView>>()
        val interruptores = mutableMapOf<String, Switch>()
        var atualizandoInterruptores = false
        lateinit var descricaoNivel: TextView
        fun fundoNivel(selecionado: Boolean) = GradientDrawable().apply {
            setColor(if (selecionado) ativoBg else superficie)
            cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
            setStroke(if (selecionado) dp(2) else dp(1),
                if (selecionado) verde else borda)
        }
        fun pintarNiveis(atual: String) {
            caixasNivel.forEach { (chave, caixa, rotulo) ->
                val selecionado = chave == atual
                caixa.background = fundoNivel(selecionado)
                caixa.contentDescription = "Nível " +
                    niveis.first { it.first == chave }.second +
                    if (selecionado) ", selecionado" else ""
                rotulo.text = when {
                    selecionado -> "selecionado"
                    chave == "equilibrado" -> "recomendado"
                    else -> "toque p/ usar"
                }
                rotulo.setTextColor(
                    if (selecionado || chave == "equilibrado") verdeEscuro else secundario)
            }
        }
        fun sincronizarInterruptores() {
            atualizandoInterruptores = true
            val padroes = mapOf("ocultos" to true, "repetidas" to true)
            interruptores.forEach { (chave, interruptor) ->
                if (chave != "tema_escuro")
                    interruptor.isChecked = p.getBoolean(chave, padroes[chave] ?: false)
            }
            atualizandoInterruptores = false
        }
        val linhaNiveis = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        niveis.forEachIndexed { idx, (chave, nome, _) ->
            val selecionado = chave == nivelAtual
            val caixa = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(14), dp(8), dp(14))
                minimumHeight = dp(118)
                background = fundoNivel(selecionado)
                isClickable = true; isFocusable = true
                contentDescription = "Nível $nome" + if (selecionado) ", selecionado" else ""
                pressionavel(this)
                setOnClickListener {
                    // troca no lugar: caixas, descrição e interruptores abaixo
                    // se ajustam sem apagar a tela nem reiniciar animação
                    aplicarNivel(chave); feedback("carimbo")
                    aviso("Nível $nome aplicado")
                    pintarNiveis(chave)
                    descricaoNivel.text = niveis.first { it.first == chave }.third
                    sincronizarInterruptores()
                    animate().scaleX(1.06f).scaleY(1.06f).setDuration(130)
                        .withEndAction {
                            animate().scaleX(1f).scaleY(1f).setDuration(360)
                                .setInterpolator(OvershootInterpolator(2.8f)).start()
                        }.start()
                }
            }
            val (iconeNivel, fundoNivel, corNivel) = when (chave) {
                "leve" -> Triple("leve", Color.parseColor("#FBEBC2"),
                    Color.parseColor("#7A5600"))
                "trancado" -> Triple("trancado", Color.parseColor("#F8E3DF"),
                    Color.parseColor("#B93425"))
                else -> Triple("equilibrado", Color.parseColor("#E8E2D2"),
                    Color.parseColor("#084C3E"))
            }
            caixa.addView(IconeView(this, iconeNivel, fundoNivel, corNivel, 44))
            caixa.addView(texto(nome, 16f, tinta, true)
                .apply { setPadding(0, dp(9), 0, dp(2)) })
            val rotuloNivel = texto(
                when {
                    selecionado -> "selecionado"
                    chave == "equilibrado" -> "recomendado"
                    else -> "toque p/ usar"
                }, 12f, if (selecionado || chave == "equilibrado") verdeEscuro else secundario,
                selecionado || chave == "equilibrado")
            caixa.addView(rotuloNivel)
            caixasNivel.add(Triple(chave, caixa, rotuloNivel))
            linhaNiveis.addView(caixa, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (idx > 0) leftMargin = dp(6)
                if (idx < 2) rightMargin = dp(6)
                bottomMargin = dp(10)
            })
        }
        conteudo.addView(linhaNiveis)
        descricaoNivel = texto(niveis.first { it.first == nivelAtual }.third,
            15f, secundario).apply { setPadding(0, 0, 0, dp(18)) }
        conteudo.addView(descricaoNivel)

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
            val interruptor = Switch(this).apply {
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
                    if (atualizandoInterruptores) return@setOnCheckedChangeListener
                    // ao desligar a vibracao, o feedback vibra antes de gravar;
                    // ao ligar, grava antes pra ja responder no gesto
                    if (v) { p.edit().putBoolean(chave, true).apply(); feedback("tick") }
                    else { feedback("tick"); p.edit().putBoolean(chave, false).apply() }
                    // o ícone da regra pula junto com o interruptor
                    linha.getChildAt(0)?.apply {
                        animate().scaleX(1.18f).scaleY(1.18f)
                            .rotation(if (v) -7f else 7f).setDuration(130)
                            .withEndAction {
                                animate().scaleX(1f).scaleY(1f).rotation(0f)
                                    .setDuration(340)
                                    .setInterpolator(OvershootInterpolator(2.6f)).start()
                            }.start()
                    }
                }
            }
            interruptores[chave] = interruptor
            linha.addView(interruptor)
            c.isClickable = true
            c.contentDescription = "$titulo. Toque para ligar ou desligar."
            pressionavel(c)
            c.setOnClickListener { interruptor.isChecked = !interruptor.isChecked }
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
            Color.parseColor("#E8E2D2"), Color.parseColor("#084C3E"))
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
        regra("Vibração", "Batida forte de confirmação ao tocar nas ações.",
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
                        feedback("tick")
                        conteudo.postDelayed({ recreate() }, 190)
                    }
                }
            }
        }

        // teste direto de vibracao, sem som
        val cartaoTeste = cartao()
        cartaoTeste.addView(texto("Testar vibração", 18f, tinta, true))
        cartaoTeste.addView(texto(
            "As ações não fazem mais barulho, só vibram. O teste vibra mesmo " +
            "com o interruptor desligado.",
            15f, secundario).apply { setPadding(0, dp(4), 0, dp(14)) })
        cartaoTeste.addView(botao("Vibrar agora", verde, Color.WHITE) {
            feedback("carimbo", forcar = true)
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2) })
        conteudo.addView(cartaoTeste)

        // backup das regras
        conteudo.addView(texto("Backup das regras", 19f, tinta, true)
            .apply { setPadding(0, dp(10), 0, dp(4)) })
        conteudo.addView(texto(
            "Exporte suas regras e listas num arquivo e importe em outro aparelho. O histórico não vai junto.",
            15f, secundario).apply { setPadding(0, 0, 0, dp(12)) })
        val linhaBackup = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linhaBackup.addView(botao("Exportar", verde, Color.WHITE) { vibrar(); exportarRegras() }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { rightMargin = dp(6) } })
        linhaBackup.addView(botao("Importar", superficie, tinta) { vibrar(); importarRegras() }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                .apply { leftMargin = dp(6) } })
        conteudo.addView(linhaBackup)

        conteudo.addView(texto("Tudo fica neste aparelho. Nenhum número sai daqui. Ícones Lucide (ISC).",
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
                cornerRadii = floatArrayOf(dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat(), dp(4).toFloat())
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
                feedback("carimbo"); aviso("$numero agora é VIP e passa sempre")
                dialogo.dismiss()
            })
            folha.addView(botao("Barrar sempre", superficie, vermelho) {
                val barrados = (p.getStringSet("numeros", emptySet()) ?: emptySet()).toMutableSet()
                barrados.add(numero)
                val vip = (p.getStringSet("vip", emptySet()) ?: emptySet()).toMutableSet()
                vip.remove(numero)
                p.edit().putStringSet("numeros", barrados).putStringSet("vip", vip).apply()
                feedback("cancela"); aviso("$numero entrou na lista de barrados")
                dialogo.dismiss()
            })
        }
        folha.addView(botao("Fechar", superficie, secundario) { vibrar(); dialogo.dismiss() })
        var folhaY = 0f
        folha.setOnTouchListener { vista, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN -> { folhaY = evento.rawY; false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (evento.rawY - folhaY).coerceAtLeast(0f)
                    if (dy > dp(8)) { vista.translationY = dy; true } else false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (vista.translationY > dp(110)) {
                        feedback("tick"); dialogo.dismiss()
                    } else vista.animate().translationY(0f).setDuration(320)
                        .setInterpolator(OvershootInterpolator(1.8f)).start()
                    true
                }
                else -> false
            }
        }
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
            "panico", "vibracao", "tema_escuro")) {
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
                "panico", "vibracao", "tema_escuro")) {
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
                    runOnUiThread { feedback("carimbo"); aviso("Regras exportadas") }
                } else if (requestCode == 42) {
                    val textoJson = contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText() ?: ""
                    val ok = aplicarJsonRegras(textoJson)
                    runOnUiThread {
                        if (ok) {
                            feedback("carimbo"); aviso("Regras importadas")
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
        mascote.aoTocar = {
            feedback("tick")
            aviso("Prazer, eu sou o porteiro. Spam aqui não passa.")
        }
        conteudo.addView(topo)
        conteudo.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(18))
        })

        fun passo(numeroPasso: String, titulo: String, explicacao: String): LinearLayout {
            val c = cartao()
            val cabeca = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            val seloPasso = texto(numeroPasso, 15f, Color.parseColor("#102A2C"), true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(ambar); cornerRadius = dp(4).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    .apply { rightMargin = dp(12) }
            }
            cabeca.addView(seloPasso)
            seloPasso.postDelayed({
                seloPasso.animate().scaleX(1.25f).scaleY(1.25f).setDuration(220)
                    .withEndAction {
                        seloPasso.animate().scaleX(1f).scaleY(1f).setDuration(420)
                            .setInterpolator(OvershootInterpolator(2.8f)).start()
                    }.start()
            }, numeroPasso.toLongOrNull()?.times(450L) ?: 0L)
            cabeca.addView(texto(titulo, 19f, tinta, true))
            c.addView(cabeca)
            c.addView(texto(explicacao, 15f, secundario).apply { setPadding(0, dp(10), 0, dp(12)) })
            conteudo.addView(c)
            return c
        }
        val passo1 = passo("1", "Ativar a proteção",
            "O Android vai pedir permissão pra o Porteiro barrar chamadas. Sem isso, ele só olha.")
        passo1.addView(botao("Ativar proteção", verde, Color.WHITE) {
            feedback("carimbo"); ativarProtecao()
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
                    aplicarNivel(chave); feedback("tick"); aviso("Nível $nome escolhido")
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
            feedback("carimbo")
            conteudo.gravity = Gravity.NO_GRAVITY
            barraAbas.visibility = View.VISIBLE
            mostrarAba(0)
        })
        conteudo.addView(texto("Agora não", 16f, secundario, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(52)
            setPadding(0, dp(14), 0, dp(16))
            pressionavel(this)
            setOnClickListener {
                feedback("tick")
                prefs().edit().putBoolean("onboarding_visto", true).apply()
                conteudo.gravity = Gravity.NO_GRAVITY
                barraAbas.visibility = View.VISIBLE
                mostrarAba(0)
            }
        })
        animarEntrada(0)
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
        val versaoAtual = 24 // versao 2.4
        val aviso = texto("Procurando atualização...", 14f, secundario)
        conteudo.addView(aviso)
        thread {
            try {
                val conexao = URL(
                    "https://api.github.com/repos/Infinity669/bloqueia-chamadas/releases/latest")
                    .openConnection().apply {
                        setRequestProperty("User-Agent", "PorteiroDeChamadas/2.2")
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
                                        setRequestProperty("User-Agent", "PorteiroDeChamadas/2.2")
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
                    } else aviso.text = "Você está na versão mais nova, 2.3."
                }
            } catch (e: Exception) {
                runOnUiThread { aviso.text = "Sem conexão para procurar atualização." }
            }
        }
    }
}
