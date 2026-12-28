package jp.kobun

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LogicTest {
    private val all = Logic.addUsages(Logic.parse(File("src/main/assets/tango.txt").readText()), File("src/main/assets/bunmyaku.txt").readText())

    private val sets = Logic.parseReadings(File("src/main/assets/dokkai.txt").readText())

    @Test fun readings() {
        assertEquals(18, sets.size)
        assertEquals(18, sets.map { it.id }.toSet().size)
        for (s in sets) {
            assertEquals(s.id, AppModel.READING_SIZE, s.questions.size)
            if (s.id.startsWith("r")) assertTrue(s.id, listOf(s.title, s.source, s.text, s.notes, s.translation).none { it.isBlank() })
            else assertTrue(s.id, s.text.isEmpty())
            for (r in s.questions) {
                val q = Logic.question(r, Random(1))
                assertEquals(r.id, 6, q.choices.toSet().size)
                assertEquals(r.id, r.answer, q.choices[q.answer])
                assertTrue(r.id, q.choices.none { it.isBlank() } && r.point.isNotBlank() && r.prompt.isNotBlank())
            }
        }
    }

    @Test fun readingOrder() {
        assertEquals("c01", Logic.nextSet(sets, emptyMap(), emptySet()).id)
        assertEquals("r01", Logic.nextSet(sets, emptyMap(), setOf("c01-1")).id)
        val done = sets.flatMap { it.questions }.associate { it.id to Stat(correct = 1, streak = 1, lastSeen = 5) }
        assertEquals("r02", Logic.nextSet(sets, done + ("r02-2" to Stat(wrong = 1, weak = true, lastSeen = 9)), emptySet()).id)
        assertEquals("r04", Logic.nextSet(sets, done + ("r04-1" to Stat(correct = 1, streak = 1, lastSeen = 1)), emptySet()).id)
        val mixed = Logic.arrange((sets[1].questions + sets[3].questions + all.take(5)).shuffled(Random(3)), Random(4))
        assertTrue(mixed.take(5).all { it is Entry })
        assertEquals(listOf("r01-1", "r01-2", "r01-3", "r02-1", "r02-2", "r02-3"), mixed.drop(5).map { it.id })
    }

    @Test fun data() {
        assertEquals(330, all.size)
        assertEquals("IDの重複", all.size, all.map { it.id }.toSet().size)
        assertEquals("見出し語の重複", all.size, all.map { it.word }.toSet().size)
        for (e in all) {
            assertTrue(e.id, Regex("k\\d{3}").matches(e.id))
            assertTrue(e.id, listOf(e.word, e.pos, e.meaning, e.point, e.example, e.source, e.translation).none { it.isBlank() })
            assertTrue("組がない ${e.id}", e.near.isNotEmpty())
            assertTrue(e.id, e.tone in setOf("", "＋", "－", "＋－"))
            assertTrue("漢字がない ${e.id}", !e.showKanji || e.kanji.isNotEmpty())
            assertTrue("誤答が正解と同じ ${e.id}", e.traps.none { it == e.meaning || it in e.meanings })
        }
        println(all.groupingBy { it.pos }.eachCount())
    }

    @Test fun sixChoicesWithOneAnswer() {
        val rnd = Random(1)
        repeat(100) {
            for (e in all) if (!e.contextOnly) for (dir in listOf(Dir.K2G, Dir.G2K)) {
                val q = Logic.question(e, all, dir, rnd)
                assertEquals(e.id, 6, q.choices.toSet().size)
                assertEquals(if (dir == Dir.K2G) e.meaning else e.prompt, q.choices[q.answer])
                if (dir == Dir.K2G) assertTrue(e.id, q.choices.containsAll(e.traps))
                // 似た意味の語が、選択肢の中に並ばない
                val shown = all.filter { (if (dir == Dir.K2G) it.meaning else it.prompt) in q.choices }
                for (a in shown) for (b in shown) assertTrue("${a.word} と ${b.word}", a === b || !a.clashes(b))
                // 品詞（副詞と呼応の副詞は同じ仲間）で答えがわからない
                assertTrue(e.id, shown.all { Logic.family(it.pos) == Logic.family(e.pos) })
            }
        }
    }

    @Test fun contextQuestions() {
        val words = all.filter { it.usages.isNotEmpty() }
        assertEquals(10, words.count { it.contextOnly })
        assertTrue("${words.size}語", words.size >= 50)
        for (e in words) {
            assertTrue("核がない ${e.word}", e.core.isNotBlank())
            for ((i, u) in e.usages.withIndex()) for (dir in Dir.entries) {
                val q = Logic.question(e, all, dir, Random(i), Stat(correct = i, wrong = e.usages.size, streak = 1))
                assertSame(e.id, u, q.usage)
                assertEquals(u.sentence, 6, q.choices.toSet().size)
                assertEquals(u.answer, q.choices[q.answer])
                assertTrue(u.sentence, Regex("[^〔〕]*〔[^〔〕]+〕[^〔〕]*").matches(u.sentence))
                assertTrue(u.sentence, listOf(u.source, u.answer, u.point, u.translation).none { it.isBlank() } && u.wrong.none { it.isBlank() })
            }
        }
    }

    @Test fun basicFirstThenContext() {
        fun w(s: String) = all.single { it.word == s }
        fun usage(s: String, st: Stat, mode: Mode) = Logic.question(w(s), all, Dir.K2G, Random(1), st, mode).usage
        val ok = Stat(correct = 1, streak = 1); val ng = Stat(correct = 1, wrong = 1, weak = true)
        // 多義語: はじめと、間違えた後は基礎。正解したら文脈
        assertNull(usage("おどろく", Stat(), Mode.AUTO))
        assertNotNull(usage("おどろく", ok, Mode.AUTO))
        assertNull(usage("おどろく", ng, Mode.AUTO))
        assertNull(usage("おどろく", ok, Mode.BASIC))
        assertNotNull(usage("おどろく", Stat(), Mode.CONTEXT))
        // 敬語: いつも文脈
        assertNotNull(usage("たてまつる", Stat(), Mode.AUTO))
        // 文脈の問題がない語は、いつも基礎
        assertNull(usage("つとめて", ok, Mode.AUTO))
        assertTrue(Logic.pool(all, Mode.BASIC).none { it.contextOnly })
        assertTrue(Logic.pool(all, Mode.CONTEXT).all { it.usages.isNotEmpty() })
        assertEquals(all, Logic.pool(all, Mode.AUTO))
    }

    @Test fun similarWordsNeverTogether() {
        fun w(s: String) = all.single { it.word == s }
        assertTrue(w("つとめて").clashes(w("あした")))
        assertTrue(w("うつくし").clashes(w("らうたし")))
        assertFalse(w("うつくし").clashes(w("つれなし")))
    }

    @Test fun answerPositionIsSpread() {
        val rnd = Random(9)
        val n = IntArray(6)
        repeat(20) { for (e in all) n[Logic.question(e, all, Dir.MIX, rnd).answer]++ }
        assertTrue(n.toList().toString(), n.all { it in 960..1240 })
    }

    @Test fun passLine() {
        assertEquals(16, Logic.passLine(20, 80))
        assertEquals(7, Logic.passLine(10, 70))
        assertEquals(27, Logic.passLine(30, 90))
        assertEquals(20, Logic.passLine(20, 100))
        assertEquals(80, Logic.passLine(100, 80))
    }

    @Test fun weakGraduatesAfterThreeInARow() {
        var s = Stat().answered(false, 1)
        assertTrue(s.weak)
        s = s.answered(true, 2).answered(true, 3)
        assertTrue(s.weak)
        s = s.answered(false, 4).answered(true, 5).answered(true, 6)
        assertTrue(s.weak)
        s = s.answered(true, 7)
        assertFalse(s.weak)
        assertTrue(s.learned)
        assertFalse(Stat().answered(true, 1).weak)
    }

    @Test fun dailyMix() {
        val st = all.take(30).associate { it.id to Stat(weak = true, wrong = 1) } +
            all.drop(30).take(30).associate { it.id to Stat(correct = 1, streak = 1) }
        val d = Logic.daily(all, st, 20, emptySet(), Random(2))
        assertEquals(20, d.toSet().size)
        assertEquals(6, d.count { st[it.id]?.weak == true })
        assertEquals(8, d.count { st[it.id]?.weak == false })
        assertEquals(6, d.count { st[it.id] == null })
        val retry = Logic.daily(all, st, 20, d.map { it.id }.toSet(), Random(3))
        assertTrue(retry.none { it in d })
    }

    @Test fun dailyFillsWhenShort() {
        assertEquals(100, Logic.daily(all, emptyMap(), 100, emptySet(), Random(4)).toSet().size)
        val few = all.take(22)
        assertEquals(20, Logic.daily(few, emptyMap(), 20, few.take(20).map { it.id }.toSet(), Random(5)).toSet().size)
    }
}
