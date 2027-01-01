package com.example.ui.cards

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The little scenes on the habit cards, drawn after the "Today" screens in docs/animation-references.
 *
 * Everything is in dp: call them inside `inDp { }`. `w` and `h` are the size of the card. `on` draws the white-on-purple
 * version of a finished habit, `t` is a running time in seconds that only stands still when nothing moves.
 */

internal val CardPurple = Color(0xFF8B5CF6)
private val White = Color.White
private val Ink = Color(0xFF111827)
private const val TAU = (2 * PI).toFloat()

internal fun DrawScope.inDp(draw: DrawScope.() -> Unit) = scale(density, density, pivot = Offset.Zero) { draw() }

private fun white(alpha: Float) = White.copy(alpha = alpha)
private fun mix(a: Float, b: Float, u: Float) = a + (b - a) * u
private fun part(u: Float, from: Float, to: Float) = ((u - from) / (to - from)).coerceIn(0f, 1f)
private fun smooth(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

private fun DrawScope.box(x: Float, y: Float, width: Float, height: Float, radius: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(radius))

private fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) =
    drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))

private fun line(from: Float, to: Float, step: Float, y: (Float) -> Float) = Path().apply {
    moveTo(from, y(from))
    var x = from
    while (x < to) {
        x = min(x + step, to)
        lineTo(x, y(x))
    }
}

