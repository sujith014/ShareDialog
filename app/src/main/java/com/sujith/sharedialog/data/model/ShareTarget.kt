package com.sujith.sharedialog.data.model

data class ShareTarget(
    val id: Long,
    val name: String,
    val type: String // e.g. "User", "Group", "Folder", "Note"
)
