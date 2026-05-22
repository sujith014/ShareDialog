package com.sujith.sharedialog.share

import com.sujith.sharedialog.data.model.ShareTarget

data class ShareUiState(
    val sharedText: String = "",
    val sharedFileUri: String? = null,
    val sharedFileMimeType: String? = null,
    val sharedFileName: String? = null,
    val sharedFilePath: String? = null, // Local copied path in app internal storage
    val inputTitle: String = "",
    val inputDescription: String = "",
    val targets: List<ShareTarget> = emptyList(),
    val selectedTargetId: Long? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploading: Boolean = false,
    val isFileUploaded: Boolean = false,
    val uploadedUrl: String? = null,
    val errorMessage: String? = null,
    val showNewTargetDialog: Boolean = false,
    val saveSuccess: Boolean = false
)

sealed interface ShareUiEvent {
    data class LoadSharedContent(
        val text: String?,
        val fileUri: String? = null,
        val mimeType: String? = null,
        val fileName: String? = null,
        val localFilePath: String? = null
    ) : ShareUiEvent
    data class UpdateTitle(val title: String) : ShareUiEvent
    data class UpdateDescription(val description: String) : ShareUiEvent
    data class SelectTarget(val targetId: Long) : ShareUiEvent
    object Publish : ShareUiEvent
    object SaveDraft : ShareUiEvent
    data class CreateNewTarget(val name: String, val type: String) : ShareUiEvent
    data class ShowCreateTargetDialog(val show: Boolean) : ShareUiEvent
    object Dismiss : ShareUiEvent
}

sealed interface ShareUiEffect {
    object CloseActivity : ShareUiEffect
    data class ShowToast(val message: String) : ShareUiEffect
}
