package com.depthclock.wallpaper.engine.clock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.depthclock.wallpaper.domain.model.AnalogStyle
import com.depthclock.wallpaper.domain.model.ClockConfig
import com.depthclock.wallpaper.domain.model.ClockFillMode
import com.depthclock.wallpaper.domain.model.ClockStyleConfig
import com.depthclock.wallpaper.domain.model.ClockType
import com.depthclock.wallpaper.domain.model.ComplicationsConfig
import com.depthclock.wallpaper.domain.model.ComplicationsPlacement
import com.depthclock.wallpaper.domain.model.DigitalLayout
import com.depthclock.wallpaper.domain.model.FontPreset
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import java.io.File
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders high-DPI Digital and Analog clocks plus complications onto a reusable 1024x1024 ARGB Bitmap
 * which is uploaded as a crisp OpenGL ES texture and projected on a 3D perspective quad.
 */
class ClockTextureRenderer(private val textureSize: Int = 1024) {

    private var bitmap: Bitmap? = null
    private var canvas: Canvas? = null
    private var lastRenderKey: String = ""
    private var cachedCustomFontPath: String? = null
    private var cachedCustomTypeface: Typeface? = null

    fun renderIfNeeded(
        config: WallpaperConfig,
        complications: ComplicationsSnapshot,
        customFontFile: File?,
        nowMs: Long = System.currentTimeMillis()
    ): RenderOutput {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val millis = cal.get(Calendar.MILLISECOND)

        val timeBucket = when {
            config.clock.type == ClockType.ANALOG && config.clock.showSeconds && config.clock.smoothAnalogSweep ->
                "${hour24}:${minute}:${second}:${millis / 16}"
            config.clock.showSeconds ->
                "${hour24}:${minute}:${second}"
            else ->
                "${hour24}:${minute}"
        }

        val compLine = complications.joinedLine(config.complications)
        val key = buildString {
            append(timeBucket).append('|')
            append(compLine).append('|')
            append(config.clock.hashCode()).append('|')
            append(config.style.hashCode()).append('|')
            append(config.complications.hashCode()).append('|')
            append(customFontFile?.absolutePath ?: "")
        }

        val bmp = ensureBitmap()
        if (key == lastRenderKey) {
            return RenderOutput(bmp, changed = false)
        }
        lastRenderKey = key

        val c = canvas!!
        bmp.eraseColor(Color.TRANSPARENT)

        if (!config.clock.enabled) {
            return RenderOutput(bmp, changed = true)
        }

        val typeface = resolveTypeface(config.style, customFontFile)
        val compOffset = if (compLine.isNotBlank()) 64f else 0f
        val clockCenterY = when {
            compLine.isBlank() -> textureSize * 0.5f
            config.complications.placement == ComplicationsPlacement.BELOW_CLOCK -> textureSize * 0.44f
            else -> textureSize * 0.56f
        }

        when (config.clock.type) {
            ClockType.DIGITAL -> drawDigitalClock(
                canvas = c,
                hour24 = hour24,
                minute = minute,
                second = second,
                clock = config.clock,
                style = config.style,
                typeface = typeface,
                centerY = clockCenterY
            )
            ClockType.ANALOG -> drawAnalogClock(
                canvas = c,
                hour24 = hour24,
                minute = minute,
                second = second,
                millis = millis,
                clock = config.clock,
                style = config.style,
                typeface = typeface,
                centerY = clockCenterY
            )
        }

        if (compLine.isNotBlank()) {
            val compY = if (config.complications.placement == ComplicationsPlacement.BELOW_CLOCK) {
                clockCenterY + (if (config.clock.type == ClockType.ANALOG) 330f else 245f) + compOffset * 0.25f
            } else {
                clockCenterY - (if (config.clock.type == ClockType.ANALOG) 325f else 235f)
            }
            drawComplications(c, compLine, config.complications, config.style, typeface, compY)
        }

        return RenderOutput(bmp, changed = true)
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
        canvas = null
        lastRenderKey = ""
    }

    private fun ensureBitmap(): Bitmap {
        val existing = bitmap
        if (existing != null && !existing.isRecycled) return existing
        val created = Bitmap.createBitmap(textureSize, textureSize, Bitmap.Config.ARGB_8888)
        bitmap = created
        canvas = Canvas(created)
        return created
    }

