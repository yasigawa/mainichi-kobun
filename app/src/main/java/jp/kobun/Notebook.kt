package jp.kobun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class Show(val label: String) { ALL("すべて"), NEW("まだ"), WEAK("苦手"), LEARNED("覚えた"), STAR("★") }
private enum class Hide(val label: String) { NONE("隠さない"), MEANING("意味を隠す"), WORD("古語を隠す") }

@Composable fun NotebookScreen(m: AppModel) {
    var pos by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(Show.ALL) }
    var hide by remember { mutableStateOf(Hide.NONE) }
    var query by remember { mutableStateOf("") }
    var opened by remember(hide) { mutableStateOf(emptySet<String>()) }
    var cards by remember { mutableStateOf<List<Entry>?>(null) }

    val words = remember(pos, show, query, m.stats, m.stars) {
        val q = query.trim()
        // 検索中は品詞に関係なく全体から探す
        m.all.filter { e ->
            (if (q.isEmpty()) pos.isEmpty() || e.pos == pos
            else q in e.word || q in e.kanji || q in e.meaning) &&
                when (show) {
                    Show.ALL -> true
                    Show.NEW -> m.stats[e.id]?.learned != true
                    Show.WEAK -> m.stats[e.id]?.weak == true
                    Show.LEARNED -> m.stats[e.id]?.learned == true
                    Show.STAR -> e.id in m.stars
                }
        }
    }

    cards?.let { Cards(m, it, meaningFirst = hide == Hide.WORD) { cards = null }; return }

    Page("単語帳", Pic.NOTEBOOK, m::home) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Panel(gap = 4.dp) {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("さがす（古語・意味）") },
                    shape = RoundedCornerShape(12.dp),
                )
                if (query.isBlank()) {
                    Choice("品詞", m.posList, { it == pos }) { pos = it }
                }
                Choice("しぼりこみ", Show.entries.map { it to it.label }, { it == show }) { show = it }
                Choice("隠す（押すと見える）", Hide.entries.map { it to it.label }, { it == hide }) { hide = it }
                Note("${words.size}件")
            } }
            items(words, key = { it.id }) { e ->
                val open = hide == Hide.NONE || e.id in opened
                Panel(Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = hide != Hide.NONE) { opened = if (e.id in opened) opened - e.id else opened + e.id }, gap = 4.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (open || hide != Hide.WORD) e.heading else "・・・・・", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Murasaki)
                            Text(if (open || hide != Hide.MEANING) e.meaning else "・・・・・", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                        Star(m, e)
                    }
                    if (open) Explain(e, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (words.isEmpty()) Note("あてはまるものがありません")
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Big("めくる", Pic.CARDS) { cards = words } }
            Box(Modifier.weight(1f)) { Sub("${minOf(20, words.size)}問テスト", if (bigText) null else Pic.TEST) { m.start("単語帳テスト", words.shuffled().take(20), m.settings.dir) } }
        }
    }
}

@Composable private fun Star(m: AppModel, e: Entry) {
    val on = e.id in m.stars
    TextButton({ m.toggleStar(e) }, contentPadding = PaddingValues(0.dp)) {
        Text(if (on) "★" else "☆", fontSize = 26.sp, color = if (on) Color(0xFFD08A00) else Cream.edge, modifier = Modifier.semantics { contentDescription = if (on) "印を外す" else "印をつける" })
    }
}

/** 紙の単語カードのように、押すと裏返る */
@Composable private fun Cards(m: AppModel, start: List<Entry>, meaningFirst: Boolean, onClose: () -> Unit) = Page("カード", Pic.CARDS, onClose) {
    BackHandler(onBack = onClose)
    var list by remember { mutableStateOf(start) }
    var i by remember { mutableIntStateOf(0) }
    var back by remember(i, list) { mutableStateOf(false) }
    val e = list[i]
    val wordSide = back == meaningFirst
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("${i + 1} / ${list.size}", fontSize = 16.sp)
        TextButton({ list = list.shuffled(); i = 0 }) { Text("順番をまぜる") }
    }
    val card = RoundedCornerShape(20.dp)
    Column(
        Modifier.weight(1f).fillMaxWidth()
            .background(Cream.edge, card).padding(bottom = 5.dp)
            .background(Brush.verticalGradient(listOf(Color.White, Cream.bottom)), card).border(2.dp, Cream.border, card).clip(card)
            .clickable { back = !back }.verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Text(
            if (wordSide) e.heading else e.meaning, fontSize = if (wordSide) 34.sp else 28.sp, lineHeight = if (wordSide) 44.sp else 38.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Murasaki,
        )
        if (back) {
            Spacer(Modifier.height(16.dp))
            Explain(e, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        Note("押すと裏返る")
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        Star(m, e)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Sub("← 前") { if (i > 0) i-- } }
        Box(Modifier.weight(1f)) { Big(if (i + 1 < list.size) "次 →" else "終わる") { if (i + 1 < list.size) i++ else onClose() } }
    }
}
