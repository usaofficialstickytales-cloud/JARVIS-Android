package com.jarvis.assistant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class BookPage(val id: Long, val title: String, val body: String, val createdAt: Long)

class BookLibrary(context: Context) : SQLiteOpenHelper(context, "jarvis_knowledge.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE pages (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE VIRTUAL TABLE pages_fts USING fts4(title, body, content='pages')")
        db.execSQL("""
            CREATE TRIGGER pages_ai AFTER INSERT ON pages BEGIN
              INSERT INTO pages_fts(docid, title, body) VALUES (new.id, new.title, new.body);
            END
        """.trimIndent())
        db.execSQL("""
            CREATE TRIGGER pages_ad AFTER DELETE ON pages BEGIN
              INSERT INTO pages_fts(pages_fts, docid, title, body) VALUES('delete', old.id, old.title, old.body);
            END
        """.trimIndent())
        db.execSQL("""
            CREATE TRIGGER pages_au AFTER UPDATE ON pages BEGIN
              INSERT INTO pages_fts(pages_fts, docid, title, body) VALUES('delete', old.id, old.title, old.body);
              INSERT INTO pages_fts(docid, title, body) VALUES (new.id, new.title, new.body);
            END
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun savePage(title: String, body: String): Long {
        val values = ContentValues().apply {
            put("title", title.ifBlank { "Book page" })
            put("body", body)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insert("pages", null, values)
    }

    fun search(query: String, limit: Int = 20): List<BookPage> {
        val db = readableDatabase
        val rows = mutableListOf<BookPage>()
        val safe = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .joinToString(" ") { it.replace(Regex("[^\\p{L}\\p{N}_-]"), "") + "*" }
        val cursor = if (safe.isBlank()) {
            db.rawQuery("SELECT id,title,body,created_at FROM pages ORDER BY id DESC LIMIT ?", arrayOf(limit.toString()))
        } else {
            try {
                db.rawQuery("SELECT p.id,p.title,p.body,p.created_at FROM pages p JOIN pages_fts f ON p.id=f.docid WHERE pages_fts MATCH ? ORDER BY p.id DESC LIMIT ?", arrayOf(safe, limit.toString()))
            } catch (_: Exception) {
                db.rawQuery("SELECT id,title,body,created_at FROM pages WHERE body LIKE ? OR title LIKE ? ORDER BY id DESC LIMIT ?", arrayOf("%$query%", "%$query%", limit.toString()))
            }
        }
        cursor.use {
            while (it.moveToNext()) rows.add(BookPage(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3)))
        }
        return rows
    }

    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM pages", null).use { return if (it.moveToFirst()) it.getInt(0) else 0 }
    }
}
