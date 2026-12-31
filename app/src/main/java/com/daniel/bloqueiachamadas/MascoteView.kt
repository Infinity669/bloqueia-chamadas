package com.daniel.bloqueiachamadas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/**
 * Mascote porteiro desenhado em Canvas, vetor plano, paleta fechada.
 * Poses por estado: plantao (mão levantada barrando), aberta (joinha),
 * foco (placa "VOLTO EM 1H"), panico (dois braços pra cima),
 * dormindo (olhos fechados, quepe torto, zzz).
 */
class MascoteView(ctx: Context, poseInicial: String) : View(ctx) {
    /** Trocar a pose só redesenha; a animação de respiração segue rodando. */
    var pose: String = poseInicial
        set(v) { field = v; invalidate() }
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

    fun animar() {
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
        animador?.cancel()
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
        // cabecinha inclinando de leve, vivo
        c.rotate(sin(fase.toDouble()).toFloat() * 1.6f, 50f * u, 62f * u)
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
        // gola e botões
        p.color = osso
        val gola = Path().apply {
            moveTo(42f * u, 62f * u); lineTo(50f * u, 72f * u); lineTo(58f * u, 62f * u)
            quadTo(50f * u, 58f * u, 42f * u, 62f * u); close()
        }
        c.drawPath(gola, p)
        p.color = ambar
        c.drawCircle(50f * u, 79f * u, 2.2f * u, p)
        c.drawCircle(50f * u, 88f * u, 2.2f * u, p)
        // distintivo
        p.color = ambar
        c.drawRoundRect(RectF(58f * u, 72f * u, 66f * u, 77f * u), 1.5f * u, 1.5f * u, p)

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
        c.drawCircle(50f * u, 20f * u, 3.4f * u, p)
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
                c.drawCircle(42f * u, 41f * u, 2.6f * u, p)
                c.drawCircle(58f * u, 41f * u, 2.6f * u, p)
                c.drawOval(RectF(46f * u, 47f * u, 54f * u, 55f * u), p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * u
                c.drawLine(37f * u, 34f * u, 46f * u, 36.5f * u, p)
                c.drawLine(63f * u, 34f * u, 54f * u, 36.5f * u, p)
            }
            else -> {
                val piscando = (fase % (Math.PI * 2).toFloat()) > 5.85f
                if (piscando) {
                    p.style = Paint.Style.STROKE; p.strokeWidth = 2.6f * u
                    c.drawLine(38.5f * u, 41f * u, 45.5f * u, 41f * u, p)
                    c.drawLine(54.5f * u, 41f * u, 61.5f * u, 41f * u, p)
                } else {
                    p.style = Paint.Style.FILL
                    c.drawCircle(42f * u, 41f * u, 2.6f * u, p)
                    c.drawCircle(58f * u, 41f * u, 2.6f * u, p)
                }
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.6f * u
                c.drawArc(RectF(43f * u, 44f * u, 57f * u, 54f * u), 25f, 130f, false, p)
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
    }
}
