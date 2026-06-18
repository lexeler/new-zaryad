package com.lexeler.zaryad.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import com.lexeler.zaryad.domain.MascotMood

/**
 * Рендер колец и маскота в Bitmap.
 *
 * Glance не умеет Canvas/анимаций (RemoteViews), поэтому всё нестандартное
 * рисуем заранее в [Bitmap] и отдаём в `ImageProvider(bitmap)`. Файл намеренно
 * не зависит от Glance — только `android.graphics`. Это та же визуальная модель,
 * что и `ui/components/Charts.kt` (кольца) и `ui/components/Mascot.kt` (маскот),
 * чтобы виджет и экран «Сегодня» выглядели как одно приложение.
 */

/** Одно кольцо: прогресс 0..1 и цвет (ARGB). rings[0] — самое внешнее. */
data class WidgetRing(val progress: Float, val colorArgb: Int)

private const val TRACK_ALPHA = 0x22 // ~13% — незаполненная дорожка
private const val GLOW_ALPHA = 0x33  // свечение под закрытым кольцом

/**
 * Концентрические кольца прогресса (стиль Apple Watch), как [ActivityRings].
 * Закрытое кольцо подсвечивается мягким glow.
 */
fun renderRingsBitmap(rings: List<WidgetRing>, sizePx: Int): Bitmap {
    val bmp = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bmp)
    if (rings.isEmpty()) return bmp

    val n = rings.size
    // Под n колец: суммарно n штрихов + (n-1) зазоров умещаем в радиус.
    val strokePx = sizePx * (0.5f / (n * 1.6f))
    val gapPx = strokePx * 0.45f

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        strokeCap = Paint.Cap.ROUND
        color = (TRACK_ALPHA shl 24) or 0x00FFFFFF
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        strokeCap = Paint.Cap.ROUND
    }
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx * 1.7f
        strokeCap = Paint.Cap.ROUND
    }

    rings.forEachIndexed { i, ring ->
        val inset = strokePx / 2f + i * (strokePx + gapPx)
        val diameter = sizePx - inset * 2f
        if (diameter <= 0f) return@forEachIndexed
        val rect = RectF(inset, inset, inset + diameter, inset + diameter)
        val p = ring.progress.coerceIn(0f, 1f)

        if (p >= 1f) {
            glowPaint.color = (GLOW_ALPHA shl 24) or (ring.colorArgb and 0x00FFFFFF)
            canvas.drawArc(rect, 0f, 360f, false, glowPaint)
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        if (p > 0f) {
            fillPaint.color = ring.colorArgb
            canvas.drawArc(rect, -90f, 360f * p, false, fillPaint)
        }
    }
    return bmp
}

// --- Маскот ---

private const val EYE_DARK = 0xFF0B0E13.toInt()
private const val EYE_TIRED = 0xFFB9C0CC.toInt()
private const val SLIP_BODY = 0xFF6B7280.toInt()
private const val DRAIN_BODY = 0xFF4B5563.toInt()

/** Силуэт молнии в нормированных координатах — совпадает с lightningBoltPath. */
private fun boltPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.58f, 0f)
    lineTo(w * 0.15f, h * 0.52f)
    lineTo(w * 0.42f, h * 0.48f)
    lineTo(w * 0.00f, h * 1.0f)
    lineTo(w * 0.85f, h * 0.50f)
    lineTo(w * 0.58f, h * 0.54f)
    close()
}

private fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    return (a shl 24) or (argb and 0x00FFFFFF)
}

/** Тело маскота по настроению; accent — primary текущей акцентной темы. */
private fun bodyColor(mood: MascotMood, accentArgb: Int): Int = when (mood) {
    MascotMood.CHARGED, MascotMood.CELEBRATING -> accentArgb
    MascotMood.GOOD -> withAlpha(accentArgb, 0.92f)
    MascotMood.IDLE -> withAlpha(accentArgb, 0.6f)
    MascotMood.SLIPPING -> SLIP_BODY
    MascotMood.DRAINED -> DRAIN_BODY
}

/**
 * Маскот «Заряд» — молния с лицом. Настроение задаёт цвет и мимику.
 * Статичный кадр (виджет не анимируется), но glow у заряженного передаёт «живость».
 */
fun renderMascotBitmap(mood: MascotMood, accentArgb: Int, sizePx: Int): Bitmap {
    val bmp = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bmp)
    val s = sizePx.toFloat()
    val body = bodyColor(mood, accentArgb)
    val tired = mood == MascotMood.SLIPPING || mood == MascotMood.DRAINED
    val glow = mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING

    val path = boltPath(s, s)

    if (glow) {
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.08f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(body, 0.25f)
        }
        canvas.drawPath(path, glowPaint)
    }

    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = body
    }
    canvas.drawPath(path, bodyPaint)

    // Глаза
    val eyeColor = if (tired) EYE_TIRED else EYE_DARK
    val eyeR = s * 0.075f
    val eyeLx = s * 0.34f; val eyeLy = s * 0.36f
    val eyeRx = s * 0.58f; val eyeRy = s * 0.30f
    val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = eyeColor }
    canvas.drawCircle(eyeLx, eyeLy, eyeR, eyePaint)
    canvas.drawCircle(eyeRx, eyeRy, eyeR, eyePaint)

    // Тяжёлые веки — цвет тела перекрывает верх глаза
    if (tired) {
        val lidH = if (mood == MascotMood.DRAINED) eyeR * 1.5f else eyeR * 0.95f
        val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = body }
        canvas.drawRect(eyeLx - eyeR * 1.3f, eyeLy - eyeR * 1.3f, eyeLx + eyeR * 1.3f, eyeLy - eyeR * 1.3f + lidH, lidPaint)
        canvas.drawRect(eyeRx - eyeR * 1.3f, eyeRy - eyeR * 1.3f, eyeRx + eyeR * 1.3f, eyeRy - eyeR * 1.3f + lidH, lidPaint)
    }

    // Рот
    val mouthColor = if (tired) EYE_TIRED else EYE_DARK
    val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = s * 0.035f
        strokeCap = Paint.Cap.ROUND
        color = mouthColor
    }
    val mcx = s * 0.44f; val mcy = s * 0.46f; val mw = s * 0.2f
    val mouthRect = RectF(mcx - mw / 2f, mcy - mw / 2f, mcx + mw / 2f, mcy + mw / 2f)
    when (mood) {
        MascotMood.CHARGED, MascotMood.GOOD, MascotMood.CELEBRATING ->
            canvas.drawArc(mouthRect, 20f, 140f, false, mouthPaint) // улыбка
        MascotMood.IDLE ->
            canvas.drawLine(mcx - mw / 2f, mcy, mcx + mw / 2f, mcy, mouthPaint) // ровный рот
        MascotMood.SLIPPING, MascotMood.DRAINED -> {
            val frownRect = RectF(mcx - mw / 2f, mcy, mcx + mw / 2f, mcy + mw)
            canvas.drawArc(frownRect, 200f, 140f, false, mouthPaint) // грусть
        }
    }

    // Искры у заряженного
    if (mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING) {
        val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = body }
        canvas.drawCircle(s * 0.84f, s * 0.16f, s * 0.03f, sparkPaint)
        sparkPaint.color = withAlpha(body, 0.7f)
        canvas.drawCircle(s * 0.10f, s * 0.62f, s * 0.025f, sparkPaint)
    }

    return bmp
}
