package jp.kobun

import kotlin.random.Random

/** 成績をつける問題のもと。id は成績の目印 */
sealed interface Item { val id: String }

/** 読解の1組。本文が空なら「読み方のコツ」 */
class ReadSet(val id: String, val title: String, val source: String, val text: String, val notes: String, val translation: String) {
    var questions: List<Reading> = emptyList(); internal set
}

/** 読解の1問 */
class Reading(override val id: String, val set: ReadSet, val prompt: String, val answer: String, val wrong: List<String>, val point: String) : Item

/** 文の中での使い方（文脈の問題）。sentence の〔 〕の中が問われる所 */
class Usage(val sentence: String, val source: String, val answer: String, val wrong: List<String>, val point: String, val translation: String)

/** 古文単語1語。id は成績の目印なので、問題文を直しても変えない */
data class Entry(
    override val id: String,
    val word: String,
    val kanji: String,
    /** 同じ読みの別の語があるので、問題にも漢字を出す */
    val showKanji: Boolean,
    val pos: String,
    val meaning: String,
    /** 今の意味など、まぎらわしい誤答 */
    val traps: List<String>,
    /** 似た語の組。1つでも同じなら、一緒に選択肢に並べない */
    val near: Set<String>,
    val point: String,
    val example: String,
    val source: String,
    val translation: String,
    /** ＋、－、＋－（前後で決まる）、空（なし） */
    val tone: String,
    /** いくつもの意味のもとになるイメージ。空=なし */
    val core: String,
    /** 文脈の問題。上から順番に出す */
    val usages: List<Usage> = emptyList(),
    /** 使い方で意味が大きく変わる敬語。語だけで意味を聞かず、いつも文の中で聞く */
    val contextOnly: Boolean = false,
) : Item {
    val meanings = meaning.split("、").toSet()
    val prompt get() = if (showKanji) "$word【$kanji】" else word
    val heading get() = if (kanji.isEmpty()) word else "$word【$kanji】"

    /** 同じ問題の選択肢に並べると、答えが2つに見えるおそれがある語 */
    fun clashes(o: Entry) = word == o.word || near.any { it in o.near } || meanings.any { it in o.meanings }
}

data class Stat(val correct: Int = 0, val wrong: Int = 0, val streak: Int = 0, val weak: Boolean = false, val lastSeen: Long = 0) {
    val learned get() = streak >= GRADUATE
    fun answered(ok: Boolean, now: Long): Stat {
        val s = if (ok) streak + 1 else 0
        return Stat(
            correct + if (ok) 1 else 0,
            wrong + if (ok) 0 else 1,
            s,
            if (ok) weak && s < GRADUATE else true,
            now,
        )
    }
    companion object { const val GRADUATE = 3 }
}

/** 出し方。AUTO は、語の意味に正解した語から文脈の問題に進む */
enum class Mode(val label: String) { AUTO("おまかせ（基礎→文脈）"), BASIC("基礎（語の意味）"), CONTEXT("文脈（文の中の意味）") }

enum class Dir(val label: String) { K2G("古語→意味"), G2K("意味→古語"), MIX("両方") }

data class Question(val item: Item, val label: String, val prompt: String, val choices: List<String>, val answer: Int, val usage: Usage? = null) {
    /** 古語1語を大きく見せる問題 */
    val big get() = item is Entry && prompt == item.prompt
}

object Logic {
    fun parse(text: String): List<Entry> = text.lines()
        .map { it.trim().removePrefix("\uFEFF") }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { line ->
            val p = line.split("|")
            require(p.size == 13) { "項目の数が違う: $line" }
            Entry(
                p[0], p[1], p[2].removePrefix("*"), p[2].startsWith("*"), p[3], p[4],
                p[5].split("；").filter { it.isNotEmpty() }, p[6].split(" ").filter { it.isNotEmpty() }.toSet(),
                p[7], p[8], p[9], p[10], p[11], p[12],
            )
        }

