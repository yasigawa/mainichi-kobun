package jp.kobun

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- 色 ----

/** 見出しや単語の文字。濃い紫 */
internal val Murasaki = Color(0xFF3F2A56)
private val Ink = Color(0xFF2E2A2B)
/** 選んだもの、進み具合。えび色 */
internal val Ebi = Color(0xFF8A3B5E)

internal val AppColors = lightColorScheme(
    primary = Ebi, onPrimary = Color.White,
    background = Color(0xFFFBF6E9), onBackground = Ink,
    surface = Color(0xFFFFFCF5), onSurface = Ink,
    surfaceVariant = Color(0xFFF6EEE2), onSurfaceVariant = Color(0xFF594C5C),
    surfaceContainerHigh = Color(0xFFFFFCF5),
    outline = Color(0xFFCDB9A0), outlineVariant = Color(0xFFE6DAC8),
    error = Color(0xFFB3261E),
)

/** 画面全体の背景。和紙のような生成り → うすい桜色 → うすい藤色 */
internal val Backdrop = Brush.linearGradient(
    0f to Color(0xFFFBF5E4), 0.5f to Color(0xFFFBE8EA), 1f to Color(0xFFE6DFF3),
)

/** ボタンや枠の色の組。edge は下側の厚みの色 */
internal class Tone(val top: Color, val bottom: Color, val edge: Color, val border: Color, val fg: Color)

internal val Cream = Tone(Color(0xFFFFFDF8), Color(0xFFF8EFE0), Color(0xFFD3BFA6), Color(0xFFE0D0BA), Murasaki)
internal val Primary = Tone(Color(0xFFA5486F), Color(0xFF843658), Color(0xFF5A213B), Color(0xFF8A3B5E), Color.White)
/** 合格、正解。抹茶色 */
internal val Good = Tone(Color(0xFFF0F5DF), Color(0xFFD6E4B6), Color(0xFFA2BA74), Color(0xFFB1C788), Color(0xFF344F10))
/** 不合格、まだ、不正解。うすい朱色 */
internal val Bad = Tone(Color(0xFFFFEEE5), Color(0xFFFFD8C8), Color(0xFFE6A58C), Color(0xFFEDB29C), Color(0xFF872D14))

// ---- 絵 ----

/**
 * 画面で使う絵。assets/pic/ に「ファイル名.png」か「ファイル名.webp」を置くと表示される。
 * まだファイルがない絵は、代わりに emoji を出す。
 */
enum class Pic(val file: String, val emoji: String) {
    CHARA_YET("chara_yet", "🖌️"), CHARA_PASS("chara_pass", "🌸"), CHARA_FAIL("chara_fail", "😢"),
    CHARA_PRACTICE("chara_practice", "💪"), CHARA_EMPTY("chara_empty", "🍵"),
    CALENDAR("ic_calendar", "📅"), FLAME("ic_flame", "🔥"), TEST("ic_test", "📝"), LEARNED("ic_learned", "📙"),
    READING("ic_reading", "📜"), NOTEBOOK("ic_notebook", "📚"), PRACTICE("ic_practice", "✏️"), WEAK("ic_weak", "🔍"),
    RECORD("ic_record", "🏆"), SETTINGS("ic_settings", "⚙️"),
    CORRECT("ic_correct", "⭕"), WRONG("ic_wrong", "❌"), TIMER("ic_timer", "⏰"), RETRY("ic_retry", "🔁"), CARDS("ic_cards", "🃏"),
}

