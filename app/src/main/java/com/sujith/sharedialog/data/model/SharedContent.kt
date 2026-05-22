package com.sujith.sharedialog.data.model

data class SharedContent(
    val id: Long,
    val targetId: Long,
    val text: String?,
    val title: String?,
    val description: String?,
    val fileUri: String?, // Represents absolute path of copied file inside internal storage
    val mimeType: String?,
    val fileName: String?,
    val uploadedUrl: String?, // Remote Cloudinary URL returned after backend upload
    val timestamp: Long
)
