package com.daniel.bloqueiachamadas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mascote porteiro desenhado em Canvas, vetor plano, paleta fechada.
 * Poses por estado: plantao (mão levantada barrando), aberta (joinha),
 * foco (placa "VOLTO EM 1H"), panico (dois braços pra cima),
 * dormindo (olhos fechados, quepe torto, zzz).
 */
class MascoteView(ctx: Context, poseInicial: String) : View(ctx) {
    /** Trocar a pose só redesenha; a animação de respiração segue rodando.
     *  Mudança de estado de verdade faz ele reagir com um pulinho. */
    var pose: String = poseInicial
        set(v) {
            val mudou = v != field
            field = v; invalidate()
            if (mudou && isAttachedToWindow) reagir()
        }
    /** Olhar seguindo o dedo: -1 esquerda, 1 direita. */
    var olharX = 0f
        set(v) { field = v; invalidate() }
    var olharY = 0f
        set(v) { field = v; invalidate() }
    /** Cabeça inclinando conforme o dedo arrasta sobre ele. */
    var inclinacao = 0f
        set(v) { field = v; invalidate() }
    /** Tonto de tanto toque: 1 logo depois, cai até 0. */
    var tonto = 0f
        set(v) { field = v; invalidate() }
    private var ultimoToque = 0L
    private val toquesRecentes = mutableListOf<Long>()
    private var animadorTonto: ValueAnimator? = null
    private var animadorOlhar: ValueAnimator? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val pele = Color.parseColor("#E8B08A")
    private val verde = Color.parseColor("#0E7C66")
    private val verdeEscuro = Color.parseColor("#0A5F4F")
    private val petroleo = Color.parseColor("#0E2A2E")
    private val ambar = Color.parseColor("#E8A317")
    private val osso = Color.parseColor("#F7F4EE")

    // respiração lenta / balanço do braço
    var fase = 0f
        set(v) { field = v; invalidate() }

    private var animador: ValueAnimator? = null
    private var animadorPulo: ValueAnimator? = null
    private var animadorBrilhos: ValueAnimator? = null
    /** Pulo de reação ao toque: 0 parado, sobe e volta com a curva do seno. */
    var pulo = 0f
        set(v) { field = v; invalidate() }
    /** Brilhos ao redor da cabeça depois do toque: 0 nasce, 1 some. */
    var brilhos = 1f
        set(v) { field = v; invalidate() }
    /** Chamado quando o Daniel toca no mascote. */
    var aoTocar: (() -> Unit)? = null

