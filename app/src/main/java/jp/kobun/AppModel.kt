package jp.kobun

import android.app.Application
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate
import kotlin.random.Random

enum class Screen { HOME, QUIZ, RESULT, PRACTICE, RECORD, WEAK, NOTEBOOK, READING, SETTINGS }

data class Settings(
    val count: Int = 20,
    val percent: Int = 80,
    val dir: Dir = Dir.MIX,
    /** 1問の制限時間（秒）。0=なし */
    val limit: Int = 0,
    val sound: Boolean = true,
    /** 今日のテストの最後に、読解を1組入れる */
    val reading: Boolean = true,
)

data class Quiz(
    val kind: String,
    val date: String,
    val questions: List<Question>,
    val index: Int = 0,
    val correct: Int = 0,
    val missed: List<Item> = emptyList(),
    /** 答えた選択肢。null=未回答、-1=わからない、-2=時間切れ */
    val chosen: Int? = null,
    /** 時間切れになる時刻（elapsedRealtime）。0=制限なし */
    val deadline: Long = 0,
) {
    val isDaily get() = kind == Session.DAILY
    val current get() = questions[index]
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    val all = app.assets.open("tango.txt").bufferedReader().use { Logic.parse(it.readText()) }
        .let { words -> app.assets.open("bunmyaku.txt").bufferedReader().use { Logic.addUsages(words, it.readText()) } }

    val readings = app.assets.open("dokkai.txt").bufferedReader().use { Logic.parseReadings(it.readText()) }

    /** しぼり込み用。空文字は「すべて」 */
    val posList = listOf("" to "すべて") + all.map { it.pos }.distinct().map { it to it }

    private val sounds = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val soundIds = listOf(R.raw.correct, R.raw.wrong, R.raw.passed, R.raw.failed).associateWith { sounds.load(app, it, 1) }
    private fun play(res: Int) { if (settings.sound) sounds.play(soundIds.getValue(res), 1f, 1f, 1, 0, 1f) }

    var stars by mutableStateOf(store.get("stars")?.split("\n")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()); private set
    fun toggleStar(e: Entry) {
        stars = if (e.id in stars) stars - e.id else stars + e.id
        store.set("stars", stars.joinToString("\n"))
    }

    var screen by mutableStateOf(Screen.HOME)
    var today by mutableStateOf(LocalDate.now()); private set
    var stats by mutableStateOf(store.stats()); private set
    var sessions by mutableStateOf(store.sessions()); private set
    var settings by mutableStateOf(loadSettings()); private set
    var quiz by mutableStateOf<Quiz?>(null); private set

    val passedDates get() = sessions.filter { it.isDaily && it.passed }.map { it.date }.toSet()
    val passedToday get() = today.toString() in passedDates
    val weakItems: List<Item> get() = (all + readings.flatMap { it.questions }).filter { stats[it.id]?.weak == true }.sortedByDescending { stats[it.id]!!.wrong }
    val wordsLearned get() = all.count { stats[it.id]?.learned == true }
    private val readingCount get() = if (settings.reading) READING_SIZE else 0
    val dailyCount get() = minOf(settings.count - readingCount, all.size) + readingCount

    /** 連続合格日数。今日まだ合格していなくても、昨日までの連続は残す */
    val streak: Int get() {
        val p = passedDates
        var d = if (passedToday) today else today.minusDays(1)
        var n = 0
        while (d.toString() in p) { n++; d = d.minusDays(1) }
        return n
    }

    fun refreshDate() { today = LocalDate.now() }

    fun startDaily() {
        refreshDate()
        val avoid = store.get("last_daily")?.split("\n")?.toSet() ?: emptySet()
        val words = Logic.daily(all, stats, settings.count - readingCount, avoid, Random)
        val items = words + if (settings.reading) Logic.nextSet(readings, stats, avoid).questions else emptyList()
        store.set("last_daily", items.joinToString("\n") { it.id })
        start(Session.DAILY, items, settings.dir)
    }

    fun start(kind: String, items: List<Item>, dir: Dir, mode: Mode = Mode.AUTO) {
        if (items.isEmpty()) return
        val questions = items.map { if (it is Entry) Logic.question(it, all, dir, Random, stats[it.id] ?: Stat(), mode) else Logic.question(it as Reading, Random) }
        quiz = Quiz(kind, LocalDate.now().toString(), questions, deadline = newDeadline(items[0]))
        screen = Screen.QUIZ
    }

    /** 読解は本文を読む時間がいるので、制限時間を長くする */
    private fun newDeadline(e: Item) = if (settings.limit == 0) 0L
        else SystemClock.elapsedRealtime() + (if (e is Reading) maxOf(settings.limit, READING_LIMIT) else settings.limit) * 1000L

    fun answer(i: Int) {
        val q = quiz ?: return
        if (q.chosen != null) return
        val e = q.current.item
        val ok = i == q.current.answer
        val s = (stats[e.id] ?: Stat()).answered(ok, System.currentTimeMillis())
        play(if (ok) R.raw.correct else R.raw.wrong)
        store.saveStat(e.id, s)
        stats = stats + (e.id to s)
        quiz = q.copy(chosen = i, correct = q.correct + if (ok) 1 else 0, missed = if (ok) q.missed else q.missed + e)
    }

    fun next() {
        val q = quiz ?: return
        if (q.chosen == null) return
        if (q.index + 1 < q.questions.size) {
            quiz = q.copy(index = q.index + 1, chosen = null, deadline = newDeadline(q.questions[q.index + 1].item))
            return
        }
        val s = Session(q.date, q.kind, q.correct, q.questions.size, passed(q))
        store.addSession(s)
        if (q.isDaily) play(if (s.passed) R.raw.passed else R.raw.failed)
        sessions = listOf(s) + sessions
        refreshDate()
        screen = Screen.RESULT
    }

    fun passed(q: Quiz) = q.correct >= Logic.passLine(q.questions.size, settings.percent)

    fun home() { quiz = null; refreshDate(); screen = Screen.HOME }

    fun update(s: Settings) {
        settings = s
        store.set("count", s.count.toString()); store.set("percent", s.percent.toString())
        store.set("dir", s.dir.name)
        store.set("limit", s.limit.toString()); store.set("sound", s.sound.toString())
        store.set("reading", s.reading.toString())
    }

    private fun loadSettings() = Settings().let { d ->
        Settings(
            store.get("count")?.toInt() ?: d.count,
            store.get("percent")?.toInt() ?: d.percent,
            store.get("dir")?.let(Dir::valueOf) ?: d.dir,
            store.get("limit")?.toInt() ?: d.limit,
            store.get("sound")?.toBoolean() ?: d.sound,
            store.get("reading")?.toBoolean() ?: d.reading,
        )
    }

    companion object {
        /** 読解1組の問題数 */
        const val READING_SIZE = 3
        /** 読解の制限時間の下限（秒） */
        const val READING_LIMIT = 90
    }

    override fun onCleared() { store.close(); sounds.release() }
}
