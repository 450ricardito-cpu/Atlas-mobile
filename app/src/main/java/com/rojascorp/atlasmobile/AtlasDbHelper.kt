package com.rojascorp.atlasmobile

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class WaMessageRecord(
    val id: Long,
    val groupName: String,
    val sender: String,
    val text: String,
    val timestampMs: Long
)

data class MediaFileRecord(
    val id: Long,
    val fileName: String,
    val filePath: String,
    val mediaType: String,
    val groupHint: String,
    val modifiedMs: Long,
    val sizeBytes: Long,
    val backedUp: Boolean
)

class AtlasDbHelper(context: Context) : SQLiteOpenHelper(context, "atlas_mobile.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wa_messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_name TEXT NOT NULL,
                sender TEXT NOT NULL,
                message_text TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS media_index (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                file_name TEXT NOT NULL,
                file_path TEXT UNIQUE NOT NULL,
                media_type TEXT NOT NULL,
                group_hint TEXT DEFAULT '',
                modified_ms INTEGER NOT NULL,
                size_bytes INTEGER NOT NULL,
                backed_up INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insertWaMessage(groupName: String, sender: String, text: String, ts: Long) {
        val cv = ContentValues().apply {
            put("group_name", groupName)
            put("sender", sender)
            put("message_text", text)
            put("timestamp_ms", ts)
        }
        writableDatabase.insert("wa_messages", null, cv)
    }

    fun upsertMediaFile(name: String, path: String, type: String, groupHint: String, modMs: Long, size: Long) {
        val cv = ContentValues().apply {
            put("file_name", name)
            put("file_path", path)
            put("media_type", type)
            put("group_hint", groupHint)
            put("modified_ms", modMs)
            put("size_bytes", size)
        }
        writableDatabase.insertWithOnConflict("media_index", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun markBackedUp(path: String) {
        val cv = ContentValues().apply { put("backed_up", 1) }
        writableDatabase.update("media_index", cv, "file_path = ?", arrayOf(path))
    }

    fun searchFiles(keyword: String = "", groupHint: String = "", startMs: Long = 0L, endMs: Long = Long.MAX_VALUE): List<MediaFileRecord> {
        val out = mutableListOf<MediaFileRecord>()
        val kw = "%${keyword.trim()}%"
        val grp = "%${groupHint.trim()}%"
        val cur = readableDatabase.rawQuery(
            """
            SELECT id, file_name, file_path, media_type, group_hint, modified_ms, size_bytes, backed_up
            FROM media_index
            WHERE (file_name LIKE ? OR file_path LIKE ?)
              AND (group_hint LIKE ? OR ? = '%%')
              AND modified_ms BETWEEN ? AND ?
            ORDER BY modified_ms DESC
            LIMIT 40
            """.trimIndent(),
            arrayOf(kw, kw, grp, grp, startMs.toString(), endMs.toString())
        )
        cur.use {
            while (it.moveToNext()) {
                out.add(
                    MediaFileRecord(
                        id = it.getLong(0),
                        fileName = it.getString(1),
                        filePath = it.getString(2),
                        mediaType = it.getString(3),
                        groupHint = it.getString(4),
                        modifiedMs = it.getLong(5),
                        sizeBytes = it.getLong(6),
                        backedUp = it.getInt(7) == 1
                    )
                )
            }
        }
        return out
    }

    fun getMessagesOlderThan(cutoffMs: Long): List<WaMessageRecord> {
        val out = mutableListOf<WaMessageRecord>()
        val cur = readableDatabase.rawQuery(
            "SELECT id, group_name, sender, message_text, timestamp_ms FROM wa_messages WHERE timestamp_ms < ?",
            arrayOf(cutoffMs.toString())
        )
        cur.use {
            while (it.moveToNext()) {
                out.add(WaMessageRecord(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getLong(4)))
            }
        }
        return out
    }

    fun deleteMessagesOlderThan(cutoffMs: Long): Int {
        return writableDatabase.delete("wa_messages", "timestamp_ms < ?", arrayOf(cutoffMs.toString()))
    }

    fun countStats(): Pair<Int, Int> {
        val msgCount = readableDatabase.rawQuery("SELECT COUNT(*) FROM wa_messages", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        val mediaCount = readableDatabase.rawQuery("SELECT COUNT(*) FROM media_index", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        return Pair(msgCount, mediaCount)
    }
}
