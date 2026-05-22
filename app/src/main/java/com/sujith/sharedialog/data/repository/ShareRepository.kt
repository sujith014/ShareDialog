package com.sujith.sharedialog.data.repository

import com.sujith.sharedialog.data.model.ShareTarget
import com.sujith.sharedialog.data.model.SharedContent

interface ShareRepository {
    suspend fun getTargets(): List<ShareTarget>
    suspend fun createTarget(name: String, type: String): ShareTarget
    suspend fun saveSharedContent(
        targetId: Long,
        text: String?,
        title: String? = null,
        description: String? = null,
        fileUri: String? = null,
        mimeType: String? = null,
        fileName: String? = null,
        uploadedUrl: String? = null
    ): Boolean
    suspend fun getSharedContents(targetId: Long): List<SharedContent>
}
