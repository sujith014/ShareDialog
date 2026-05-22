package com.sujith.sharedialog.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sujith.sharedialog.data.repository.ShareRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class ShareViewModel(private val repository: ShareRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ShareUiState())
    val uiState = _uiState.asStateFlow()

    private val _uiEffects = Channel<ShareUiEffect>(Channel.BUFFERED)
    val uiEffects = _uiEffects.receiveAsFlow()

    private val uploadUrl = "http://192.168.0.196:8080/api/v1/media/upload"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun onEvent(event: ShareUiEvent) {
        when (event) {
            is ShareUiEvent.LoadSharedContent -> handleLoadSharedContent(
                event.text,
                event.fileUri,
                event.mimeType,
                event.fileName,
                event.localFilePath
            )
            is ShareUiEvent.UpdateTitle -> handleUpdateTitle(event.title)
            is ShareUiEvent.UpdateDescription -> handleUpdateDescription(event.description)
            is ShareUiEvent.SelectTarget -> handleSelectTarget(event.targetId)
            ShareUiEvent.Publish -> handlePublish()
            ShareUiEvent.SaveDraft -> handleSaveDraft()
            is ShareUiEvent.CreateNewTarget -> handleCreateNewTarget(event.name, event.type)
            is ShareUiEvent.ShowCreateTargetDialog -> handleShowCreateTargetDialog(event.show)
            ShareUiEvent.Dismiss -> handleDismiss()
        }
    }

    private fun handleLoadSharedContent(
        text: String?,
        fileUri: String?,
        mimeType: String?,
        fileName: String?,
        localFilePath: String?
    ) {
        _uiState.update {
            it.copy(
                sharedText = text ?: "",
                sharedFileUri = fileUri,
                sharedFileMimeType = mimeType,
                sharedFileName = fileName,
                sharedFilePath = localFilePath,
                isLoading = true
            )
        }
        viewModelScope.launch {
            try {
                val targets = repository.getTargets().filter { !it.name.equals("Draft", ignoreCase = true) }
                _uiState.update { it.copy(targets = targets, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load targets"
                    )
                }
            }
        }
    }

    private fun handleUpdateTitle(title: String) {
        _uiState.update { it.copy(inputTitle = title) }
    }

    private fun handleUpdateDescription(description: String) {
        _uiState.update { it.copy(inputDescription = description) }
    }

    private fun handleSelectTarget(targetId: Long) {
        _uiState.update { it.copy(selectedTargetId = targetId) }
    }

    private fun handlePublish() {
        val state = _uiState.value
        val targetId = state.selectedTargetId
        if (targetId == null) {
            sendEffect(ShareUiEffect.ShowToast("Please select a target user"))
            return
        }
        val targetName = state.targets.find { it.id == targetId }?.name ?: "Target"

        val hasFile = state.sharedFilePath != null && state.sharedFileMimeType != null && state.sharedFileName != null
        if (hasFile) {
            _uiState.update { it.copy(isUploading = true, errorMessage = null) }
            viewModelScope.launch {
                try {
                    val url = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        uploadFile(
                            filePath = state.sharedFilePath!!,
                            mimeType = state.sharedFileMimeType!!,
                            fileName = state.sharedFileName!!
                        )
                    }
                    if (url != null) {
                        _uiState.update { it.copy(isUploading = false, isFileUploaded = true, uploadedUrl = url) }
                        // Give the user 1.5 seconds to see the green checkmark
                        kotlinx.coroutines.delay(1500)
                        saveToTarget(targetId, "Saved to $targetName", url)
                    } else {
                        _uiState.update { it.copy(isUploading = false, errorMessage = "Upload failed: No URL returned") }
                        sendEffect(ShareUiEffect.ShowToast("Upload failed: No URL returned"))
                    }
                } catch (e: Exception) {
                    _uiState.update { it.copy(isUploading = false, errorMessage = e.message ?: "Upload failed") }
                    sendEffect(ShareUiEffect.ShowToast("Upload failed: ${e.message}"))
                }
            }
        } else {
            saveToTarget(targetId, "Saved to $targetName")
        }
    }

    private fun handleSaveDraft() {
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val allTargets = repository.getTargets()
                val draftTarget = allTargets.find { it.name.equals("Draft", ignoreCase = true) }
                val draftTargetId = draftTarget?.id ?: allTargets.firstOrNull()?.id

                if (draftTargetId == null) {
                    _uiState.update { it.copy(isSaving = false) }
                    sendEffect(ShareUiEffect.ShowToast("No draft target found"))
                    return@launch
                }

                val state = _uiState.value
                val hasText = state.sharedText.isNotBlank()
                val hasFile = state.sharedFilePath != null
                val hasTitle = state.inputTitle.isNotBlank()
                val hasDesc = state.inputDescription.isNotBlank()

                if (!hasText && !hasFile && !hasTitle && !hasDesc) {
                    _uiState.update { it.copy(isSaving = false) }
                    sendEffect(ShareUiEffect.ShowToast("Cannot share empty content"))
                    return@launch
                }

                val success = repository.saveSharedContent(
                    targetId = draftTargetId,
                    text = if (hasText) state.sharedText else null,
                    title = if (hasTitle) state.inputTitle else null,
                    description = if (hasDesc) state.inputDescription else null,
                    fileUri = state.sharedFilePath,
                    mimeType = state.sharedFileMimeType,
                    fileName = state.sharedFileName
                )
                if (success) {
                    _uiState.update { it.copy(isSaving = false, saveSuccess = true) }
                    sendEffect(ShareUiEffect.ShowToast("Saved to Drafts"))
                    sendEffect(ShareUiEffect.CloseActivity)
                } else {
                    _uiState.update { it.copy(isSaving = false, errorMessage = "Failed to save content") }
                    sendEffect(ShareUiEffect.ShowToast("Failed to save content"))
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorMessage = e.message) }
                sendEffect(ShareUiEffect.ShowToast(e.message ?: "An error occurred"))
            }
        }
    }

    private fun saveToTarget(targetId: Long, successMessage: String, remoteUrl: String? = null) {
        val state = _uiState.value
        val hasText = state.sharedText.isNotBlank()
        val hasFile = state.sharedFilePath != null
        val hasTitle = state.inputTitle.isNotBlank()
        val hasDesc = state.inputDescription.isNotBlank()

        if (!hasText && !hasFile && !hasTitle && !hasDesc) {
            sendEffect(ShareUiEffect.ShowToast("Cannot share empty content"))
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val success = repository.saveSharedContent(
                    targetId = targetId,
                    text = if (hasText) state.sharedText else null,
                    title = if (hasTitle) state.inputTitle else null,
                    description = if (hasDesc) state.inputDescription else null,
                    fileUri = state.sharedFilePath,
                    mimeType = state.sharedFileMimeType,
                    fileName = state.sharedFileName,
                    uploadedUrl = remoteUrl ?: state.uploadedUrl
                )
                if (success) {
                    _uiState.update { it.copy(isSaving = false, saveSuccess = true) }
                    sendEffect(ShareUiEffect.ShowToast(successMessage))
                    sendEffect(ShareUiEffect.CloseActivity)
                } else {
                    _uiState.update { it.copy(isSaving = false, errorMessage = "Failed to save content") }
                    sendEffect(ShareUiEffect.ShowToast("Failed to save content"))
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorMessage = e.message) }
                sendEffect(ShareUiEffect.ShowToast(e.message ?: "An error occurred"))
            }
        }
    }

    private suspend fun uploadFile(filePath: String, mimeType: String, fileName: String): String? {
        val file = File(filePath)
        if (!file.exists()) {
            throw IOException("File does not exist locally")
        }

        val mediaType = mimeType.toMediaTypeOrNull()
        val fileBody = file.asRequestBody(mediaType)

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, fileBody)
            .build()

        val request = Request.Builder()
            .url(uploadUrl)
            .post(requestBody)
            .addHeader("accept", "application/json")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                val errMsg = try {
                    val json = JSONObject(bodyString)
                    json.optString("message", "Upload failed: code ${response.code}")
                } catch (e: Exception) {
                    "Upload failed: code ${response.code}"
                }
                throw IOException(errMsg)
            }

            val json = JSONObject(bodyString)
            if (json.optBoolean("success", false)) {
                val data = json.optJSONObject("data")
                val url = data?.optString("URL")
                if (!url.isNullOrBlank()) {
                    return url
                }
            }
            throw IOException(json.optString("message", "Invalid response from server"))
        }
    }

    private fun handleCreateNewTarget(name: String, type: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val newTarget = repository.createTarget(name, type)
                val updatedTargets = repository.getTargets().filter { !it.name.equals("Draft", ignoreCase = true) }
                _uiState.update {
                    it.copy(
                        targets = updatedTargets,
                        showNewTargetDialog = false
                    )
                }
                sendEffect(ShareUiEffect.ShowToast("Created target \"$name\""))
            } catch (e: Exception) {
                sendEffect(ShareUiEffect.ShowToast(e.message ?: "Failed to create target"))
            }
        }
    }

    private fun handleShowCreateTargetDialog(show: Boolean) {
        _uiState.update { it.copy(showNewTargetDialog = show) }
    }

    private fun handleDismiss() {
        sendEffect(ShareUiEffect.CloseActivity)
    }

    private fun sendEffect(effect: ShareUiEffect) {
        viewModelScope.launch {
            _uiEffects.send(effect)
        }
    }

    class Factory(private val repository: ShareRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ShareViewModel::class.java)) {
                return ShareViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