private fun round(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** The purple of a finished habit sweeps in from the left behind a wavy front. */
internal fun purpleFront(w: Float, h: Float, progress: Float): Path {
    val front = mix(-30f, w + 40f, progress)
    return Path().apply {
        moveTo(-10f, -10f)
        var y = -10f
        while (y <= h + 10f) {
            lineTo(front + 9f * sin(y / 19f + progress * 5f) * sin(PI.toFloat() * progress), y)
            y += 4f
        }
        lineTo(-10f, h + 10f)
        close()
    }
}

// ---------- the little fox ----------

private fun svg(data: String): Path = PathParser().parsePathString(data).toPath()
private val head = svg("M-255 54Q-228 22-212-14C-176-108-96-156 0-156C96-156 176-108 212-14Q228 22 255 54C204 112 108 176 0 176C-108 176-204 112-255 54Z")
private val ear = svg("M56-130C84-192 134-240 211-266C238-204 246-150 242-100Q238-50 208 4Z")
private val earTip = svg("M120-290H260V-166L220-180L196-240L170-202L122-222Z")
private val earInside = svg("M199-240Q174-176 148-120L183-126L171-104Q186-74 196-46Q224-104 220-160Q216-206 199-240Z")
private val mask = svg("M-261 57C-216 18-152 16-106 37C-80 50-60 60-30 60H30C60 60 80 50 106 37C152 16 216 18 261 57L330 280H-330Z")
private val nose = svg("M-26 52Q0 45 26 52Q44 57 34 70Q18 88 5 95Q0 98-5 95Q-18 88-34 70Q-44 57-26 52Z")
private val mouth = svg("M-58 98C-46 152 46 152 58 98Q0 122-58 98Z")
private val headband = svg("M-250-78Q0-138 250-78")
private val tail = svg("M0 3C-9 8-21 2-21-9C-15-5-7-7 0-4Z")
private val Orange = Color(0xFFF1761D)
private val FaceInk = Color(0xFF4A0F38)

private enum class Eyes { OPEN, HAPPY, SHUT }

private fun DrawScope.foxHead(eyes: Eyes, hasHeadband: Boolean, isMouthOpen: Boolean) {
    for (side in listOf(-1f, 1f)) scale(side, 1f, Offset.Zero) {
        drawPath(ear, Orange)
        clipPath(ear) { drawPath(earTip, Color(0xFF0D0508)) }
        drawPath(earInside, White)
    }
    drawPath(head, Orange)
    clipPath(head) {
        drawPath(mask, White)
        if (hasHeadband) drawPath(headband, Color(0xFF23B5A5), style = Stroke(46f))
    }
    drawPath(nose, FaceInk)
    for (side in listOf(-1f, 1f)) {
        val x = side * 116f
        when (eyes) {
            Eyes.OPEN -> {
                oval(x, 0f, 31f, 40f, FaceInk)
                oval(x + 11f, -14f, 11f, 12f, White)
            }
            Eyes.HAPPY -> drawPath(Path().apply { moveTo(x - 34, 12f); quadraticTo(x, -44f, x + 34, 12f) }, FaceInk, style = round(24f))
            Eyes.SHUT -> drawPath(Path().apply { moveTo(x - 34, -8f); quadraticTo(x, 34f, x + 34, -8f) }, FaceInk, style = round(24f))
        }
    }
    if (isMouthOpen) {
        drawPath(mouth, Color(0xFF7C1F3D))
        drawPath(mouth, FaceInk, style = round(16f))
    } else {
        drawPath(Path().apply { moveTo(-50f, 104f); quadraticTo(0f, 138f, 50f, 104f) }, FaceInk, style = round(24f))
    }
}

/** The fox with its feet at [x], [y]. [go] is how much it runs, [stride] where its legs are. */
private fun DrawScope.tinyFox(
    x: Float, y: Float, size: Float, t: Float,
    go: Float = 0f, stride: Float = 0f, isHappy: Boolean = false, hasHeadband: Boolean = false, facesLeft: Boolean = false
) {
    withTransform({
        translate(x, y)
        scale(if (facesLeft) -size else size, size, Offset.Zero)
        rotate(degrees = 7.5f * go, pivot = Offset.Zero)
    }) {
        withTransform({
            translate(-7f, -9f)
            rotate(degrees = -20f + 9f * sin(t * 11) * go + 5f * sin(t * 2.5f), pivot = Offset.Zero)
        }) {
            drawPath(tail, Color(0xFFD9591A))
            clipPath(tail) { drawRect(White, Offset(-24f, -14f), Size(9.5f, 18f)) }
        }
        for (side in listOf(-1f, 1f)) {
            val phase = stride + if (side > 0) PI.toFloat() else 0f
            oval(
                4f * side * (1 - go * .7f) + 8f * sin(phase) * go,
                -1.8f - 5.5f * max(0f, cos(phase)) * go, 4.2f, 2.6f, Color(0xFF50352F)
            )
        }
        oval(0f, -10f, 8.6f, 9f, Orange)
        oval(2f, -9f, 4.4f, 6.6f, White)
        withTransform({
            translate(2f, -26f + 1.2f * sin(stride * 2) * go)
            scale(.066f, .066f, Offset.Zero)
        }) { foxHead(if (isHappy) Eyes.HAPPY else Eyes.OPEN, hasHeadband, isMouthOpen = true) }
    }
}

// ---------- water: a clear bottle lying down ----------

internal fun bottlePath(w: Float, h: Float): Path {
    val middle = h / 2
    val bottom = h - 1
    return Path().apply {
        moveTo(20f, 1f)
        lineTo(w - 72, 1f)
        cubicTo(w - 50, 1f, w - 49, middle - 27, w - 31, middle - 26)
        lineTo(w - 21, middle - 26)
        lineTo(w - 21, middle + 26)
        lineTo(w - 31, middle + 26)
        cubicTo(w - 49, middle + 27, w - 50, bottom, w - 72, bottom)
        lineTo(20f, bottom)
        cubicTo(9.5f, bottom, 1f, bottom - 8.5f, 1f, bottom - 19)
        lineTo(1f, 20f)
        cubicTo(1f, 9.5f, 9.5f, 1f, 20f, 1f)
        close()
    }
}

/** [level] is how full it is, [slosh] how far the surface tilts, [bubbles] runs from 0 to 1 after each sip. */
internal fun DrawScope.waterScene(w: Float, h: Float, level: Float, slosh: Float, bubbles: Float, t: Float, isDark: Boolean) {
    drawPath(bottlePath(w, h), if (isDark) Color(0xFF15212A) else Color(0xFFF4FAFE))
    if (level < .004f) return
    fun surface(shift: Float, strength: Float): (Float) -> Float = { x ->
        h - (h - 18) * level + shift + slosh * strength * ((x / w - .5f) * 1.6f + .22f * sin(x / 34 + t * 7))
    }
    fun water(shift: Float, strength: Float) = line(0f, w, 6f, surface(shift, strength)).apply {
        lineTo(w, h + 4); lineTo(0f, h + 4); close()
    }
    clipPath(bottlePath(w, h)) {
        drawPath(water(-2.6f, .55f), if (isDark) Color(0xFF38B6EE).copy(alpha = .55f) else Color(0xFF8FD6F7))
        val body = water(0f, 1f)
        drawPath(
            body,
            if (isDark) Brush.verticalGradient(listOf(Color(0xFF14597E), Color(0xFF0C3E5A)), 14f, h)
            else Brush.verticalGradient(listOf(Color(0xFFC9ECFD), Color(0xFFA5DCF8)), 14f, h)
        )
        if (bubbles > 0f && bubbles < 1f) clipPath(body) {
            for (i in 0 until 12) {
                val u = part(bubbles, i * .035f, .6f + i * .035f)
                if (u <= 0f || u >= 1f) continue
                val x = 34f + (i * 83 % 97) / 97f * (w - 130) + 3f * sin(u * 9 + i)
                drawCircle(white(.75f * (1 - u * u)), 1.6f + i % 4, Offset(x, h - 4 - (h - 30) * level * u))
            }
        }
    }
}

/** The glass itself, over the water and the purple. */
internal fun DrawScope.bottleGlass(w: Float, h: Float, isDark: Boolean) {
    val middle = h / 2
    val shine = white(if (isDark) .22f else .5f)
    drawLine(shine, Offset(28f, 10f), Offset(w - 146, 10f), 4f, StrokeCap.Round)
    drawLine(shine, Offset(w - 132, 10f), Offset(w - 120, 10f), 4f, StrokeCap.Round)
    drawPath(bottlePath(w, h), if (isDark) Color(0xFF35505F) else Color(0xFFB4CFDF), style = Stroke(2f))
    box(w - 22, middle - 33, 21f, 66f, 6f, CardPurple)
    for (x in listOf(w - 15, w - 8)) drawLine(white(.45f), Offset(x, middle - 23), Offset(x, middle + 23), 2f, StrokeCap.Round)
}

// ---------- gym: plates on a bar ----------

internal val PlateColors = listOf(Color(0xFF23B5A5), Color(0xFFF5A524), Color(0xFFF0567A), Color(0xFF8B5CF6))
private val plateShades = listOf(Color(0xFF14857F), Color(0xFFC27A0C), Color(0xFFBE2F53), Color(0xFF6336D0))

/** [load] is how many of the [count] pairs of plates are on; a fraction is a pair that is still sliding. */
internal fun DrawScope.barbellScene(w: Float, h: Float, load: Float, count: Int, on: Boolean, isDark: Boolean) {
    val y0 = h - 32
    val middle = w / 2
    val half = min(w / 2 - 28, 190f)
    val sag = .7f * load * 4 / count
    fun y(x: Float) = y0 + sag * (x / 150) * (x / 150)
    val bar = Path().apply {
        moveTo(middle - half, y(half)); quadraticTo(middle, y0 * 2 - y(half), middle + half, y(half))
    }
    drawPath(bar, if (on) white(.55f) else Color(0xFF8F97AD), style = round(6f))
    translate(0f, -1.2f) { drawPath(bar, if (on) White else Color(0xFFC9CFDD), style = round(3f)) }
    val gap = min(15.5f, 86f / max(1, count - 1))
    val thick = min(13f, gap - 1.5f)
    for (side in listOf(-1f, 1f)) {
        box(middle + side * 50 - 4, y(50f) - 8, 8f, 16f, 3f, if (on) White else Color(0xFF8F97AD))
        for (i in 0 until count) {
            val place = 60 + i * gap
            // two big pairs, then smaller and smaller
            val size = if (count == 1) 45f else 45f - 19f * max(0f, i / (count - 1f) - .33f) / .67f
            if (!on) drawRoundRect(
                (if (isDark) White else Ink).copy(alpha = .16f), Offset(middle + side * place - thick / 2, y(place) - size / 2),
                Size(thick, size), CornerRadius(4f), Stroke(1.3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3.4f)))
            )
            val u = (load - i).coerceIn(0f, 1f)
            if (u <= 0f) continue
            val x = middle + side * mix(half + 40, place, u * u)
            val top = y(place) - size / 2
            box(x - thick / 2, top, thick, size, 4f, if (on) white(.62f) else plateShades[i % 4])
            box(x - thick / 2, top, thick, size - 4, 4f, if (on) White else PlateColors[i % 4])
            box(x - thick * .29f, top + 5, thick * .2f, size * .4f, 1.3f, if (on) CardPurple.copy(alpha = .35f) else white(.55f))
        }
    }
}

