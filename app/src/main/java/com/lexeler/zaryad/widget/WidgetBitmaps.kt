package com.lexeler.zaryad.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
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
private const val EYE_TIRED = 0xFFE6EAF0.toInt()
private const val EYE_SHINE = 0xFFFFFFFF.toInt()
private const val SLIP_BODY = 0xFF7C8696.toInt()
private const val DRAIN_BODY = 0xFF5A6472.toInt()

/** Силуэт молнии в нормированных координатах — совпадает с lightningBoltPath из Mascot.kt. */
private fun boltPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.60f, h * 0.06f)
    lineTo(w * 0.22f, h * 0.52f)
    lineTo(w * 0.45f, h * 0.50f)
    lineTo(w * 0.40f, h * 0.94f)
    lineTo(w * 0.80f, h * 0.44f)
    lineTo(w * 0.55f, h * 0.46f)
    close()
}

private fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    return (a shl 24) or (argb and 0x00FFFFFF)
}

/** Смешать два непрозрачных цвета: a*(1-t) + b*t. */
private fun blend(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val ar = (a ushr 16) and 0xFF; val ag = (a ushr 8) and 0xFF; val ab = a and 0xFF
    val br = (b ushr 16) and 0xFF; val bg = (b ushr 8) and 0xFF; val bb = b and 0xFF
    val r = (ar * (1 - f) + br * f).toInt()
    val g = (ag * (1 - f) + bg * f).toInt()
    val bl = (ab * (1 - f) + bb * f).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
}

/** Тело маскота по настроению; accent — primary текущей акцентной темы. */
private fun bodyColor(mood: MascotMood, accentArgb: Int): Int = when (mood) {
    MascotMood.CHARGED, MascotMood.CELEBRATING, MascotMood.GOOD -> accentArgb
    MascotMood.IDLE -> blend(accentArgb, 0xFFCBD5E1.toInt(), 0.16f)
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

    val energetic = mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING

    // Свечение под телом (радиальный ореол).
    val glowStrength = if (energetic) 0.42f else if (tired) 0f else 0.20f
    if (glowStrength > 0f) {
        val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.5f, s * 0.5f, s * 0.5f,
                intArrayOf(withAlpha(body, glowStrength), withAlpha(body, 0f)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.5f, gp)
    }

    // Тело — градиент + скруглённый силуэт (толстый round-join обвод + заливка тем же градиентом).
    val bright = blend(body, 0xFFFFFFFF.toInt(), 0.22f)
    val deep = blend(body, 0xFF000000.toInt(), 0.12f)
    fun bodyShader() = LinearGradient(
        s * 0.2f, 0f, s * 0.8f, s,
        intArrayOf(bright, body, deep),
        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
    )
    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = s * 0.13f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        shader = bodyShader()
    }
    canvas.drawPath(path, outline)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = bodyShader()
    }
    canvas.drawPath(path, bodyPaint)

    // Лицо.
    val eyeColor = if (tired) EYE_TIRED else EYE_DARK
    val eyeR = s * 0.072f * if (energetic) 1.12f else 1f
    val eyeLx = s * 0.40f; val eyeLy = s * 0.30f
    val eyeRx = s * 0.585f; val eyeRy = s * 0.255f
    if (tired) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s * 0.03f; strokeCap = Paint.Cap.ROUND; color = eyeColor
        }
        val lw = s * 0.072f * 1.7f
        canvas.drawLine(eyeLx - lw, eyeLy, eyeLx + lw, eyeLy, linePaint)
        canvas.drawLine(eyeRx - lw, eyeRy, eyeRx + lw, eyeRy, linePaint)
    } else {
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = eyeColor }
        canvas.drawCircle(eyeLx, eyeLy, eyeR, eyePaint)
        canvas.drawCircle(eyeRx, eyeRy, eyeR, eyePaint)
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = EYE_SHINE }
        canvas.drawCircle(eyeLx + eyeR * 0.32f, eyeLy - eyeR * 0.34f, eyeR * 0.34f, shine)
        canvas.drawCircle(eyeRx + eyeR * 0.32f, eyeRy - eyeR * 0.34f, eyeR * 0.34f, shine)
    }

    // Рот.
    val mouthColor = if (tired) EYE_TIRED else EYE_DARK
    val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = s * 0.032f; strokeCap = Paint.Cap.ROUND; color = mouthColor
    }
    val mcx = s * 0.475f; val mcy = s * 0.40f; val mw = s * 0.19f
    when (mood) {
        MascotMood.CHARGED, MascotMood.GOOD ->
            canvas.drawArc(RectF(mcx - mw / 2f, mcy - mw / 2f, mcx + mw / 2f, mcy + mw / 2f), 25f, 130f, false, mouthPaint)
        MascotMood.CELEBRATING -> {
            val ow = s * 0.16f
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = mouthColor }
            canvas.drawArc(RectF(mcx - ow / 2f, mcy - ow * 0.15f, mcx + ow / 2f, mcy - ow * 0.15f + ow * 0.95f), 0f, 180f, true, fill)
        }
        MascotMood.IDLE ->
            canvas.drawLine(mcx - mw * 0.45f, mcy + mw * 0.12f, mcx + mw * 0.45f, mcy + mw * 0.12f, mouthPaint)
        MascotMood.SLIPPING, MascotMood.DRAINED ->
            canvas.drawArc(RectF(mcx - mw / 2f, mcy + mw * 0.1f, mcx + mw / 2f, mcy + mw * 0.1f + mw), 200f, 140f, false, mouthPaint)
    }

    // Искры у заряженного.
    if (mood == MascotMood.CHARGED) {
        val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = accentArgb }
        drawSpark(canvas, s * 0.86f, s * 0.14f, s * 0.05f, sparkPaint)
        sparkPaint.color = withAlpha(accentArgb, 0.7f)
        drawSpark(canvas, s * 0.12f, s * 0.60f, s * 0.038f, sparkPaint)
    }

    return bmp
}

/** Маленькая искра-крестик. */
private fun drawSpark(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
    paint.strokeWidth = r * 0.5f
    canvas.drawLine(cx - r, cy, cx + r, cy, paint)
    canvas.drawLine(cx, cy - r, cx, cy + r, paint)
}
