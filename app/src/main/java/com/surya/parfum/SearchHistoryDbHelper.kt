package com.surya.parfum

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// Class ini mengelola Database SQLite lokal
class SearchHistoryDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "surya_local.db"
        private const val DATABASE_VERSION = 1

        // Nama Tabel dan Kolom
        const val TABLE_NAME = "search_history"
        const val COLUMN_ID = "_id"
        const val COLUMN_QUERY = "query"
        const val COLUMN_TIMESTAMP = "timestamp"
    }

    // Dipanggil saat database pertama kali dibuat
    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = ("CREATE TABLE " + TABLE_NAME + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_QUERY + " TEXT, "
                + COLUMN_TIMESTAMP + " INTEGER)")
        db.execSQL(createTableQuery)
    }

    // Dipanggil saat versi database berubah (upgrade)
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    // === CRUD OPERATIONS ===

    // 1. CREATE (Simpan Pencarian)
    fun addSearchQuery(query: String) {
        val db = this.writableDatabase
        val values = ContentValues()
        values.put(COLUMN_QUERY, query)
        values.put(COLUMN_TIMESTAMP, System.currentTimeMillis())

        // Insert data ke tabel
        db.insert(TABLE_NAME, null, values)
        db.close()
    }

    // 2. READ (Ambil Semua Riwayat)
    fun getAllHistory(): List<String> {
        val historyList = ArrayList<String>()
        val db = this.readableDatabase

        // Query: Ambil semua data, urutkan dari yang terbaru
        val cursor: Cursor = db.rawQuery("SELECT * FROM $TABLE_NAME ORDER BY $COLUMN_TIMESTAMP DESC", null)

        if (cursor.moveToFirst()) {
            do {
                val queryIndex = cursor.getColumnIndex(COLUMN_QUERY)
                if (queryIndex != -1) {
                    historyList.add(cursor.getString(queryIndex))
                }
            } while (cursor.moveToNext())
        }

        cursor.close()
        db.close()
        return historyList
    }

    // 3. DELETE (Hapus Semua Riwayat)
    fun clearHistory() {
        val db = this.writableDatabase
        db.execSQL("DELETE FROM $TABLE_NAME")
        db.close()
    }
}