// ---------- meditation: the card breathes ----------

/** Seconds of one breath in and out. */
internal const val BREATH = 7f

internal fun DrawScope.breathScene(w: Float, h: Float, awake: Float, t: Float, isDark: Boolean) {
    if (awake <= .01f) return
    val u = t % BREATH / BREATH
    val full = .5f - .5f * cos(TAU * u)
    val center = Offset(38f, h / 2)
    val color = CardPurple.copy(alpha = if (isDark) .2f else .13f)
    drawCircle(color, mix(34f, w * 1.02f, full) * awake, center)
    drawCircle(color, mix(34f, w * .66f, full) * awake, center)
    drawCircle(color, mix(30f, w * .4f, full) * awake, center)
}

// ---------- reading: an open book ----------

private class Paper(val page: Color, val edge: Color, val shade: Color, val ink: Color, val art: Color, val cover: Color, val spine: Color)

private val dayPaper = Paper(
    Color(0xFFFFF9EC), Color(0xFFE3D3B8), Color(0xFFF1E4CD), Color(0xFFD9C8AA), Color(0xFFFFB36B), Color(0xFF3B82E6), Color(0xFF2359B3)
)
private val nightPaper = Paper(
    Color(0xFF2A261F), Color(0xFF4A4233), Color(0xFF3A3428), Color(0xFF5B513F), Color(0xFFB5743A), Color(0xFF2F64B0), Color(0xFF1D4486)
)
private val donePaper = Paper(
    Color(0xFF8B5CF6), Color(0xFF6C40D6), Color(0xFF7A4BE8), white(.28f), white(.34f), Color(0xFF7446E2), Color(0xFF5B32BF)
)

private fun pagePath(width: Float, height: Float, side: Int) = Path().apply {
    // the paper dips towards the spine
    fun dip(x: Float) = 5 * exp(-(if (side > 0) x else width - x) / 9)
    for (i in 0..24) { val x = width * i / 24; if (i == 0) moveTo(x, dip(x)) else lineTo(x, dip(x)) }
    for (i in 24 downTo 0) { val x = width * i / 24; lineTo(x, height - 5 + dip(x)) }
    close()
}

private fun paperOf(done: Boolean, isDark: Boolean) = if (done) donePaper else if (isDark) nightPaper else dayPaper

