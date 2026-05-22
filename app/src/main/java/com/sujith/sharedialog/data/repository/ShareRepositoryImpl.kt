package com.sujith.sharedialog.data.repository

import android.content.ContentValues
import com.sujith.sharedialog.data.database.DbHelper
import com.sujith.sharedialog.data.model.ShareTarget
import com.sujith.sharedialog.data.model.SharedContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ShareRepositoryImpl(private val dbHelper: DbHelper) : ShareRepository {

    override suspend fun getTargets(): List<ShareTarget> = withContext(Dispatchers.IO) {
        val targets = mutableListOf<ShareTarget>()
        val db = dbHelper.readableDatabase
        val projection = arrayOf(
            DbHelper.KEY_TARGET_ID,
            DbHelper.KEY_TARGET_NAME,
            DbHelper.KEY_TARGET_TYPE
        )

        db.query(
            DbHelper.TABLE_TARGETS,
            projection,
            null,
            null,
            null,
            null,
            "${DbHelper.KEY_TARGET_ID} ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(DbHelper.KEY_TARGET_ID))
                val name = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_TARGET_NAME))
                val type = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_TARGET_TYPE))
                targets.add(ShareTarget(id, name, type))
            }
        }
        targets
    }

    override suspend fun createTarget(name: String, type: String): ShareTarget = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put(DbHelper.KEY_TARGET_NAME, name)
            put(DbHelper.KEY_TARGET_TYPE, type)
        }
        val id = db.insert(DbHelper.TABLE_TARGETS, null, values)
        if (id == -1L) {
            throw IllegalStateException("Failed to insert target")
        }
        ShareTarget(id, name, type)
    }

    override suspend fun saveSharedContent(
        targetId: Long,
        text: String?,
        title: String?,
        description: String?,
        fileUri: String?,
        mimeType: String?,
        fileName: String?,
        uploadedUrl: String?
    ): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put(DbHelper.KEY_CONTENT_TARGET_ID, targetId)
            put(DbHelper.KEY_CONTENT_TEXT, text)
            put(DbHelper.KEY_CONTENT_TITLE, title)
            put(DbHelper.KEY_CONTENT_DESCRIPTION, description)
            put(DbHelper.KEY_CONTENT_FILE_URI, fileUri)
            put(DbHelper.KEY_CONTENT_MIME_TYPE, mimeType)
            put(DbHelper.KEY_CONTENT_FILE_NAME, fileName)
            put(DbHelper.KEY_CONTENT_UPLOADED_URL, uploadedUrl)
            put(DbHelper.KEY_CONTENT_TIMESTAMP, System.currentTimeMillis())
        }
        val id = db.insert(DbHelper.TABLE_CONTENTS, null, values)
        id != -1L
    }

    override suspend fun getSharedContents(targetId: Long): List<SharedContent> = withContext(Dispatchers.IO) {
        val contents = mutableListOf<SharedContent>()
        val db = dbHelper.readableDatabase
        val projection = arrayOf(
            DbHelper.KEY_CONTENT_ID,
            DbHelper.KEY_CONTENT_TARGET_ID,
            DbHelper.KEY_CONTENT_TEXT,
            DbHelper.KEY_CONTENT_TITLE,
            DbHelper.KEY_CONTENT_DESCRIPTION,
            DbHelper.KEY_CONTENT_FILE_URI,
            DbHelper.KEY_CONTENT_MIME_TYPE,
            DbHelper.KEY_CONTENT_FILE_NAME,
            DbHelper.KEY_CONTENT_UPLOADED_URL,
            DbHelper.KEY_CONTENT_TIMESTAMP
        )
        val selection = "${DbHelper.KEY_CONTENT_TARGET_ID} = ?"
        val selectionArgs = arrayOf(targetId.toString())

        db.query(
            DbHelper.TABLE_CONTENTS,
            projection,
            selection,
            selectionArgs,
            null,
            null,
            "${DbHelper.KEY_CONTENT_TIMESTAMP} DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_ID))
                val savedTargetId = cursor.getLong(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_TARGET_ID))
                val text = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_TEXT))
                val title = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_TITLE))
                val description = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_DESCRIPTION))
                val fileUri = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_FILE_URI))
                val mimeType = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_MIME_TYPE))
                val fileName = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_FILE_NAME))
                val uploadedUrl = cursor.getString(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_UPLOADED_URL))
                val timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(DbHelper.KEY_CONTENT_TIMESTAMP))
                contents.add(
                    SharedContent(
                        id = id,
                        targetId = savedTargetId,
                        text = text,
                        title = title,
                        description = description,
                        fileUri = fileUri,
                        mimeType = mimeType,
                        fileName = fileName,
                        uploadedUrl = uploadedUrl,
                        timestamp = timestamp
                    )
                )
            }
        }
        contents
    }
}