private object Pics {
    private val cache = mutableMapOf<Pic, ImageBitmap?>()
    fun get(ctx: Context, p: Pic): ImageBitmap? = cache.getOrPut(p) {
        listOf("webp", "png").firstNotNullOfOrNull { ext ->
            runCatching { ctx.assets.open("pic/${p.file}.$ext").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
}

/** 絵。say を渡すと、画面を読み上げる機能がその言葉を読む。なければ飾りとして読まない */
@Composable internal fun Art(p: Pic, height: Dp, say: String? = null) {
    val ctx = LocalContext.current
    val image = remember(p) { Pics.get(ctx, p) }
    if (image != null) Image(image, say, Modifier.height(height), filterQuality = FilterQuality.Medium)
    else {
        // 文字の大きさの設定に関係なく、枠に収める
        val size = with(LocalDensity.current) { (height * 0.76f).toSp() }
        Box(Modifier.height(height), Alignment.Center) {
            Text(p.emoji, Modifier.clearAndSetSemantics { if (say != null) contentDescription = say }, fontSize = size, lineHeight = size * 1.2f, maxLines = 1, softWrap = false)
        }
    }
}

// ---- 部品 ----

/** 下に厚みのある、押すと沈むボタン */
@Composable internal fun Raised(
    onClick: () -> Unit, tone: Tone, modifier: Modifier = Modifier, enabled: Boolean = true, minHeight: Dp = 46.dp, sidePadding: Dp = 14.dp,
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(shape).background(if (down) Color.Transparent else tone.edge)
            .clickable(touch, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
            .padding(top = if (down) 4.dp else 0.dp, bottom = if (down) 0.dp else 4.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides tone.fg) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = minHeight)
                    .background(Brush.verticalGradient(listOf(tone.top, tone.bottom)), shape)
                    .border(1.5.dp, tone.border, shape).padding(horizontal = sidePadding, vertical = 6.dp),
                arrangement, Alignment.CenterVertically, content,
            )
        }
    }
}

/** 文字を大きくする設定のとき。並べる数や飾りを減らして、文字の場所を広くとる */
internal val bigText @Composable get() = LocalDensity.current.fontScale > 1.1f

/** 画面でいちばん大切なボタン */
@Composable internal fun Big(text: String, pic: Pic? = null, enabled: Boolean = true, onClick: () -> Unit) =
    Raised(onClick, Primary, Modifier.fillMaxWidth(), enabled, 52.dp, 8.dp) {
        if (pic != null) Art(pic, 32.dp)
        Text(text, Modifier.weight(1f, fill = false), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }

@Composable internal fun Sub(text: String, pic: Pic? = null, onClick: () -> Unit) =
    Raised(onClick, Cream, Modifier.fillMaxWidth(), sidePadding = 8.dp) {
        if (pic != null) Art(pic, 32.dp)
        Text(text, Modifier.weight(1f, fill = false), fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }

/** 内容をまとめる白っぽい枠 */
@Composable internal fun Panel(modifier: Modifier = Modifier, gap: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.78f), shape).border(1.5.dp, Cream.border, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        Arrangement.spacedBy(gap), content = content,
    )
}

@Composable internal fun Heading(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Murasaki)