/** [pages] turned so far; [done] 0..1 colours the book. The page in the air is drawn by [turningPage], over the text. */
internal fun DrawScope.bookScene(w: Float, h: Float, pages: Int, parts: Int, done: Float, isDark: Boolean) {
    val plain = paperOf(false, isDark)
    val cover = lerp(plain.cover, donePaper.cover, done)
    val spine = lerp(plain.spine, donePaper.spine, done)
    val paper = paperOf(done > .5f, isDark)
    val middle = w / 2
    val pageWidth = middle - 10
    val pageHeight = h - 18
    val ribbon = Path().apply {
        moveTo(middle + 10, h - 18); lineTo(middle + 22, h - 18); lineTo(middle + 22, h + 11)
        lineTo(middle + 16, h + 5); lineTo(middle + 10, h + 11); close()
    }
    drawPath(ribbon, Color(0xFFF0567A))
    box(0f, 2f, w, h - 2, 16f, spine)
    box(0f, 0f, w, h - 4, 16f, cover)
    box(middle - 7, 0f, 14f, h - 4, 3f, spine)
    val read = (pages.toFloat() / parts * 4)
    for ((side, sheets) in listOf(-1 to 1 + read, 1 to 5 - read)) {
        for (q in sheets.toInt().coerceIn(1, 5) downTo 1) translate((if (side > 0) middle else middle - pageWidth) + side * q * 1.35f, 7 + q * 1.1f) {
            drawPath(pagePath(pageWidth, pageHeight, side), if (q % 2 == 1) paper.edge else paper.shade)
        }
        translate(if (side > 0) middle else middle - pageWidth, 7f) {
            drawPath(pagePath(pageWidth, pageHeight, side), paper.page)
            clipPath(pagePath(pageWidth, pageHeight, side)) {
                val shadow = if (done > .5f) Color(0x6B321478) else Color(0x4D785028)
                val spineX = if (side > 0) 0f else pageWidth
                drawRect(Brush.horizontalGradient(listOf(shadow, Color.Transparent), spineX, spineX + side * 26), size = Size(pageWidth, pageHeight))
            }
            if (side > 0) printedPage(pageWidth, pageHeight, pages, paper)
        }
    }
}

private fun DrawScope.printedPage(width: Float, height: Float, number: Int, paper: Paper) {
    fun text(length: Float, y: Float) = drawLine(paper.ink, Offset(24f, y), Offset(24 + min(length, width - 40), y), 4.4f, StrokeCap.Round)
    if (number % 2 == 1) {
        box(22f, 22f, 74f, 46f, 6f, paper.art)
        drawCircle(Color(0xFFFFF3D6), 6f, Offset(80f, 36f))
        val hills = Path().apply { moveTo(26f, 68f); lineTo(42f, 43f); lineTo(56f, 57f); lineTo(66f, 48f); lineTo(90f, 68f); close() }
        drawPath(hills, if (paper === donePaper) white(.4f) else Color(0xFFE98A3D))
    } else {
        listOf(74f, 66f, 74f, 52f).forEachIndexed { i, length -> text(length, 26f + 12 * i) }
    }
    listOf(122f, 114f, 122f, if (number % 2 == 1) 60f else 88f).forEachIndexed { i, length ->
        if (82 + 12 * i < height - 10) text(length, 82f + 12 * i)
    }
}

/** A sheet on its way from the right to the left ([turn] 0..1), or back. It hinges on the spine and lifts at its edge. */
internal fun DrawScope.turningPage(w: Float, h: Float, turn: Float, done: Boolean, isDark: Boolean) {
    if (turn <= .01f || turn >= .99f) return
    val paper = paperOf(done, isDark)
    val middle = w / 2
    val angle = PI.toFloat() * turn
    val reach = cos(angle) * (middle - 10)
    val lift = sin(angle) * 30
    val height = h - 18
    val lag = sin(angle) * 16 // the free edge trails behind
    val sheet = Path().apply {
        moveTo(middle, 9f)
        quadraticTo(middle + reach * .5f + lag, 7 - lift * .9f, middle + reach, 7 - lift)
        lineTo(middle + reach, 7 - lift + height)
        quadraticTo(middle + reach * .5f + lag, 7 + height - lift * .9f, middle, 7 + height)
        close()
    }
    val shade = lerp(paper.page, Color(0xFF46231A), .1f + .16f * sin(angle))
    drawPath(sheet, Brush.horizontalGradient(listOf(shade, paper.page), middle, middle + reach))
    drawPath(sheet, paper.edge, style = Stroke(1.2f))
    if (abs(reach) > 40) for (i in 0 until 7) {
        val y = 34f + i * 13
        fun rise(u: Float) = y - lift * u
        drawLine(paper.ink, Offset(middle + reach * .18f, rise(.18f)), Offset(middle + reach * .8f, rise(.8f)), 4f, StrokeCap.Round)
    }
}

// ---------- running: along the road to the flag ----------

private fun roadY(x: Float, h: Float) = h - 28.5f - 6.5f * sin((x - 20) / 40)
internal val RunOrange = Color(0xFFFF8A3D)
private val RunOrangeDark = Color(0xFFE56A1B)

