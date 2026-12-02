package com.squirrel.ledger.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar
import java.util.Locale

class Db private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, 1) {

    companion object {
        private const val DB_NAME = "ledger.db"
        private const val TABLE = "txn"

        @Volatile
        private var instance: Db? = null

        fun get(context: Context): Db = instance ?: synchronized(this) {
            instance ?: Db(context).also { instance = it }
        }

        /** 例如 2026-12 */
        fun monthKey(cal: Calendar): String =
            String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)

        fun monthBounds(cal: Calendar): LongArray {
            val start = Calendar.getInstance().apply {
                set(Calendar.YEAR, cal.get(Calendar.YEAR))
                set(Calendar.MONTH, cal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = start.clone() as Calendar
            end.add(Calendar.MONTH, 1)
            return longArrayOf(start.timeInMillis, end.timeInMillis)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount INTEGER NOT NULL,
                type INTEGER NOT NULL,
                category TEXT NOT NULL DEFAULT '',
                merchant TEXT NOT NULL DEFAULT '',
                source TEXT NOT NULL DEFAULT '',
                note TEXT NOT NULL DEFAULT '',
                time INTEGER NOT NULL,
                status INTEGER NOT NULL DEFAULT 1,
                hash TEXT NOT NULL DEFAULT '',
                raw TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_time ON $TABLE(time)")
        db.execSQL("CREATE INDEX idx_status ON $TABLE(status)")
        db.execSQL("CREATE INDEX idx_hash ON $TABLE(hash)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun ContentValues.putTxn(t: Txn): ContentValues {
        put("amount", t.amount)
        put("type", t.type)
        put("category", t.category)
        put("merchant", t.merchant)
        put("source", t.source)
        put("note", t.note)
        put("time", t.time)
        put("status", t.status)
        put("raw", t.raw)
        return this
    }

    fun insert(t: Txn): Long {
        val cv = ContentValues().putTxn(t)
        return writableDatabase.insert(TABLE, null, cv)
    }

    fun update(t: Txn) {
        val cv = ContentValues().putTxn(t)
        writableDatabase.update(TABLE, cv, "id=?", arrayOf(t.id.toString()))
    }

    /** 10 分钟内同来源同金额同商户，视为重复通知 */
    fun hasRecentDuplicate(hash: String, windowMs: Long = 10 * 60 * 1000L): Boolean {
        if (hash.isEmpty()) return false
        readableDatabase.query(
            TABLE, arrayOf("id"),
            "hash=? AND time>=?",
            arrayOf(hash, (System.currentTimeMillis() - windowMs).toString()),
            null, null, null, "1"
        ).use { c -> return c.moveToFirst() }
    }

    fun setStatus(id: Long, status: Int) {
        writableDatabase.update(
            TABLE,
            ContentValues().apply { put("status", status) },
            "id=?", arrayOf(id.toString())
        )
    }

    fun delete(id: Long) {
        writableDatabase.delete(TABLE, "id=?", arrayOf(id.toString()))
    }

    fun clearAll() {
        writableDatabase.delete(TABLE, null, null)
    }

    fun query(status: Int? = null, from: Long = 0L, to: Long = Long.MAX_VALUE, limit: Int = 500): List<Txn> {
        val where = StringBuilder()
        val args = mutableListOf<String>()
        if (status != null) {
            where.append("status=?")
            args.add(status.toString())
        }
        if (from > 0L || to < Long.MAX_VALUE) {
            if (where.isNotEmpty()) where.append(" AND ")
            where.append("time>=? AND time<?")
            args.add(from.toString())
            args.add(to.toString())
        }
        val cursor = readableDatabase.query(
            TABLE, null,
            if (where.isEmpty()) null else where.toString(),
            if (args.isEmpty()) null else args.toTypedArray(),
            null, null, "time DESC", limit.toString()
        )
        val list = ArrayList<Txn>()
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(read(c))
            }
        }
        return list
    }

    fun get(id: Long): Txn? {
        readableDatabase.query(
            TABLE, null, "id=?", arrayOf(id.toString()), null, null, null, "1"
        ).use { c ->
            return if (c.moveToFirst()) read(c) else null
        }
    }

    /** 返回 (支出合计, 收入合计)，单位分 */
    fun totals(from: Long, to: Long): Pair<Long, Long> {
        var expense = 0L
        var income = 0L
        readableDatabase.query(
            TABLE, arrayOf("amount", "type"),
            "status=1 AND time>=? AND time<?",
            arrayOf(from.toString(), to.toString()), null, null, null
        ).use { c ->
            while (c.moveToNext()) {
                val amount = c.getLong(0)
                if (c.getInt(1) == 1) income += amount else expense += amount
            }
        }
        return expense to income
    }

    private fun read(c: Cursor): Txn = Txn(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        amount = c.getLong(c.getColumnIndexOrThrow("amount")),
        type = c.getInt(c.getColumnIndexOrThrow("type")),
        category = c.getString(c.getColumnIndexOrThrow("category")),
        merchant = c.getString(c.getColumnIndexOrThrow("merchant")),
        source = c.getString(c.getColumnIndexOrThrow("source")),
        note = c.getString(c.getColumnIndexOrThrow("note")),
        time = c.getLong(c.getColumnIndexOrThrow("time")),
        status = c.getInt(c.getColumnIndexOrThrow("status")),
        raw = c.getString(c.getColumnIndexOrThrow("raw"))
    )
}
