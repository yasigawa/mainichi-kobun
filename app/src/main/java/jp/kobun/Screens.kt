package jp.kobun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

@Composable internal fun Page(title: String, pic: Pic, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onBack, contentPadding = PaddingValues(end = 8.dp)) { Text("← 戻る", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Art(pic, 30.dp)
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Murasaki)
        }
        content()
    }
}

@Composable internal fun Note(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)

@Composable fun HomeScreen(m: AppModel) {
    val s = m.settings
    val line = Logic.passLine(m.dailyCount, s.percent)
    val triedToday = m.sessions.any { it.isDaily && it.date == m.today.toString() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Art(Pic.CALENDAR, 26.dp)
                Text("${m.today.monthValue}月${m.today.dayOfMonth}日", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Art(Pic.FLAME, 26.dp)
                Text("連続合格", fontSize = 16.sp)
                Tag("${m.streak}日", if (m.streak > 0) Good else Bad)
            }
        }
        when {
            m.passedToday -> Banner(Good, Pic.CHARA_PASS, "今日は合格", "この調子で続けよう")
            triedToday -> Banner(Bad, Pic.CHARA_FAIL, "今日は不合格", "合格めざしてもう一度")
            else -> Banner(Bad, Pic.CHARA_YET, "今日はまだ", "今日のテストに挑戦しよう")
        }
        Raised({ m.startDaily() }, Primary, Modifier.fillMaxWidth(), minHeight = 52.dp) {
            Art(Pic.TEST, 34.dp)
            Text(
                if (m.passedToday) "今日のテストをもう一度" else if (triedToday) "もう一度挑戦する" else "今日のテストを始める",
                Modifier.weight(1f, fill = false), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            if (!bigText) Petals()
        }
        Note("${m.dailyCount}問中${line}問正解で合格" + (if (s.limit > 0) "・1問${s.limit}秒" else "") +
            if (s.reading) "（最後の${AppModel.READING_SIZE}問は読解）" else "")
        val pill = RoundedCornerShape(50)
        Row(
            Modifier.background(Color.White.copy(alpha = 0.6f), pill).border(1.5.dp, Cream.border, pill).padding(horizontal = 12.dp, vertical = 4.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Art(Pic.LEARNED, 20.dp)
            Note("覚えた古文単語 ${m.wordsLearned} / ${m.all.size}語")
        }
        val menu = listOf(
            Triple("読解", Pic.READING, Screen.READING), Triple("単語帳", Pic.NOTEBOOK, Screen.NOTEBOOK),
            Triple("自由に練習", Pic.PRACTICE, Screen.PRACTICE), Triple("苦手（${m.weakItems.size}）", Pic.WEAK, Screen.WEAK),
            Triple("記録を見る", Pic.RECORD, Screen.RECORD), Triple("設定", Pic.SETTINGS, Screen.SETTINGS),
        )
        // 小さいスマホでも設定まで見えるように2列にする。文字を大きくしているときは、入りきらないので1列
        for (row in menu.chunked(if (bigText) 1 else 2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((text, pic, screen) in row) Raised(
                { m.screen = screen }, Cream, Modifier.weight(1f), arrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), sidePadding = 8.dp,
            ) {
                Art(pic, 28.dp)
                Text(text, Modifier.weight(1f, fill = false), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun QuizScreen(m: AppModel) {
    val quiz = m.quiz ?: return
    val q = quiz.current
    val done = quiz.chosen != null
    var left by remember(quiz.deadline) { mutableLongStateOf((quiz.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)) }
    if (quiz.deadline > 0 && !done) LaunchedEffect(quiz.deadline) {
        while (left > 0) {
            delay(100)
            left = (quiz.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        }
        m.answer(-2)
    }
    var confirm by remember { mutableStateOf(false) }
    BackHandler { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("やめますか？") },
        text = { Text("途中でやめると、この回の点数は記録されません。") },
        confirmButton = { TextButton({ m.home() }) { Text("やめる") } },
        dismissButton = { TextButton({ confirm = false }) { Text("続ける") } },
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("${quiz.index + 1} / ${quiz.questions.size}問", fontSize = 16.sp)
            Text("正解 ${quiz.correct}", fontSize = 16.sp)
            TextButton({ confirm = true }) { Text("やめる") }
        }
        LinearProgressIndicator({ (quiz.index + if (done) 1 else 0) / quiz.questions.size.toFloat() }, Modifier.fillMaxWidth().height(8.dp), Ebi, Color.White)
        if (quiz.deadline > 0) Row(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Art(Pic.TIMER, 26.dp)
            Text(
                "残り ${(left + 999) / 1000}秒", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = if (left <= 3000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        val reading = q.item as? Reading
        key(quiz.index) { Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Panel { Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Note(q.label + if (reading?.set?.text.isNullOrEmpty()) "" else "（選択肢は本文の下）")
                Text(underlined(q.prompt), fontSize = if (q.big) 32.sp else if (reading != null) 18.sp else 22.sp, lineHeight = if (q.big) 40.sp else 28.sp, fontWeight = FontWeight.Bold, color = Murasaki,
                    textAlign = if (reading != null || q.usage != null) TextAlign.Start else TextAlign.Center)
            } }
            if (reading != null) Passage(reading.set)
            // 答えたあと、正解の選択肢が解説の下に隠れたら、見える所まで動かす
            val answerView = remember { BringIntoViewRequester() }
            if (done) LaunchedEffect(Unit) { delay(50); answerView.bringIntoView() }
            q.choices.forEachIndexed { i, c ->
                val right = i == q.answer
                val picked = i == quiz.chosen
                val tone = if (!done) Cream else if (right) Good else if (picked) Bad else Cream
                Raised({ m.answer(i) }, tone, Modifier.fillMaxWidth().then(if (right) Modifier.bringIntoViewRequester(answerView) else Modifier), minHeight = 44.dp, arrangement = Arrangement.spacedBy(8.dp)) {
                    if (done && right) Art(Pic.CORRECT, 24.dp, "正解") else if (done && picked) Art(Pic.WRONG, 24.dp, "選んだ答え")
                    Text(c, Modifier.weight(1f), fontSize = if (reading != null) 16.sp else 18.sp, fontWeight = FontWeight.Medium)
                }
            }
        } }
        if (done) {
            val ok = quiz.chosen == q.answer
            val t = if (ok) Good else Bad
            val shape = RoundedCornerShape(14.dp)
            // 小さいスマホで選択肢が隠れすぎないように、画面の高さに合わせて低くする
            val max = minOf(260, LocalConfiguration.current.screenHeightDp * 36 / 100)
            Column(
                Modifier.fillMaxWidth().heightIn(max = max.dp).background(t.top, shape).border(1.5.dp, t.border, shape)
                    .verticalScroll(rememberScrollState()).padding(12.dp),
                Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Art(if (ok) Pic.CORRECT else Pic.WRONG, 28.dp)
                    Text(
                        (if (ok) "正解！ " else if (quiz.chosen == -2) "時間切れ " else "不正解 ") + (q.usage?.let { "答え: ${it.answer}" } ?: q.item.summary()),
                        color = t.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    )
                }
                val u = q.usage
                if (u == null) Explain(q.item, t.fg)
                else {
                    Text(u.point, color = t.fg, fontSize = 14.sp, lineHeight = 20.sp)
                    Core(q.item as Entry, t.fg)
                    Text("訳 ${u.translation}　― ${u.source}", color = t.fg, fontSize = 14.sp, lineHeight = 20.sp)
                    Text(q.item.summary(), color = t.fg, fontSize = 14.sp)
                }
            }
            Big(if (quiz.index + 1 == quiz.questions.size) "結果を見る" else "次へ") { m.next() }
        } else Sub("わからない") { m.answer(-1) }
    }
}

@Composable fun ResultScreen(m: AppModel) {
    val quiz = m.quiz ?: return
    val total = quiz.questions.size
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val score = "$total 問中 ${quiz.correct} 問正解"
                val line = Logic.passLine(total, m.settings.percent)
                if (!quiz.isDaily) Banner(Cream, Pic.CHARA_PRACTICE, "${quiz.correct} / $total", quiz.kind)
                else if (m.passed(quiz)) Banner(Good, Pic.CHARA_PASS, "合格", score)
                else Banner(Bad, Pic.CHARA_FAIL, "不合格", "$score（合格は${line}問）" + if (m.passedToday) "\n今日はもう合格しています" else "\nもう一度挑戦しよう")
            }
            item { Heading(if (quiz.missed.isEmpty()) "全問正解！" else "間違えた問題") }
            items(quiz.missed) { ItemRow(it, null) }
            val read = quiz.questions.mapNotNull { (it.item as? Reading)?.set }.distinct().filter { it.text.isNotEmpty() }
            if (read.isNotEmpty()) item { Heading("読解の本文と訳") }
            items(read) { Passage(it, translation = true) }
        }
        val again = quiz.isDaily && !m.passedToday
        if (again) Big("もう一度挑戦する", Pic.TEST) { m.startDaily() }
        if (quiz.missed.isNotEmpty()) {
            val f = { m.start("間違いの復習", Logic.arrange(quiz.missed, Random), m.settings.dir) }
            if (again) Sub("間違いだけ復習", Pic.RETRY, f) else Big("間違いだけ復習", Pic.RETRY, onClick = f)
        }
        Sub("ホームへ") { m.home() }
    }
}

/** 〔 〕の中に線を引く */
private fun underlined(s: String) = buildAnnotatedString {
    append(s.substringBefore("〔"))
    if ("〔" in s) {
        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(s.substringAfter("〔").substringBefore("〕")) }
        append(s.substringAfter("〕"))
    }
}

private fun Item.summary() = when (this) { is Entry -> "$heading ＝ $meaning"; is Reading -> "答え: $answer" }

/** いくつもの意味のもとになるイメージ */
@Composable private fun Core(e: Entry, color: Color) {
    if (e.core.isNotEmpty()) Text(
        "核: ${e.core}", Modifier.fillMaxWidth().background(color.copy(alpha = 0.09f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
        color = color, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
    )
}

/** 解説。単語なら例文もつける */
@Composable internal fun Explain(e: Item, color: Color) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    @Composable fun Line(text: String, bold: Boolean = false) =
        Text(text, color = color, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = if (bold) FontWeight.Bold else null)
    when (e) {
        is Reading -> Line(e.point)
        is Entry -> {
            if (e.tone.isNotEmpty()) Line("気持ち: " + when (e.tone) { "＋" -> "＋（よい感じ）"; "－" -> "－（よくない感じ）"; else -> "＋にも－にもなる（前後で決める）" }, bold = true)
            Core(e, color)
            Line(e.point)
            Line("例 ${e.example}　― ${e.source}")
            Line("訳 ${e.translation}")
        }
    }
}

@Composable internal fun ItemRow(e: Item, note: String?) = Panel(gap = 4.dp) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            if (e is Reading) Note(e.set.title)
            Text(if (e is Entry) e.heading else (e as Reading).prompt, fontSize = if (e is Entry) 20.sp else 16.sp, fontWeight = FontWeight.Bold, color = Murasaki)
            Text(if (e is Entry) e.meaning else (e as Reading).answer, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        if (note != null) Note(note)
    }
    Explain(e, MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onPick: (T) -> Unit) = Column {
    Text(title, fontWeight = FontWeight.Bold, color = Murasaki)
    val shape = RoundedCornerShape(12.dp)
    // 枠の中でも折り返しが少なくなるように、小さめに作る
    FlowRow(Modifier.padding(top = 4.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
        for ((v, label) in options) {
            val on = selected(v)
            Box(
                Modifier.heightIn(min = 40.dp).clip(shape).background(if (on) Ebi else Cream.top).border(1.dp, if (on) Ebi else Cream.edge, shape)
                    .selectable(on, role = Role.RadioButton) { onPick(v) }.padding(horizontal = 10.dp, vertical = 6.dp),
                Alignment.Center,
            ) { Text(label, color = if (on) Color.White else Murasaki, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

private const val TWO_STEPS = "意味が多い語は、語の意味に正解すると、次から文の中で聞きます"
internal val directions = Dir.entries.map { d -> d to d.label }
internal val counts = listOf(10, 20, 30, 50, 100).map { it to "${it}問" }

@Composable fun PracticeScreen(m: AppModel) = Page("自由に練習", Pic.PRACTICE, m::home) {
    var mode by remember { mutableStateOf(Mode.AUTO) }
    var dir by remember { mutableStateOf(Dir.K2G) }
    var pos by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(10) }
    val pool = Logic.pool(m.all, mode).filter { pos.isEmpty() || it.pos == pos }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Panel {
        Choice("出し方", Mode.entries.map { it to it.label }, { it == mode }) { mode = it }
        if (mode == Mode.AUTO) Note(TWO_STEPS)
        if (mode != Mode.CONTEXT) Choice("向き", directions, { it == dir }) { dir = it }
        Choice("品詞", m.posList, { it == pos }) { pos = it }
        Choice("問題数", counts, { it == count }) { count = it }
        }
        if (pool.size < count) Note("選んだ範囲には${pool.size}問しかないので、${pool.size}問出ます")
        Note("練習の結果は、今日の合否には関係しません")
    }
    Big("始める", Pic.PRACTICE, pool.isNotEmpty()) { m.start("練習", pool.shuffled().take(count), dir, mode) }
}

@Composable fun WeakScreen(m: AppModel) = Page("苦手な問題", Pic.WEAK, m::home) {
    val words = m.weakItems
    if (words.isEmpty()) Panel { Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Art(Pic.CHARA_EMPTY, 130.dp)
        Heading("苦手なものはありません")
        Note("間違えた問題がここに出ます。")
    } }
    else {
        Note("間違いが多い順。3回続けて正解すると消えます。")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(words) { ItemRow(it, "${m.stats[it.id]!!.wrong}回ミス") }
        }
        Big("苦手だけテスト", Pic.TEST) { m.start("苦手テスト", Logic.arrange(words.take(20), Random), m.settings.dir) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun RecordScreen(m: AppModel) = Page("記録", Pic.RECORD, m::home) {
    var month by remember { mutableStateOf(YearMonth.from(m.today)) }
    val passed = m.passedDates
    val studied = m.sessions.map { it.date }.toSet()
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Panel(gap = 6.dp) {
            Heading("覚えた数")
            // 項目の途中で改行しないようにする
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((pos, a) in m.all.groupBy { it.pos }) Text("$pos ${a.count { m.stats[it.id]?.learned == true }}/${a.size}")
                val read = m.readings.flatMap { it.questions }
                Text("読解 ${read.count { m.stats[it.id]?.learned == true }}/${read.size}")
            }
            Note("3回続けて正解したもの")
        } }
        item { Panel {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton({ month = month.minusMonths(1) }, contentPadding = PaddingValues(4.dp)) { Text("← 前の月") }
                Text("${month.year}年${month.monthValue}月", fontWeight = FontWeight.Bold)
                TextButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.from(m.today), contentPadding = PaddingValues(4.dp)) { Text("次の月 →") }
            }
            Calendar(month, passed, studied)
            Note("○ 合格した日　・ 学習した日")
        } }
        item { Heading("成績") }
        if (m.sessions.isEmpty()) item { Note("まだ記録がありません") }
        items(m.sessions.take(100)) { s ->
            val d = LocalDate.parse(s.date)
            Panel { FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("${d.monthValue}/${d.dayOfMonth}  ${s.kind}")
                Text("${s.correct} / ${s.total}" + if (s.isDaily) (if (s.passed) "  合格" else "  不合格") else "")
            } }
        }
    }
}

@Composable private fun Calendar(month: YearMonth, passed: Set<String>, studied: Set<String>) {
    val lead = month.atDay(1).dayOfWeek.value % 7
    val cells = List<Int?>(lead) { null } + (1..month.lengthOfMonth())
    Column {
        Row { for (w in "日月火水木金土") Text("$w", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp) }
        for (week in cells.chunked(7)) Row {
            for (i in 0 until 7) {
                val d = week.getOrNull(i)
                val key = d?.let { month.atDay(it).toString() }
                val ok = key in passed
                Column(
                    Modifier.weight(1f).padding(2.dp).background(if (ok) Good.bottom else Color.Transparent, RoundedCornerShape(8.dp)).padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val c = if (ok) Good.fg else MaterialTheme.colorScheme.onSurface
                    Text(d?.toString() ?: "", color = c, fontSize = 14.sp)
                    Text(if (ok) "○" else if (key in studied) "・" else "", color = c, fontSize = 12.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}

@Composable fun SettingsScreen(m: AppModel) = Page("設定", Pic.SETTINGS, m::home) {
    val s = m.settings
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Note("変えるとすぐ保存されます。")
        Panel {
        Heading("今日のテスト")
        Choice("問題数", counts, { it == s.count }) { m.update(s.copy(count = it)) }
        Choice("最後に読解を${AppModel.READING_SIZE}問入れる", listOf(true to "あり", false to "なし"), { it == s.reading }) { m.update(s.copy(reading = it)) }
        Choice("合格ライン", listOf(70, 80, 90, 100).map { it to "$it%" }, { it == s.percent }) { m.update(s.copy(percent = it)) }
        Choice("向き", directions, { it == s.dir }) { m.update(s.copy(dir = it)) }
        Text("${m.dailyCount}問中${Logic.passLine(m.dailyCount, s.percent)}問正解で合格", fontWeight = FontWeight.Bold)
        if (m.dailyCount < s.count) Note("選んだ範囲には${m.dailyCount}問しかありません")
        Note(TWO_STEPS)
        }
        Panel {
        Heading("すべてのテスト")
        Choice("1問の制限時間", listOf(0, 5, 10, 15, 20, 30, 60).map { it to if (it == 0) "なし" else "${it}秒" }, { it == s.limit }) { m.update(s.copy(limit = it)) }
        if (s.limit > 0) Note("読解は本文を読むので、1問${maxOf(s.limit, AppModel.READING_LIMIT)}秒になります")
        Choice("正解・不正解の音", listOf(true to "あり", false to "なし"), { it == s.sound }) { m.update(s.copy(sound = it)) }
        }
    }
}