/** [way] is how far along the fox is, [go] how much it is jogging right now. */
internal fun DrawScope.roadScene(
    w: Float, h: Float, way: Float, parts: Int, go: Float, t: Float, on: Boolean, isDark: Boolean
) {
    val start = 32f
    val end = w - 44
    val drift = -10 * way
    fun hill(y: Float, size: Float, width: Float, speed: Float, color: Color) {
        val path = line(-10f, w + 10, 6f) { x ->
            y - size * sin((x - drift * speed) / width) - size * .5f * sin((x - drift * speed) / (width * .43f) + 1)
        }.apply { lineTo(w + 10, h + 10); lineTo(-10f, h + 10); close() }
        drawPath(path, color)
    }
    hill(h - 43, 7f, 52f, .5f, if (on) white(.09f) else if (isDark) Color(0xFF18281F) else Color(0xFFE4F4EA))
    hill(h - 29, 5f, 38f, 1.4f, if (on) white(.11f) else if (isDark) Color(0xFF1F3527) else Color(0xFFCFEBD9))
    for ((at, height) in listOf(.31f to 12f, .49f to 15f, .53f to 11f, .73f to 14f)) {
        val x = at * w + drift * .5f
        val y = h - 40 - 7 * sin(at * w / 52)
        box(x - 1, y - 5, 2f, 7f, 1f, if (on) white(.35f) else Color(0xFFA9805E))
        oval(x, y - 4 - height * .55f, height * .42f, height * .62f, if (on) white(.3f) else if (isDark) Color(0xFF3E7D56) else Color(0xFF8CCFA6))
    }
    fun road(from: Float, to: Float, width: Float, color: Color) =
        drawPath(line(from, to, 5f) { roadY(it, h) }, color, style = round(width))
    road(start - 14, end + 10, 17f, if (on) Color(0x593C148C) else if (isDark) Color(0xFF3A4150) else Color(0xFFC4CBD8))
    road(start - 14, end + 10, 13.5f, if (on) white(.3f) else if (isDark) Color(0xFF2B313D) else Color(0xFFDDE2EB))
    val here = mix(start, end, way)
    if (way > .003f) {
        road(start - 14, here, 13.5f, if (on) White else RunOrangeDark)
        road(start - 14, here, 11.5f, if (on) White else RunOrange)
    }
    drawPath(
        line(start - 10, end + 8, 5f) { roadY(it, h) },
        if (on) CardPurple.copy(alpha = .45f) else white(if (isDark) .5f else .95f),
        style = Stroke(1.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f)))
    )
    if (parts in 2..12) for (i in 1 until parts) {
        val x = mix(start, end, i.toFloat() / parts)
        val isPast = way >= i.toFloat() / parts - .004f
        drawCircle(if (on) CardPurple else White, 4.2f, Offset(x, roadY(x, h)))
        drawCircle(if (on) White else if (isPast) RunOrangeDark else Color(0xFFB3BBCA), 4.2f, Offset(x, roadY(x, h)), style = Stroke(2f))
    }
    flag(end + 14, roadY(end, h) - 3, way >= .999f, t, on)
    if (!on) {
        val x = mix(start, end - 25, way)
        val stride = way * parts * PI.toFloat() * 5
        val hop = go * 4 * abs(sin(stride))
        if (go > .05f) for (i in 0 until 3) {
            val u = (t * 3 + i / 3f) % 1f
            drawCircle(Color(0x809688A0).copy(alpha = .5f * (1 - u) * go), 2.4f * sin(PI.toFloat() * u), Offset(x - 8 - 9 * u, roadY(x, h) - 2 - 6 * u))
        }
        oval(x, roadY(x, h) + 1.5f, 9f, 2.2f, Ink.copy(alpha = .18f))
        tinyFox(x, roadY(x, h) + 1 - hop, .86f, t, go = go, stride = stride, isHappy = way >= .999f, hasHeadband = true)
    }
}