    private fun resolveTypeface(style: ClockStyleConfig, customFontFile: File?): Typeface {
        val base = when (style.fontPreset) {
            FontPreset.CUSTOM -> {
                val path = customFontFile?.takeIf { it.exists() }?.absolutePath
                if (path != null) {
                    if (path != cachedCustomFontPath) {
                        cachedCustomFontPath = path
                        cachedCustomTypeface = runCatching { Typeface.createFromFile(path) }.getOrNull()
                    }
                    cachedCustomTypeface ?: Typeface.SANS_SERIF
                } else {
                    Typeface.SANS_SERIF
                }
            }
            FontPreset.SANS_BOLD -> Typeface.SANS_SERIF
            FontPreset.SERIF_EDITORIAL -> Typeface.SERIF
            FontPreset.MONO_TECH -> Typeface.MONOSPACE
            FontPreset.CONDENSED_DISPLAY -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        }
        val clampedWeight = style.fontWeight.coerceIn(100, 900)
        return runCatching { Typeface.create(base, clampedWeight, false) }.getOrDefault(base)
    }

    private fun drawDigitalClock(
        canvas: Canvas,
        hour24: Int,
        minute: Int,
        second: Int,
        clock: ClockConfig,
        style: ClockStyleConfig,
        typeface: Typeface,
        centerY: Float
    ) {
        val displayHour = if (clock.use24Hour) hour24 else {
            val h = hour24 % 12
            if (h == 0) 12 else h
        }
        val hh = if (clock.showLeadingZero) "%02d".format(displayHour) else displayHour.toString()
        val mm = "%02d".format(minute)
        val ss = "%02d".format(second)

        val cx = textureSize * 0.5f

        when (clock.digitalLayout) {
            DigitalLayout.HORIZONTAL -> {
                val text = if (clock.showSeconds) "$hh:$mm:$ss" else "$hh:$mm"
                val textSize = if (clock.showSeconds) 172f else 238f
                drawStyledText(canvas, text, cx, centerY, textSize, style, typeface)
            }
            DigitalLayout.EDITORIAL_GIANT -> {
                val text = if (clock.showSeconds) "$hh:$mm:$ss" else "$hh:$mm"
                val textSize = if (clock.showSeconds) 205f else 292f
                drawStyledText(canvas, text, cx, centerY, textSize, style, typeface, extraStretchY = 1.16f)
            }
            DigitalLayout.STACKED -> {
                val textSize = 248f
                val step = textSize * 0.84f * style.lineHeightMultiplier
                drawStyledText(canvas, hh, cx, centerY - step * 0.5f, textSize, style, typeface)
                drawStyledText(canvas, mm, cx, centerY + step * 0.5f, textSize, style, typeface)
                if (clock.showSeconds) {
                    drawStyledText(canvas, ss, cx + 195f, centerY + step * 0.62f, 74f, style, typeface)
                }
            }
            DigitalLayout.MINIMAL_PILL -> {
                val text = if (clock.showSeconds) "$hh:$mm:$ss" else "$hh:$mm"
                val textSize = if (clock.showSeconds) 136f else 172f
                val pillRect = RectF(cx - 340f, centerY - 122f, cx + 340f, centerY + 122f)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(66, 255, 255, 255)
                    this.style = Paint.Style.FILL
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 255, 255, 255)
                    this.style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawRoundRect(pillRect, 90f, 90f, bgPaint)
                canvas.drawRoundRect(pillRect, 90f, 90f, borderPaint)
                drawStyledText(canvas, text, cx, centerY, textSize, style, typeface)
            }
        }
    }

    private fun drawStyledText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        textSize: Float,
        style: ClockStyleConfig,
        typeface: Typeface,
        extraStretchY: Float = 1.0f
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
            this.textAlign = Paint.Align.CENTER
            this.letterSpacing = style.letterSpacing
        }
        val fm = paint.fontMetrics
        val baselineY = cy - (fm.ascent + fm.descent) * 0.5f

        canvas.save()
        if (extraStretchY != 1.0f) {
            canvas.scale(1.0f, extraStretchY, cx, cy)
        }

        // 3D extruded multi-layer depth shadow
        if (style.shadowDepth3d > 0.02f) {
            val steps = (style.shadowDepth3d * 14f).toInt().coerceIn(2, 16)
            val shadowPaint = Paint(paint).apply {
                this.style = Paint.Style.FILL
            }
            for (i in steps downTo 1) {
                val frac = i.toFloat() / steps
                val alpha = ((1f - frac * 0.72f) * 90f * style.shadowDepth3d).toInt().coerceIn(8, 120)
                shadowPaint.color = Color.argb(alpha, 8, 12, 24)
                canvas.drawText(text, cx + i * 1.4f, baselineY + i * 2.1f, shadowPaint)
            }
        }

        val halfH = textSize * 0.6f
        val primaryInt = style.primaryColor.toInt()
        val secondaryInt = style.secondaryColor.toInt()

        when (style.fillMode) {
            ClockFillMode.SOLID -> {
                paint.style = Paint.Style.FILL
                paint.color = primaryInt
                canvas.drawText(text, cx, baselineY, paint)
            }
            ClockFillMode.LINEAR_GRADIENT -> {
                paint.style = Paint.Style.FILL
                paint.shader = buildLinearGradient(cx, cy, textSize * 1.8f, halfH, style.gradientAngle, primaryInt, secondaryInt)
                canvas.drawText(text, cx, baselineY, paint)
            }
            ClockFillMode.GLASSMORPHIC -> {
                // Translucent frosted body + specular rim stroke
                paint.style = Paint.Style.FILL
                val topGlass = Color.argb(175, Color.red(primaryInt), Color.green(primaryInt), Color.blue(primaryInt))
                val bottomGlass = Color.argb(85, Color.red(secondaryInt), Color.green(secondaryInt), Color.blue(secondaryInt))
                paint.shader = LinearGradient(cx, cy - halfH, cx, cy + halfH, topGlass, bottomGlass, Shader.TileMode.CLAMP)
                canvas.drawText(text, cx, baselineY, paint)

                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = style.outlineWidth.coerceAtLeast(2.2f)
                paint.color = style.outlineColor.toInt()
                canvas.drawText(text, cx, baselineY, paint)
            }
            ClockFillMode.OUTLINE_ONLY -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = style.outlineWidth.coerceAtLeast(3f)
                paint.color = primaryInt
                canvas.drawText(text, cx, baselineY, paint)
            }
            ClockFillMode.GRADIENT_OUTLINE -> {
                paint.style = Paint.Style.FILL
                paint.shader = buildLinearGradient(cx, cy, textSize * 1.8f, halfH, style.gradientAngle, primaryInt, secondaryInt)
                canvas.drawText(text, cx, baselineY, paint)

                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = style.outlineWidth.coerceAtLeast(2.5f)
                paint.color = style.outlineColor.toInt()
                canvas.drawText(text, cx, baselineY, paint)
            }
        }

        canvas.restore()
    }

    private fun drawAnalogClock(
        canvas: Canvas,
        hour24: Int,
        minute: Int,
        second: Int,
        millis: Int,
        clock: ClockConfig,
        style: ClockStyleConfig,
        typeface: Typeface,
        centerY: Float
    ) {
        val cx = textureSize * 0.5f
        val radius = 265f
        val primaryInt = style.primaryColor.toInt()
        val secondaryInt = style.secondaryColor.toInt()

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 6f
            this.shader = buildLinearGradient(cx, centerY, radius, radius, style.gradientAngle, primaryInt, secondaryInt)
        }

        // Glassmorphic translucent dial plate if selected
        if (style.fillMode == ClockFillMode.GLASSMORPHIC) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                this.color = Color.argb(56, Color.red(primaryInt), Color.green(primaryInt), Color.blue(primaryInt))
            }
            canvas.drawCircle(cx, centerY, radius, fillPaint)
        }

        // Outer ring / frame by style
        when (clock.analogStyle) {
            AnalogStyle.MINIMAL -> {
                ringPaint.strokeWidth = 5f
                canvas.drawCircle(cx, centerY, radius, ringPaint)
                drawAnalogTicks(canvas, cx, centerY, radius, primaryInt, 12, majorOnly = true)
            }
            AnalogStyle.CLASSIC_ROMAN -> {
                ringPaint.strokeWidth = 6f
                canvas.drawCircle(cx, centerY, radius, ringPaint)
                ringPaint.strokeWidth = 2f
                canvas.drawCircle(cx, centerY, radius - 14f, ringPaint)
                drawAnalogTicks(canvas, cx, centerY, radius - 14f, primaryInt, 60, majorOnly = false)
                drawRomanNumerals(canvas, cx, centerY, radius - 58f, primaryInt, typeface)
            }
            AnalogStyle.SKELETON_TECH -> {
                ringPaint.strokeWidth = 4f
                canvas.drawCircle(cx, centerY, radius, ringPaint)
                ringPaint.strokeWidth = 2.5f
                canvas.drawCircle(cx, centerY, radius * 0.62f, ringPaint)
                ringPaint.strokeWidth = 2f
                canvas.drawCircle(cx, centerY, radius * 0.34f, ringPaint)
                drawAnalogTicks(canvas, cx, centerY, radius, secondaryInt, 60, majorOnly = false)
            }
            AnalogStyle.DOT_MATRIX -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.FILL
                }
                for (i in 0 until 12) {
                    val angle = Math.toRadians((i * 30.0) - 90.0)
                    val dx = cx + cos(angle).toFloat() * (radius - 16f)
                    val dy = centerY + sin(angle).toFloat() * (radius - 16f)
                    dotPaint.color = if (i % 3 == 0) secondaryInt else primaryInt
                    canvas.drawCircle(dx, dy, if (i % 3 == 0) 9.5f else 5.5f, dotPaint)
                }
            }
        }

        val exactSeconds = if (clock.smoothAnalogSweep) second + millis / 1000f else second.toFloat()
        val exactMinutes = minute + exactSeconds / 60f
        val exactHours = (hour24 % 12) + exactMinutes / 60f

        val hourAngle = (exactHours / 12f) * 360f - 90f
        val minuteAngle = (exactMinutes / 60f) * 360f - 90f
        val secondAngle = (exactSeconds / 60f) * 360f - 90f

        val shadowShift = style.shadowDepth3d * 10f

        // Hour hand
        drawHand(canvas, cx, centerY, hourAngle, radius * 0.54f, 13f, primaryInt, shadowShift)
        // Minute hand
        drawHand(canvas, cx, centerY, minuteAngle, radius * 0.78f, 8.5f, primaryInt, shadowShift)
        // Second hand
        if (clock.showSeconds) {
            drawHand(canvas, cx, centerY, secondAngle, radius * 0.86f, 3.8f, secondaryInt, shadowShift * 0.6f, tailLength = 42f)
        }

        // Center hub cap
        val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
            this.color = secondaryInt
        }
        canvas.drawCircle(cx, centerY, 12f, hubPaint)
        hubPaint.color = primaryInt
        canvas.drawCircle(cx, centerY, 5.5f, hubPaint)
    }

    private fun drawAnalogTicks(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        count: Int,
        majorOnly: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until count) {
            val isMajor = count == 12 || i % 5 == 0
            if (majorOnly && !isMajor) continue
            val angle = Math.toRadians((i * (360.0 / count)) - 90.0)
            val outer = radius - 10f
            val inner = if (isMajor) radius - 32f else radius - 20f
            paint.strokeWidth = if (isMajor) 5f else 2.2f
            paint.alpha = if (isMajor) 235 else 130
            canvas.drawLine(
                cx + cos(angle).toFloat() * inner,
                cy + sin(angle).toFloat() * inner,
                cx + cos(angle).toFloat() * outer,
                cy + sin(angle).toFloat() * outer,
                paint
            )
        }
    }

    private fun drawRomanNumerals(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        typeface: Typeface
    ) {
        val labels = arrayOf("XII", "III", "VI", "IX")
        val angles = doubleArrayOf(-90.0, 0.0, 90.0, 180.0)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.typeface = typeface
            this.textSize = 40f
            this.textAlign = Paint.Align.CENTER
        }
        val fm = paint.fontMetrics
        val vCenter = -(fm.ascent + fm.descent) * 0.5f
        for (i in labels.indices) {
            val rad = Math.toRadians(angles[i])
            val x = cx + cos(rad).toFloat() * radius
            val y = cy + sin(rad).toFloat() * radius + vCenter
            canvas.drawText(labels[i], x, y, paint)
        }
    }

    private fun drawHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        angleDeg: Float,
        length: Float,
        width: Float,
        color: Int,
        shadowShift: Float,
        tailLength: Float = 26f
    ) {
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val startX = cx - cosA * tailLength
        val startY = cy - sinA * tailLength
        val endX = cx + cosA * length
        val endY = cy + sinA * length

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.strokeWidth = width
            this.strokeCap = Paint.Cap.ROUND
        }

        if (shadowShift > 0.5f) {
            paint.color = Color.argb(95, 6, 10, 20)
            canvas.drawLine(startX + shadowShift, startY + shadowShift * 1.4f, endX + shadowShift, endY + shadowShift * 1.4f, paint)
        }

        paint.color = color
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawComplications(
        canvas: Canvas,
        line: String,
        comp: ComplicationsConfig,
        style: ClockStyleConfig,
        typeface: Typeface,
        cy: Float
    ) {
        val primaryInt = style.primaryColor.toInt()
        val alpha = (comp.opacity.coerceIn(0.1f, 1f) * 255f).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = 42f * comp.scale.coerceIn(0.6f, 1.5f)
            this.textAlign = Paint.Align.CENTER
            this.letterSpacing = 0.06f
            this.color = Color.argb(alpha, Color.red(primaryInt), Color.green(primaryInt), Color.blue(primaryInt))
            setShadowLayer(8f, 0f, 3f, Color.argb(120, 0, 0, 0))
        }
        canvas.drawText(line, textureSize * 0.5f, cy, paint)
    }

    private fun buildLinearGradient(
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        angleDeg: Float,
        startColor: Int,
        endColor: Int
    ): LinearGradient {
        val rad = Math.toRadians(angleDeg.toDouble())
        val dx = cos(rad).toFloat() * halfW
        val dy = sin(rad).toFloat() * halfH
        return LinearGradient(cx - dx, cy - dy, cx + dx, cy + dy, startColor, endColor, Shader.TileMode.CLAMP)
    }

    data class RenderOutput(val bitmap: Bitmap, val changed: Boolean)
}