    init {
        isClickable = true
        contentDescription = "Mascote porteiro. Toque para ele falar, arraste para ele olhar, toque duas vezes para ele girar."
    }

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                olharPara(evento.x, evento.y)
                val agora = System.currentTimeMillis()
                // toque duplo: gira de alegria
                if (agora - ultimoToque < 360) {
                    animate().rotationBy(360f).setDuration(620)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.4f))
                        .start()
                }
                ultimoToque = agora
                // tocou demais, rápido demais: fica tonto
                toquesRecentes.add(agora)
                toquesRecentes.removeAll { agora - it > 2200 }
                if (toquesRecentes.size >= 6 && tonto == 0f) ficarTonto()
                reagir(); aoTocar?.invoke(); return true
            }
            MotionEvent.ACTION_MOVE -> { olharPara(evento.x, evento.y); return true }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                soltarOlhar(); return true
            }
        }
        return super.onTouchEvent(evento)
    }

    /** Olhos e cabeça acompanham o dedo sobre o mascote. */
    private fun olharPara(x: Float, y: Float) {
        animadorOlhar?.cancel()
        olharX = ((x / width.coerceAtLeast(1)) * 2f - 1f).coerceIn(-1f, 1f)
        olharY = ((y / height.coerceAtLeast(1)) * 2f - 1f).coerceIn(-1f, 1f)
        inclinacao = olharX * 7f
    }

    private fun soltarOlhar() {
        val deX = olharX; val deY = olharY; val deI = inclinacao
        animadorOlhar?.cancel()
        animadorOlhar = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 520
            interpolator = android.view.animation.OvershootInterpolator(1.8f)
            addUpdateListener {
                val f = it.animatedValue as Float
                olharX = deX * f; olharY = deY * f; inclinacao = deI * f
            }
            start()
        }
    }

    private fun ficarTonto() {
        toquesRecentes.clear()
        animadorTonto?.cancel()
        tonto = 1f
        animadorTonto = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 1900; interpolator = DecelerateInterpolator()
            addUpdateListener { tonto = it.animatedValue as Float }
            start()
        }
    }

    /** Pulo com squash e chuva de brilhos, sem parar a respiração. */
    fun reagir() {
        animadorPulo?.cancel(); animadorBrilhos?.cancel()
        animadorPulo = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640; interpolator = DecelerateInterpolator()
            addUpdateListener { pulo = it.animatedValue as Float }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { pulo = 0f }
                override fun onAnimationCancel(a: android.animation.Animator) { pulo = 0f }
            })
            start()
        }
        brilhos = 0f
        animadorBrilhos = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 850; interpolator = DecelerateInterpolator()
            addUpdateListener { brilhos = it.animatedValue as Float }
            start()
        }
    }

    fun animar() {
        // respeita a remoção de animações do sistema
        val escala = Settings.Global.getFloat(context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (escala == 0f) return
        animador?.cancel()
        animador = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 2400
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { fase = it.animatedValue as Float }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animador?.cancel(); animadorPulo?.cancel(); animadorBrilhos?.cancel()
        animadorTonto?.cancel(); animadorOlhar?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = (118 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(
            if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) MeasureSpec.getSize(w) else d,
            if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else d)
    }

    override fun onDraw(c: Canvas) {
        val u = width / 100f // unidade: grade 100x100
        val balanco = sin(fase.toDouble()).toFloat() * 1.6f * u
        // sombra no chao respirando junto
        p.style = Paint.Style.FILL
        p.color = Color.argb(46, 8, 40, 38)
        val sombra = 30f * u - balanco * 0.9f
        c.drawOval(RectF(50f * u - sombra, 95f * u, 50f * u + sombra, 100f * u), p)
        c.save()
        // pulo do toque: sobe, estica no ar e achata ao pousar
        val alturaPulo = if (pulo < 0.16f) -sin(pulo / 0.16f * Math.PI / 2).toFloat() * 0.35f
            else sin((pulo - 0.16f) / 0.84f * Math.PI).toFloat()
        c.translate(0f, -alturaPulo * 11f * u)
        val squash = if (pulo <= 0f || pulo >= 1f) 1f else 1f + alturaPulo * 0.07f -
            (if (pulo > 0.82f) (pulo - 0.82f) / 0.18f * 0.10f else 0f)
        c.scale(2f - squash, squash, 50f * u, 98f * u)
        // cabecinha inclinando de leve, vivo
        c.rotate(sin(fase.toDouble()).toFloat() * 1.6f + inclinacao +
            sin(fase.toDouble() * 3).toFloat() * 5f * tonto, 50f * u, 62f * u)
        if (pose == "dormindo") c.rotate(-4f, 50f * u, 55f * u)
        c.translate(0f, balanco * 0.35f)

        // braço esquerdo (atrás do corpo nas poses comuns)
        p.style = Paint.Style.STROKE; p.color = verdeEscuro; p.strokeWidth = 9f * u
        when (pose) {
            "panico" -> c.drawLine(34f * u, 68f * u, 16f * u, 40f * u + balanco, p)
            "foco" -> c.drawLine(34f * u, 70f * u, 24f * u, 84f * u, p)
            else -> c.drawLine(34f * u, 68f * u, 24f * u, 86f * u, p)
        }
        // mão esquerda
        p.style = Paint.Style.FILL; p.color = pele
        when (pose) {
            "panico" -> c.drawCircle(15f * u, 38f * u + balanco, 6f * u, p)
            "foco" -> c.drawCircle(23f * u, 85f * u, 5.5f * u, p)
            else -> c.drawCircle(23f * u, 88f * u, 5.5f * u, p)
        }

        // corpo: uniforme verde
        p.color = verde
        val corpo = Path().apply {
            moveTo(30f * u, 98f * u)
            lineTo(33f * u, 66f * u)
            quadTo(50f * u, 58f * u, 67f * u, 66f * u)
            lineTo(70f * u, 98f * u)
            close()
        }
        c.drawPath(corpo, p)
        // ombreiras do uniforme, com faixa âmbar
        p.color = verdeEscuro
        c.drawRoundRect(RectF(30f * u, 63f * u, 41f * u, 69f * u), 2f * u, 2f * u, p)
        c.drawRoundRect(RectF(59f * u, 63f * u, 70f * u, 69f * u), 2f * u, 2f * u, p)
        p.color = ambar
        c.drawRect(RectF(32f * u, 65.6f * u, 39f * u, 67.4f * u), p)
        c.drawRect(RectF(61f * u, 65.6f * u, 68f * u, 67.4f * u), p)
        // camisa, lapelas e gravata
        p.color = osso
        val gola = Path().apply {
            moveTo(42f * u, 62f * u); lineTo(50f * u, 72f * u); lineTo(58f * u, 62f * u)
            quadTo(50f * u, 58f * u, 42f * u, 62f * u); close()
        }
        c.drawPath(gola, p)
        p.color = verdeEscuro
        val lapelaE = Path().apply {
            moveTo(41f * u, 62f * u); lineTo(48f * u, 71f * u); lineTo(43f * u, 78f * u)
            lineTo(38f * u, 66f * u); close()
        }
        val lapelaD = Path().apply {
            moveTo(59f * u, 62f * u); lineTo(52f * u, 71f * u); lineTo(57f * u, 78f * u)
            lineTo(62f * u, 66f * u); close()
        }
        c.drawPath(lapelaE, p); c.drawPath(lapelaD, p)
        p.color = petroleo
        val gravata = Path().apply {
            moveTo(47.4f * u, 63f * u); lineTo(52.6f * u, 63f * u)
            lineTo(51.4f * u, 74f * u); lineTo(50f * u, 77.5f * u)
            lineTo(48.6f * u, 74f * u); close()
        }
        c.drawPath(gravata, p)
        c.drawRoundRect(RectF(47.2f * u, 60.5f * u, 52.8f * u, 65f * u), 1.2f * u, 1.2f * u, p)
        // fileira de botões e costura central
        p.style = Paint.Style.STROKE; p.color = verdeEscuro; p.strokeWidth = 1.1f * u
        c.drawLine(50f * u, 78f * u, 50f * u, 96f * u, p)
        p.style = Paint.Style.FILL; p.color = ambar
        c.drawCircle(50f * u, 81f * u, 2.1f * u, p)
        c.drawCircle(50f * u, 88f * u, 2.1f * u, p)
        c.drawCircle(50f * u, 95f * u, 2.1f * u, p)
        // bolso com lenço e crachá de identificação
        p.color = verdeEscuro
        c.drawRoundRect(RectF(34f * u, 79f * u, 44f * u, 87f * u), 1.5f * u, 1.5f * u, p)
        p.color = osso
        val lenco = Path().apply {
            moveTo(36f * u, 79f * u); lineTo(39f * u, 75.5f * u)
            lineTo(42f * u, 79f * u); close()
        }
        c.drawPath(lenco, p)
        p.color = ambar
        c.drawRoundRect(RectF(57f * u, 79f * u, 67f * u, 85f * u), 1.2f * u, 1.2f * u, p)
        p.color = petroleo
        c.drawRect(RectF(59f * u, 81f * u, 65f * u, 82.2f * u), p)
        c.drawRect(RectF(59f * u, 83.2f * u, 63.5f * u, 84.2f * u), p)
        // cinto com fivela
        p.color = petroleo
        c.drawRect(RectF(31f * u, 92.5f * u, 69f * u, 96f * u), p)
        p.color = ambar
        c.drawRoundRect(RectF(46.5f * u, 92.8f * u, 53.5f * u, 95.8f * u), 1f * u, 1f * u, p)

        // cabeça
        p.color = pele
        c.drawCircle(50f * u, 40f * u, 19f * u, p)
        // orelhas
        c.drawCircle(31.5f * u, 42f * u, 4f * u, p)
        c.drawCircle(68.5f * u, 42f * u, 4f * u, p)

        // quepe
        c.save()
        if (pose == "dormindo") c.rotate(-9f, 50f * u, 26f * u)
        p.color = verde
        c.drawArc(RectF(30f * u, 12f * u, 70f * u, 42f * u), 180f, 180f, true, p)
        p.color = ambar
        c.drawRect(RectF(30f * u, 25.5f * u, 70f * u, 29f * u), p)
        p.color = petroleo
        c.drawRoundRect(RectF(27f * u, 28f * u, 73f * u, 33f * u), 2.5f * u, 2.5f * u, p)
        p.color = ambar
        c.drawCircle(50f * u, 20f * u, 3.8f * u, p)
        // estrela do distintivo do quepe
        p.color = petroleo
        val estrelaQuepe = Path()
        for (i in 0 until 10) {
            val ang = -Math.PI / 2 + i * Math.PI / 5
            val raio = (if (i % 2 == 0) 2.6f else 1.1f) * u
            val px = 50f * u + cos(ang).toFloat() * raio
            val py = 20f * u + sin(ang).toFloat() * raio
            if (i == 0) estrelaQuepe.moveTo(px, py) else estrelaQuepe.lineTo(px, py)
        }
        estrelaQuepe.close(); c.drawPath(estrelaQuepe, p)
        // costura da aba
        p.style = Paint.Style.STROKE; p.color = ambar; p.strokeWidth = 0.9f * u
        c.drawLine(30f * u, 30.5f * u, 70f * u, 30.5f * u, p)
        p.style = Paint.Style.FILL
        c.restore()

        // rosto
        p.color = petroleo
        when (pose) {
            "dormindo" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * u
                c.drawArc(RectF(38f * u, 38f * u, 46f * u, 44f * u), 15f, 150f, false, p)
                c.drawArc(RectF(54f * u, 38f * u, 62f * u, 44f * u), 15f, 150f, false, p)
                c.drawArc(RectF(46f * u, 47f * u, 54f * u, 52f * u), 20f, 140f, false, p)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                p.textSize = 11f * u
                c.drawText("z", 72f * u, 30f * u + balanco * 0.5f, p)
                p.textSize = 15f * u
                c.drawText("z", 80f * u, 20f * u + balanco * 0.5f, p)
            }
            "panico" -> {
                p.style = Paint.Style.FILL
                c.drawCircle(42f * u, 41f * u, 2.9f * u, p)
                c.drawCircle(58f * u, 41f * u, 2.9f * u, p)
                c.drawOval(RectF(46f * u, 47f * u, 54f * u, 55.5f * u), p)
                // sobrancelhas levantadas de susto e gota de suor
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * u
                c.drawArc(RectF(36f * u, 32f * u, 47f * u, 39f * u), 200f, 130f, false, p)
                c.drawArc(RectF(53f * u, 32f * u, 64f * u, 39f * u), 210f, 130f, false, p)
                p.style = Paint.Style.FILL; p.color = Color.parseColor("#7FB6C9")
                val gota = Path().apply {
                    moveTo(70f * u, 34f * u)
                    quadTo(74f * u, 40f * u, 70f * u, 43f * u)
                    quadTo(66f * u, 40f * u, 70f * u, 34f * u); close()
                }
                c.drawPath(gota, p)
                p.color = petroleo
            }
            else -> {
                val piscando = (fase % (Math.PI * 2).toFloat()) > 5.85f
                if (tonto > 0.25f) {
                    // olhos em espiral de desenho animado
                    p.style = Paint.Style.STROKE; p.strokeWidth = 2f * u
                    for (cxOlho in listOf(42f, 58f)) {
                        var anterior: Pair<Float, Float>? = null
                        for (passo in 0..28) {
                            val ang = passo * 0.55f + fase * 2f
                            val raio = passo * 0.16f * u
                            val px = cxOlho * u + cos(ang.toDouble()).toFloat() * raio
                            val py = 41f * u + sin(ang.toDouble()).toFloat() * raio
                            anterior?.let { c.drawLine(it.first, it.second, px, py, p) }
                            anterior = px to py
                        }
                    }
                } else if (piscando) {
                    p.style = Paint.Style.STROKE; p.strokeWidth = 2.6f * u
                    c.drawLine(38.5f * u, 41f * u, 45.5f * u, 41f * u, p)
                    c.drawLine(54.5f * u, 41f * u, 61.5f * u, 41f * u, p)
                } else {
                    p.style = Paint.Style.FILL
                    c.drawCircle((42f + olharX * 2.6f) * u,
                        (41f + olharY * 1.8f) * u, 2.6f * u, p)
                    c.drawCircle((58f + olharX * 2.6f) * u,
                        (41f + olharY * 1.8f) * u, 2.6f * u, p)
                }
                // sobrancelhas por expressão: foco sério, aberta alegre, plantão firme
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.3f * u; p.color = petroleo
                when (pose) {
                    "foco" -> {
                        c.drawLine(37f * u, 35f * u, 46.5f * u, 37.5f * u, p)
                        c.drawLine(63f * u, 35f * u, 53.5f * u, 37.5f * u, p)
                    }
                    "aberta" -> {
                        c.drawArc(RectF(36f * u, 33f * u, 47f * u, 40f * u), 205f, 120f, false, p)
                        c.drawArc(RectF(53f * u, 33f * u, 64f * u, 40f * u), 215f, 120f, false, p)
                    }
                    else -> {
                        c.drawLine(37.5f * u, 36f * u, 46f * u, 36f * u, p)
                        c.drawLine(54f * u, 36f * u, 62.5f * u, 36f * u, p)
                    }
                }
                // narizinho
                p.strokeWidth = 1.8f * u
                c.drawArc(RectF(47.5f * u, 42f * u, 52.5f * u, 48f * u), 300f, 130f, false, p)
                p.strokeWidth = 2.6f * u
                if (pose == "aberta") {
                    // sorriso aberto com dentes
                    p.style = Paint.Style.FILL; p.color = petroleo
                    val boca = Path().apply {
                        moveTo(42f * u, 47f * u)
                        quadTo(50f * u, 57f * u, 58f * u, 47f * u)
                        quadTo(50f * u, 51f * u, 42f * u, 47f * u); close()
                    }
                    c.drawPath(boca, p)
                    p.color = osso
                    c.drawRect(RectF(45f * u, 47.6f * u, 55f * u, 49.6f * u), p)
                } else if (pose == "foco") {
                    c.drawLine(45f * u, 50f * u, 55f * u, 50f * u, p)
                } else {
                    c.drawArc(RectF(43f * u, 44f * u, 57f * u, 54f * u), 25f, 130f, false, p)
                }
                // bochechas
                p.style = Paint.Style.FILL; p.color = Color.argb(90, 232, 163, 23)
                c.drawCircle(36f * u, 48f * u, 3.6f * u, p)
                c.drawCircle(64f * u, 48f * u, 3.6f * u, p)
            }
        }

        // braço direito por pose
        p.style = Paint.Style.STROKE; p.color = verdeEscuro; p.strokeWidth = 9f * u
        when (pose) {
            "plantao" -> { // mão levantada: pare
                c.drawLine(66f * u, 68f * u, 82f * u, 46f * u + balanco * 1.9f, p)
                p.style = Paint.Style.FILL; p.color = pele
                c.drawCircle(84f * u, 42f * u + balanco * 1.9f, 8f * u, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 3.4f * u
                for (dx in listOf(-5f, -1.7f, 1.7f, 5f)) {
                    c.drawLine((84f + dx) * u, (37f * u) + balanco * 1.9f,
                        (84f + dx * 1.25f) * u, (29f * u) + balanco * 1.9f, p)
                }
            }
            "aberta" -> { // joinha
                c.drawLine(66f * u, 68f * u, 80f * u, 58f * u, p)
                p.style = Paint.Style.FILL; p.color = pele
                c.drawCircle(82f * u, 55f * u, 6.5f * u, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 4.5f * u
                c.drawLine(82f * u, 50f * u, 82f * u, 40f * u + balanco, p)
            }
            "panico" -> {
                c.drawLine(66f * u, 68f * u, 84f * u, 40f * u - balanco, p)
                p.style = Paint.Style.FILL; p.color = pele
                c.drawCircle(85f * u, 38f * u - balanco, 6f * u, p)
            }
            "foco" -> { // segurando a placa
                c.drawLine(66f * u, 70f * u, 76f * u, 84f * u, p)
                p.style = Paint.Style.FILL; p.color = osso
                c.drawRoundRect(RectF(58f * u, 74f * u, 97f * u, 97f * u), 3f * u, 3f * u, p)
                p.style = Paint.Style.STROKE; p.color = petroleo; p.strokeWidth = 2f * u
                c.drawRoundRect(RectF(58f * u, 74f * u, 97f * u, 97f * u), 3f * u, 3f * u, p)
                p.style = Paint.Style.FILL
                p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                p.textAlign = Paint.Align.CENTER; p.textSize = 8.5f * u
                c.drawText("VOLTO", 77.5f * u, 84f * u, p)
                c.drawText("EM 1H", 77.5f * u, 93f * u, p)
                p.textAlign = Paint.Align.LEFT
                p.color = pele
                c.drawCircle(77f * u, 85f * u, 5f * u, p)
            }
            else -> { // dormindo: braço caído
                c.drawLine(66f * u, 68f * u, 76f * u, 86f * u, p)
                p.style = Paint.Style.FILL; p.color = pele
                c.drawCircle(77f * u, 88f * u, 5.5f * u, p)
            }
        }
        c.restore()
        if (tonto > 0f) {
            p.style = Paint.Style.FILL
            for (i in 0 until 3) {
                val ang = fase * 2.2f + i * (Math.PI * 2 / 3)
                val bx = 50f * u + cos(ang).toFloat() * 24f * u
                val by = 16f * u + sin(ang).toFloat() * 6f * u
                val tam = 4.2f * u * tonto
                p.color = Color.argb((tonto * 240).toInt(), 232, 163, 23)
                val estrela = Path().apply {
                    moveTo(bx, by - tam); lineTo(bx + tam * 0.35f, by - tam * 0.35f)
                    lineTo(bx + tam, by); lineTo(bx + tam * 0.35f, by + tam * 0.35f)
                    lineTo(bx, by + tam); lineTo(bx - tam * 0.35f, by + tam * 0.35f)
                    lineTo(bx - tam, by); lineTo(bx - tam * 0.35f, by - tam * 0.35f)
                    close()
                }
                c.drawPath(estrela, p)
            }
        }
        // brilhos do toque: estrelinhas âmbar voando da cabeça
        if (brilhos < 1f) {
            p.style = Paint.Style.FILL
            for (i in 0 until 9) {
                val ang = i * (Math.PI * 2 / 9) + 0.4
                val raio = (16f + brilhos * 30f) * u
                val bx = 50f * u + cos(ang).toFloat() * raio
                val by = 34f * u + sin(ang).toFloat() * raio * 0.8f - brilhos * 8f * u
                val tam = (3.4f * (1f - brilhos) + 0.8f) * u
                p.color = Color.argb(((1f - brilhos) * 235).toInt(), 232, 163, 23)
                val estrela = Path().apply {
                    moveTo(bx, by - tam); lineTo(bx + tam * 0.35f, by - tam * 0.35f)
                    lineTo(bx + tam, by); lineTo(bx + tam * 0.35f, by + tam * 0.35f)
                    lineTo(bx, by + tam); lineTo(bx - tam * 0.35f, by + tam * 0.35f)
                    lineTo(bx - tam, by); lineTo(bx - tam * 0.35f, by - tam * 0.35f)
                    close()
                }
                c.drawPath(estrela, p)
            }
        }
    }
}