private fun DrawScope.flag(x: Float, y: Float, isReached: Boolean, t: Float, on: Boolean) {
    box(x - 1.2f, y - 37, 2.4f, 40f, 1.2f, if (on) White else Color(0xFF8F97AD))
    fun point(u: Float, v: Float) = Offset(x - 1 - 21 * u, y - 35 + 14 * v + 1.4f * u * sin(u * 5 - t * 7))
    for (i in 0 until 4) for (j in 0 until 3) {
        val square = Path().apply {
            val corners = listOf(point(i / 4f, j / 3f), point((i + 1) / 4f, j / 3f), point((i + 1) / 4f, (j + 1) / 3f), point(i / 4f, (j + 1) / 3f))
            corners.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        val isColored = (i + j) % 2 == 1
        drawPath(square, if (isColored) (if (on) CardPurple else if (isReached) RunOrange else Color(0xFF374151)) else if (on) White else Color(0xFFF3F4F6))
    }
}

// ---------- sleep: the sky over the den ----------

private val stars = listOf(
    .07f to 18f, .17f to 84f, .42f to 88f, .52f to 14f, .58f to 58f, .70f to 22f, .78f to 62f, .81f to 92f, .33f to 100f, .93f to 84f, .64f to 84f
)

/** [night] 0 is the evening and 1 the dark, [day] 1 the morning; [way] is how much of the night has passed. */
internal fun DrawScope.skyScene(w: Float, h: Float, night: Float, day: Float, way: Float, isAsleep: Boolean, isOut: Float, t: Float, on: Boolean) {
    fun tint(evening: Long, dark: Long, morning: Long) = lerp(lerp(Color(evening), Color(dark), night), Color(morning), day)
    if (!on) drawRect(
        Brush.verticalGradient(
            0f to tint(0xFF5D4AA6, 0xFF17184A, 0xFF8ED2FF), .55f to tint(0xFFA565A8, 0xFF2A2A6E, 0xFFBFE6FF),
            1f to tint(0xFFFFA878, 0xFF45408F, 0xFFFFE9CC), startY = 0f, endY = h
        ), size = Size(w, h)
    )
    val dark = if (on) 0f else night * (1 - day)
    if (dark > .01f) stars.forEachIndexed { i, (x, y) ->
        val size = (1.1f + i % 3 * .25f) * dark * (.75f + .25f * sin(t * 2 + i * 2))
        val star = Path().apply {
            for (j in 0 until 8) {
                val a = j * PI.toFloat() / 4
                val r = if (j % 2 == 1) size * .5f else size * 1.7f
                if (j == 0) moveTo(x * w + cos(a) * r, y + sin(a) * r) else lineTo(x * w + cos(a) * r, y + sin(a) * r)
            }
            close()
        }
        drawPath(star, Color(0xFFFFE9A8))
    }
    // the moon and the sun take the same way across the sky
    fun orb(u: Float) = Offset(w - 122 - 72 * cos(PI.toFloat() * u), h - 26 - 86 * sin(PI.toFloat() * u))
    if (dark > .05f) crescent(orb(mix(.12f, .88f, way.coerceIn(0f, 1f))), 11f, Color(0xFFFFE08A).copy(alpha = dark))
    val sun = if (on) .5f else day * .5f
    if (sun > .02f) {
        val at = orb(sun)
        for (i in 0 until 10) {
            val a = i / 10f * TAU + t * .35f
            val far = if (i % 2 == 1) 19f else 21f
            drawLine(
                if (on) white(.55f) else Color(0xFFFFC24A), Offset(at.x + cos(a) * 15, at.y + sin(a) * 15),
                Offset(at.x + cos(a) * far, at.y + sin(a) * far), 2.4f, StrokeCap.Round
            )
        }
        drawCircle(if (on) white(.75f) else Color(0xFFFFCF5C), 11.5f, at)
    }
    fun hill(y: Float, size: Float, width: Float, shift: Float, color: Color) = drawPath(
        line(-10f, w + 10, 6f) { x -> y - size * sin((x + shift) / width) }.apply { lineTo(w + 10, h + 10); lineTo(-10f, h + 10); close() }, color
    )
    hill(h - 30, 8f, 46f, 30f, if (on) white(.1f) else tint(0xFF8A5AA0, 0xFF2C2A6B, 0xFFBFE8C8))
    hill(h - 17, 5f, 60f, -40f, if (on) white(.12f) else tint(0xFF5C3F86, 0xFF1E1D52, 0xFF8FD3A6))

    val breath = if (isAsleep) sin(t * 1.6f) else 0f
    val light = if (on) 0f else (1 - night) * (1 - day)
    withTransform({ translate(w - 108, h - 19); scale(1 + .012f * breath, 1 + .03f * breath, Offset.Zero) }) {
        den(light, on, dark > .5f, breath, max(day, if (on) 1f else 0f), ::tint)
    }
    if (isAsleep && !on) for (i in 0 until 3) {
        val u = (t * .32f + i / 3f) % 1f
        val size = mix(3.5f, 8f, u)
        val alpha = smooth(u / .18f) * (1 - smooth((u - .65f) / .35f))
        translate(w - 90 + 16 * u + 3 * sin(u * 7 + i), h - 67 - 30 * u) {
            val z = Path().apply { moveTo(-size * .42f, -size / 2); lineTo(size * .42f, -size / 2); lineTo(-size * .42f, size / 2); lineTo(size * .42f, size / 2) }
            drawPath(z, white(alpha), style = round(size * .26f))
        }
    }
    if (isOut > .01f && !on) {
        val x = w - 118 - 28 * isOut
        oval(x, h - 15.5f, 8f, 2f, Ink.copy(alpha = .16f))
        tinyFox(x, h - 16, .86f * smooth(isOut * 2), t, go = sin(PI.toFloat() * isOut), stride = isOut * 12, isHappy = isOut > .9f, facesLeft = true)
    }
}

private fun DrawScope.crescent(at: Offset, r: Float, color: Color) = withTransform({ translate(at.x, at.y); rotate(-28f, Offset.Zero) }) {
    val moon = Path().apply {
        arcTo(Rect(-r, -r, r, r), 90f, 180f, true)
        quadraticTo(-r * .9f, 0f, 0f, r)
        close()
    }
    drawPath(moon, color)
}

internal fun DrawScope.moonIcon(at: Offset, r: Float) = crescent(at, r, Color(0xFFFFE08A))

private fun DrawScope.den(light: Float, on: Boolean, isNight: Boolean, breath: Float, door: Float, tint: (Long, Long, Long) -> Color) {
    val wall = if (on) white(.28f) else tint(0xFFF3D9BE, 0xFF6A639F, 0xFFFFF4E2)
    val wallShade = if (on) white(.2f) else tint(0xFFD9B69A, 0xFF514B85, 0xFFEBD5B8)
    val roof = if (on) White else tint(0xFFE0586F, 0xFF4A3C8C, 0xFFF0567A)
    box(13f, -43f, 7f, 14f, 1.5f, if (on) white(.7f) else tint(0xFFB8405C, 0xFF392E72, 0xFFC93E62))
    box(-23f, -27f, 46f, 29f, 4f, wall)
    box(-23f, -5f, 46f, 7f, 3f, wallShade)
    val roofPath = Path().apply { moveTo(-29f, -25f); lineTo(0f, -46f); lineTo(29f, -25f); close() }
    drawPath(roofPath, roof)
    drawPath(roofPath, roof, style = round(5f))
    if (light > .02f) drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFD66E).copy(alpha = .5f * light), Color.Transparent), Offset(11.5f, -14.5f), 24f), 24f, Offset(11.5f, -14.5f)
    )
    val window = Path().apply { addRoundRect(RoundRect(4f, -22f, 19f, -7f, CornerRadius(3f))) }
    drawPath(window, if (on) CardPurple else lerp(tint(0xFF2B2760, 0xFF2B2760, 0xFFBFE6FF), Color(0xFFFFD76A), light))
    if (!on && door < .5f) clipPath(window) {
        withTransform({ translate(11.5f, if (isNight) -11.3f + .5f * breath else -12.5f); scale(.027f, .027f, Offset.Zero) }) {
            foxHead(if (isNight) Eyes.SHUT else Eyes.OPEN, hasHeadband = false, isMouthOpen = false)
        }
        if (isNight) drawPath(window, Color(0xFF2B2760).copy(alpha = .45f))
    }
    drawPath(window, if (on) White else wallShade, style = Stroke(1.8f))
    box(-17f, -20f, 14f, 22f, 5f, if (on) CardPurple else tint(0xFF3A2B63, 0xFF23204F, 0xFF5A3C2E))
    val leaf = 14f * (1 - .78f * door)
    box(-17f, -20f, leaf, 22f, min(5f, leaf / 2), if (on) white(.6f) else tint(0xFFA8623F, 0xFF4B3A78, 0xFFC8784C))
}