/** 白いふちのついた大きな文字 */
@Composable internal fun OutlinedTitle(text: String, tone: Tone) {
    // 文字を大きくする設定でも、「今日は不合格」が途中で改行しない大きさまでにする
    val k = LocalDensity.current.fontScale.let { minOf(it, 1.05f) / it }
    val style = TextStyle(fontSize = 40.sp * k, lineHeight = 48.sp * k, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    val width = with(LocalDensity.current) { 8.dp.toPx() }
    Box(contentAlignment = Alignment.Center) {
        Text(text, Modifier.clearAndSetSemantics {}, style = style.copy(color = Color.White, drawStyle = Stroke(width, join = StrokeJoin.Round)))
        Text(text, style = style.copy(brush = Brush.verticalGradient(listOf(lerp(tone.fg, Color.White, 0.22f), tone.fg))))
    }
}

/** 今日の状態や合否を大きく見せる枠 */
@Composable internal fun Banner(tone: Tone, pic: Pic, title: String, sub: String) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().background(tone.edge, shape).padding(bottom = 5.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(tone.top, tone.bottom)))
                .drawBehind { decorate(tone) }.border(2.dp, tone.border, shape).padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Art(pic, 104.dp)
            OutlinedTitle(title, tone)
            Text(sub, color = tone.fg, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** 色つきの小さな札 */
@Composable internal fun Tag(text: String, tone: Tone) = Text(
    text, Modifier.background(tone.bottom, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
    color = tone.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold,
)

// ---- 和風の飾り ----

private val Sakura = Color(0xFFF0A3B8)

/** 枠の中の青海波・雲・桜の花びら */
private fun DrawScope.decorate(tone: Tone) {
    val c = tone.border.copy(alpha = 0.55f)
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    waves(Offset(0f, h), 84 * u, tone)
    waves(Offset(w, h), 66 * u, tone)
    cloud(Offset(w - 58 * u, 16 * u), u, c)
    cloud(Offset(-10 * u, 22 * u), u, c)
    petal(Offset(w * 0.17f, h * 0.30f), 8 * u, 35f, Sakura)
    petal(Offset(w * 0.84f, h * 0.40f), 7 * u, -50f, Sakura)
    petal(Offset(w * 0.10f, h * 0.50f), 5 * u, 110f, Sakura.copy(alpha = 0.7f))
    petal(Offset(w * 0.92f, h * 0.55f), 5 * u, 20f, Sakura.copy(alpha = 0.7f))
    petal(Offset(w * 0.27f, h * 0.12f), 5 * u, -20f, Sakura.copy(alpha = 0.7f))
}

/** 角を中心にした円の中だけに、青海波をかく */
private fun DrawScope.waves(corner: Offset, radius: Float, tone: Tone) =
    clipPath(Path().apply { addOval(Rect(corner, radius)) }) {
        val r = 13.dp.toPx()
        val line = Stroke(1.dp.toPx())
        var y = corner.y - radius - radius % (r / 2)
        var odd = false
        while (y < corner.y + r) {
            var x = corner.x - radius - r + if (odd) r else 0f
            while (x < corner.x + radius + r) {
                // 下の段が上の段をかくすように、上から順にぬりつぶしてから線をかく
                drawCircle(tone.bottom, r, Offset(x, y))
                for (k in 1..3) drawCircle(tone.border.copy(alpha = 0.7f), r * k / 3, Offset(x, y), style = line)
                x += r * 2
            }
            y += r / 2
            odd = !odd
        }
    }

private fun DrawScope.cloud(at: Offset, u: Float, color: Color) {
    for ((x, y, w) in listOf(Triple(12f, 0f, 34f), Triple(0f, 9f, 44f), Triple(22f, 18f, 30f)))
        drawLine(color, Offset(at.x + x * u, at.y + y * u), Offset(at.x + (x + w) * u, at.y + y * u), 5 * u, StrokeCap.Round)
}

private fun DrawScope.petal(at: Offset, r: Float, angle: Float, color: Color) = rotate(angle, at) {
    drawPath(Path().apply {
        moveTo(at.x, at.y + r)
        cubicTo(at.x - r, at.y + r * 0.2f, at.x - r * 0.8f, at.y - r * 0.8f, at.x - r * 0.22f, at.y - r)
        lineTo(at.x, at.y - r * 0.68f)
        lineTo(at.x + r * 0.22f, at.y - r)
        cubicTo(at.x + r * 0.8f, at.y - r * 0.8f, at.x + r, at.y + r * 0.2f, at.x, at.y + r)
        close()
    }, color)
}

/** ボタンの横につける花びら */
@Composable internal fun Petals() = Spacer(
    Modifier.size(28.dp).drawBehind {
        val pink = Color(0xFFFFCBD8)
        petal(Offset(size.width * 0.32f, size.height * 0.36f), size.width * 0.27f, 30f, pink)
        petal(Offset(size.width * 0.78f, size.height * 0.62f), size.width * 0.2f, -35f, pink)
        petal(Offset(size.width * 0.36f, size.height * 0.86f), size.width * 0.13f, 80f, pink)
    }
)
