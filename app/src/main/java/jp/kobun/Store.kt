package jp.kobun

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Session(val date: String, val kind: String, val correct: Int, val total: Int, val passed: Boolean) {
    val isDaily get() = kind == DAILY
    companion object { const val DAILY = "今日のテスト" }
}

class Store(ctx: Context) : SQLiteOpenHelper(ctx, "kobun.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE stat(id TEXT PRIMARY KEY, correct INT, wrong INT, streak INT, weak INT, last_seen INT)")
        db.execSQL("CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, kind TEXT, correct INT, total INT, passed INT)")
        db.execSQL("CREATE TABLE kv(k TEXT PRIMARY KEY, v TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    fun stats(): Map<String, Stat> = buildMap {
        readableDatabase.rawQuery("SELECT id,correct,wrong,streak,weak,last_seen FROM stat", null).use {
            while (it.moveToNext())
                put(it.getString(0), Stat(it.getInt(1), it.getInt(2), it.getInt(3), it.getInt(4) == 1, it.getLong(5)))
        }
    }

    fun saveStat(id: String, s: Stat) {
        writableDatabase.replaceOrThrow("stat", null, ContentValues().apply {
            put("id", id); put("correct", s.correct); put("wrong", s.wrong)
            put("streak", s.streak); put("weak", if (s.weak) 1 else 0); put("last_seen", s.lastSeen)
        })
    }

    /** 新しい順 */
    fun sessions(): List<Session> = buildList {
        readableDatabase.rawQuery("SELECT date,kind,correct,total,passed FROM session ORDER BY id DESC", null).use {
            while (it.moveToNext())
                add(Session(it.getString(0), it.getString(1), it.getInt(2), it.getInt(3), it.getInt(4) == 1))
        }
    }

    fun addSession(s: Session) {
        writableDatabase.insertOrThrow("session", null, ContentValues().apply {
            put("date", s.date); put("kind", s.kind); put("correct", s.correct)
            put("total", s.total); put("passed", if (s.passed) 1 else 0)
        })
    }

    fun get(k: String): String? =
        readableDatabase.rawQuery("SELECT v FROM kv WHERE k=?", arrayOf(k)).use { if (it.moveToFirst()) it.getString(0) else null }

    fun set(k: String, v: String) {
        writableDatabase.replaceOrThrow("kv", null, ContentValues().apply { put("k", k); put("v", v) })
    }
}