// ---------- study: a desk where every block of time writes a sheet full ----------

internal val StudyAmber = Color(0xFFF59E0B)

internal fun DrawScope.deskScene(w: Float, h: Float, way: Float, parts: Int, lamp: Float, isBusy: Boolean, t: Float, on: Boolean, isDark: Boolean) {
    val desk = h - 23
    val light = if (on) 1f else lamp
    if (!on && light > .01f) drawRect((if (isDark) Color(0xFF2B2517) else Color(0xFFFFF7E2)).copy(alpha = light), size = Size(w, h))
    if (light > .01f) {
        val beam = Path().apply { moveTo(51f, desk - 28); lineTo(66f, desk - 37); lineTo(178f, desk); lineTo(56f, desk); close() }
        val glow = if (on) white(.34f) else Color(0xFFFFCD50).copy(alpha = (if (isDark) .4f else .62f) * light)
        drawPath(beam, Brush.linearGradient(listOf(glow, glow.copy(alpha = .05f)), Offset(58f, desk - 33), Offset(118f, desk)))
    }
    for (i in 0 until parts) sheet(w - 21 - (parts - i) * 39, desk - 43, (way * parts - i).coerceIn(0f, 1f), i, isBusy, t, on, isDark)
    val foxX = 122f
    val nod = if (isBusy) .5f * sin(t * 26) else 0f
    tinyFox(foxX, desk - 2 + nod * .4f, .88f, t, isHappy = on || way >= .999f)
    drawRect(if (on) CardPurple else if (isDark) Color(0xFF6B4F37) else Color(0xFFE9BE93), Offset(0f, desk - 2), Size(w, 40f))
    if (on) drawRect(white(.2f), Offset(0f, desk - 2), Size(w, 40f))
    drawRect(if (on) white(.35f) else if (isDark) Color(0xFF86664A) else Color(0xFFF5D3AF), Offset(0f, desk - 2), Size(w, 2.6f))
    // the laptop, seen from behind
    oval(foxX, desk + 7.5f, 25f, 3f, Color(0x2E5A3214))
    box(foxX - 23 + nod, desk + 2.5f, 46f, 4.6f, 2.2f, if (on) white(.75f) else Color(0xFF8B94A8))
    box(foxX - 18.5f + nod, desk - 17, 37f, 20.5f, 3.6f, if (on) White else Color(0xFFA9B2C6))
    drawCircle(if (on) CardPurple else Color(0xFFDDE3EE), 2.8f, Offset(foxX + nod, desk - 6.5f))
    if (isBusy && !on) for (q in 0 until 6) {
        val u = (t * 1.8f + q / 6f) % 1f
        val side = if (q % 2 == 1) 1f else -1f
        val a = -.5f - .5f * (q % 3)
        drawLine(
            StudyAmber.copy(alpha = sin(PI.toFloat() * u)), Offset(foxX + side * (23 + 6 * u), desk - 5 + a * 7 - 5 * u),
            Offset(foxX + side * (27 + 8 * u), desk - 7 + a * 8 - 7 * u), 1.8f, StrokeCap.Round
        )
    }
    // lamp
    val metal = if (on) White else Color(0xFF7C5CE0)
    val metalDark = if (on) white(.7f) else Color(0xFF5B3FC0)
    oval(28f, desk + 5, 13f, 3.6f, metalDark)
    oval(28f, desk + 3.4f, 13f, 3.4f, metal)
    drawPath(Path().apply { moveTo(28f, desk + 2); lineTo(20f, desk - 21); lineTo(45f, desk - 41) }, metal, style = round(3.4f))
    drawCircle(metalDark, 3.2f, Offset(20f, desk - 21))
    withTransform({ translate(51f, desk - 39); rotate(-31f, Offset.Zero) }) {
        if (light > .01f) oval(0f, 7.5f, 6.4f, 5f, if (on) White else lerp(Color(0xFFE7DFFB), Color(0xFFFFE27A), light))
        val shade = Path().apply { moveTo(-10f, 8f); quadraticTo(-9.5f, -7f, 0f, -7f); quadraticTo(9.5f, -7f, 10f, 8f); close() }
        drawPath(shade, metal)
        drawPath(shade, metal, style = round(2f))
    }
    // mug
    if (w > 300 || parts < 3) {
        val x = 160f
        drawArc(if (on) White else Color(0xFFE5476B), -90f, 180f, false, Offset(x + 11, desk - 4.7f), Size(8.4f, 8.4f), style = Stroke(2.6f))
        box(x, desk - 8, 15.4f, 15f, 3f, if (on) White else Color(0xFFF0567A))
        box(x, desk - 8, 15.4f, 3f, 1.4f, if (on) CardPurple.copy(alpha = .35f) else Color(0xFF7A4A35))
        if (light > .5f) for (q in 0 until 2) {
            val steam = Path().apply {
                for (k in 0..8) {
                    val v = k / 8f
                    val sx = x + 4.5f + q * 6 + 1.9f * sin(v * 5 - t * 3 + q * 2)
                    if (k == 0) moveTo(sx, desk - 11) else lineTo(sx, desk - 11 - 12 * v)
                }
            }
            drawPath(steam, if (on) white(.55f) else Color(0x8CBEA096), style = round(1.7f))
        }
    }
}