    /** 単語に、文脈の問題をつける */
    fun addUsages(all: List<Entry>, text: String): List<Entry> {
        val uses = text.lines().map { it.trim().removePrefix("\uFEFF") }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
            val p = line.split("|")
            require(p.size == 7) { "項目の数が違う: $line" }
            p[0] to Usage(p[1], p[2], p[3], p[4].split("｜"), p[5], p[6])
        }.groupBy({ it.first }, { it.second })
        require(all.flatMap { listOf(it.id, "*" + it.id) }.containsAll(uses.keys)) { "単語にない番号がある" }
        return all.map { it.copy(usages = uses[it.id] ?: uses["*" + it.id] ?: emptyList(), contextOnly = "*" + it.id in uses) }
    }

    fun parseReadings(text: String): List<ReadSet> = text.replace("\r\n", "\n").removePrefix("\uFEFF")
        .lines().filter { !it.startsWith("#") }.joinToString("\n").split("\n@", "@").filter { it.isNotBlank() }
        .map { block ->
            val lines = block.trim().lines()
            val (id, title, source) = lines[0].split("|")
            val body = lines.drop(1).map { it.take(1) to it.drop(1).trim() }
            fun one(k: String) = body.firstOrNull { it.first == k }?.second ?: ""
            fun each(k: String) = body.filter { it.first == k }.map { it.second }
            val a = each("正"); val w = each("誤"); val p = each("解")
            ReadSet(id, title, source, one("本"), one("注"), one("訳")).apply {
                questions = each("問").mapIndexed { i, q -> Reading("$id-${i + 1}", this, q, a[i], w[i].split("｜"), p[i]) }
            }
        }

    fun question(r: Reading, rnd: Random): Question {
        val choices = (r.wrong + r.answer).shuffled(rnd)
        return Question(r, if (r.set.text.isEmpty()) "読み方のコツ" else "読解", r.prompt, choices, choices.indexOf(r.answer))
    }

    /** 今日のテストに入れる組。まだの組を並び順に、なければ苦手の多い組、古い組の順に選ぶ。avoid は直前の問題 */
    fun nextSet(sets: List<ReadSet>, stats: Map<String, Stat>, avoid: Set<String>): ReadSet {
        val ok = sets.filter { s -> s.questions.none { it.id in avoid } }.ifEmpty { sets }
        return ok.firstOrNull { s -> s.questions.any { it.id !in stats } }
            ?: ok.sortedWith(compareByDescending<ReadSet> { s -> s.questions.count { stats[it.id]!!.weak } }
                .thenBy { s -> s.questions.minOf { stats[it.id]!!.lastSeen } }).first()
    }

    /** 単語はまぜて先に、読解は同じ本文の問題が続くように後に並べる */
    fun arrange(items: List<Item>, rnd: Random): List<Item> =
        items.filterIsInstance<Entry>().shuffled(rnd) + items.filterIsInstance<Reading>().sortedBy { it.id }

    fun passLine(total: Int, percent: Int) = (total * percent + 99) / 100

    /** 選択肢をそろえるための品詞の仲間（副詞と呼応の副詞など）。連語は数が少ないので動詞と並べる */
    fun family(pos: String) = if (pos == "連語") "動詞" else pos.takeLast(2)

    /** その出し方で出せる語 */
    fun pool(all: List<Entry>, mode: Mode) = when (mode) {
        Mode.AUTO -> all
        Mode.BASIC -> all.filter { !it.contextOnly }
        Mode.CONTEXT -> all.filter { it.usages.isNotEmpty() }
    }

    /** 文脈の問題を出すか。おまかせでは、前回正解した語だけを文脈に進める */
    private fun inContext(e: Entry, stat: Stat, mode: Mode) =
        e.usages.isNotEmpty() && (e.contextOnly || mode == Mode.CONTEXT || mode == Mode.AUTO && stat.streak > 0)

    fun question(e: Entry, all: List<Entry>, dir: Dir, rnd: Random, stat: Stat = Stat(), mode: Mode = Mode.AUTO): Question {
        if (inContext(e, stat, mode)) {
            // 答えるたびに、別の使い方を出す
            val u = e.usages[(stat.correct + stat.wrong) % e.usages.size]
            val choices = (u.wrong + u.answer).shuffled(rnd)
            return Question(e, "線の所の意味はどれ？", u.sentence, choices, choices.indexOf(u.answer), u)
        }
        val toMeaning = when (dir) { Dir.K2G -> true; Dir.G2K -> false; Dir.MIX -> rnd.nextBoolean() }
        val traps = if (toMeaning) e.traps else emptyList()
        // 同じ品詞、同じ種類の品詞（副詞と呼応の副詞）、そのほかの順に選ぶ
        val order = all.shuffled(rnd).sortedBy { if (it.pos == e.pos) 0 else if (family(it.pos) == family(e.pos)) 1 else 2 }
        val picks = mutableListOf<Entry>()
        for (c in order) {
            if (picks.size == 5 - traps.size) break
            if (!c.clashes(e) && picks.none(c::clashes)) picks += c
        }
        fun label(x: Entry) = if (toMeaning) x.meaning else x.prompt
        val choices = (picks.map(::label) + traps + label(e)).shuffled(rnd)
        return Question(e, if (toMeaning) "意味はどれ？（${e.pos}）" else "この意味の古語はどれ？", if (toMeaning) e.prompt else e.meaning, choices, choices.indexOf(label(e)))
    }

    /** 今日のテスト: 苦手3割・復習4割・新出3割。足りない分はほかから補う。avoid は直前のテストの語 */
    fun daily(pool: List<Entry>, stats: Map<String, Stat>, n: Int, avoid: Set<String>, rnd: Random): List<Entry> {
        val (old, fresh) = pool.shuffled(rnd).partition { it.id in avoid }
        fun st(e: Entry) = stats[e.id]
        val weak = fresh.filter { st(it)?.weak == true }.sortedBy { st(it)!!.lastSeen }
        val review = fresh.filter { st(it)?.weak == false }.sortedBy { st(it)!!.lastSeen }
        val new = fresh.filter { st(it) == null }
        val nWeak = n * 3 / 10
        val nReview = n * 4 / 10
        val first = weak.take(nWeak) + review.take(nReview) + new.take(n - nWeak - nReview)
        return (first + new + review + weak + old).distinct().take(n).shuffled(rnd)
    }
}
