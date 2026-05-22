package com.sujith.sharedialog.data.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

class DbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val TAG = "DbHelper"
        private const val DATABASE_NAME = "share_dialog.db"
        private const val DATABASE_VERSION = 5

        // Table share_targets
        const val TABLE_TARGETS = "share_targets"
        const val KEY_TARGET_ID = "id"
        const val KEY_TARGET_NAME = "name"
        const val KEY_TARGET_TYPE = "type"

        // Table shared_contents
        const val TABLE_CONTENTS = "shared_contents"
        const val KEY_CONTENT_ID = "id"
        const val KEY_CONTENT_TARGET_ID = "target_id"
        const val KEY_CONTENT_TEXT = "text"
        const val KEY_CONTENT_TITLE = "title"
        const val KEY_CONTENT_DESCRIPTION = "description"
        const val KEY_CONTENT_FILE_URI = "file_uri"
        const val KEY_CONTENT_MIME_TYPE = "mime_type"
        const val KEY_CONTENT_FILE_NAME = "file_name"
        const val KEY_CONTENT_UPLOADED_URL = "uploaded_url"
        const val KEY_CONTENT_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTargetsTable = """
            CREATE TABLE $TABLE_TARGETS (
                $KEY_TARGET_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $KEY_TARGET_NAME TEXT NOT NULL,
                $KEY_TARGET_TYPE TEXT NOT NULL
            )
        """.trimIndent()

        val createContentsTable = """
            CREATE TABLE $TABLE_CONTENTS (
                $KEY_CONTENT_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $KEY_CONTENT_TARGET_ID INTEGER NOT NULL,
                $KEY_CONTENT_TEXT TEXT,
                $KEY_CONTENT_TITLE TEXT,
                $KEY_CONTENT_DESCRIPTION TEXT,
                $KEY_CONTENT_FILE_URI TEXT,
                $KEY_CONTENT_MIME_TYPE TEXT,
                $KEY_CONTENT_FILE_NAME TEXT,
                $KEY_CONTENT_UPLOADED_URL TEXT,
                $KEY_CONTENT_TIMESTAMP INTEGER NOT NULL,
                FOREIGN KEY($KEY_CONTENT_TARGET_ID) REFERENCES $TABLE_TARGETS($KEY_TARGET_ID)
            )
        """.trimIndent()

        db.execSQL(createTargetsTable)
        db.execSQL(createContentsTable)

        seedInitialTargets(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CONTENTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TARGETS")
        onCreate(db)
    }

    private fun seedInitialTargets(db: SQLiteDatabase) {
        val targets = listOf(
            Pair("Saved Messages", "Saved"),
            Pair("Draft", "Group"),
            Pair("John Doe (Contact)", "User"),
            Pair("Alice Smith (Contact)", "User"),
            Pair("Work Chat (Slack)", "Group"),
            Pair("Family Group (WhatsApp)", "Group"),
            Pair("Shopping List", "List"),
            Pair("Google Keep Notes", "Notes")
        )

        for (target in targets) {
            val values = ContentValues().apply {
                put(KEY_TARGET_NAME, target.first)
                put(KEY_TARGET_TYPE, target.second)
            }
            val result = db.insert(TABLE_TARGETS, null, values)
            if (result == -1L) {
                Log.e(TAG, "Failed to seed target: ${target.first}")
            }
        }
    }
}