private fun DrawScope.sheet(x: Float, y: Float, written: Float, index: Int, isBusy: Boolean, t: Float, on: Boolean, isDark: Boolean) {
    val width = 32f
    val height = 41f
    withTransform({ translate(x + width / 2, y + height / 2); rotate(listOf(-3f, 1.7f, -1.1f)[index % 3], Offset.Zero) }) {
        val left = -width / 2
        val top = -height / 2
        val full = if (on) 1f else written
        if (full <= 0f) {
            drawRoundRect(
                (if (isDark) White else Ink).copy(alpha = .22f), Offset(left, top), Size(width, height), CornerRadius(4f),
                Stroke(1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.2f, 3.4f)))
            )
            return@withTransform
        }
        box(left + 1, top + 2, width, height, 4f, Ink.copy(alpha = .14f))
        box(left, top, width, height, 4f, White)
        if (!on) drawRoundRect(Color(0xFFDCD6CB), Offset(left, top), Size(width, height), CornerRadius(4f), Stroke(1f))
        listOf(.82f, .7f, .86f, .6f, .78f).forEachIndexed { row, length ->
            val u = (full * 5 - row).coerceIn(0f, 1f)
            if (u <= 0f) return@forEachIndexed
            val lineY = top + 8 + row * 6.4f
            val from = left + 4
            val to = mix(from, left + length * width, u)
            drawLine(if (on) CardPurple.copy(alpha = .55f) else if (row == 0) StudyAmber else Color(0xFF8C93A8), Offset(from, lineY), Offset(to, lineY), 2f, StrokeCap.Round)
            if (u < 1f && !on) {
                val shake = if (isBusy) .7f * sin(t * 30) else 0f
                withTransform({ translate(to, lineY + shake); rotate(35f, Offset.Zero) }) {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(-2.4f, -5f); lineTo(2.4f, -5f); close() }, Color(0xFFF3D6AE))
                    box(-2.4f, -19f, 4.8f, 14f, .6f, Color(0xFFFFC533))
                    box(-2.4f, -22.5f, 4.8f, 4f, 1.4f, Color(0xFFF0567A))
                }
            }
        }
        if (full >= 1f) translate(9f, 14f) {
            drawCircle(if (on) CardPurple else Color(0xFF10B981), 8f, Offset.Zero)
            drawCircle(White, 8f, Offset.Zero, style = Stroke(1.6f))
            drawPath(Path().apply { moveTo(-3.3f, .2f); lineTo(-.9f, 2.7f); lineTo(3.6f, -2.4f) }, White, style = round(2.2f))
        }
    }
}

// ---------- the week in paw prints ----------

private val pawPad = svg("M0-1.6C3.4-1.6 6 2 5.8 4.6C5.6 7.4 2.4 6.6 0 6.6C-2.4 6.6-5.6 7.4-5.8 4.6C-6 2-3.4-1.6 0-1.6Z")

internal fun DrawScope.pawPrint(at: Offset, size: Float, color: Color, tilt: Float) = withTransform({
    translate(at.x, at.y)
    rotate(tilt, Offset.Zero)
    scale(size / 10, size / 10, Offset.Zero)
}) {
    drawPath(pawPad, color, style = Fill)
    for ((x, y, turn) in listOf(Triple(-6.3f, -1.6f, -23f), Triple(-2.5f, -5.6f, -7f), Triple(2.5f, -5.6f, 7f), Triple(6.3f, -1.6f, 23f))) {
        rotate(turn, Offset(x, y)) { oval(x, y, 1.9f, 2.7f, color) }
    }
}
