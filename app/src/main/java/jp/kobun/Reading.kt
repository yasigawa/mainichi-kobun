package jp.kobun

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 読解の組を選ぶ画面 */
@Composable fun ReadingScreen(m: AppModel) = Page("読解", Pic.READING, m::home) {
    Note("全部を訳そうとせず、「だれが・どうした・気持ちは＋か－か」をつかむ練習です。上から順に進むのがおすすめ。")
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(m.readings, key = { it.id }) { r ->
            val ok = r.questions.count { (m.stats[it.id]?.streak ?: 0) > 0 }
            val tried = r.questions.any { it.id in m.stats }
            Panel(Modifier.clip(RoundedCornerShape(16.dp)).clickable { m.start("読解", r.questions, m.settings.dir) }) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Murasaki)
                        Note(r.source.ifEmpty { "読み方のコツ" })
                    }
                    if (!tried) Note("まだ") else if (ok == r.questions.size) Tag("○ 全問正解", Good) else Tag("$ok / ${r.questions.size}", Bad)
                }
            }
        }
    }
}

/** 本文と注 */
@Composable internal fun Passage(r: ReadSet, translation: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    if (r.text.isNotEmpty()) Column(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.9f), shape).border(1.5.dp, Cream.border, shape).padding(14.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(r.text, fontSize = 18.sp, lineHeight = 29.sp)
        Text("― ${r.source}", color = color, fontSize = 14.sp)
        if (r.notes.isNotEmpty()) Text("注 ${r.notes}", color = color, fontSize = 14.sp, lineHeight = 21.sp)
        if (translation) Text("訳 ${r.translation}", color = color, fontSize = 14.sp, lineHeight = 21.sp)
    }
}
