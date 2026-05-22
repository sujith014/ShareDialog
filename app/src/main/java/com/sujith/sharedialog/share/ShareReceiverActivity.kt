package com.sujith.sharedialog.share

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sujith.sharedialog.ShareApplication
import com.sujith.sharedialog.ui.theme.ShareDialogTheme
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class ShareReceiverActivity : ComponentActivity() {

    private val viewModel: ShareViewModel by viewModels {
        val app = application as ShareApplication
        ShareViewModel.Factory(app.shareRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle incoming intent text or files
        handleIntent(intent)

        // Observe side effects
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEffects.collect { effect ->
                    when (effect) {
                        is ShareUiEffect.CloseActivity -> {
                            finish()
                            overridePendingTransition(0, 0)
                        }
                        is ShareUiEffect.ShowToast -> {
                            Toast.makeText(this@ShareReceiverActivity, effect.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }

        setContent {
            ShareDialogTheme {
                val state = viewModel.uiState.collectAsState()
                ShareScreen(
                    state = state.value,
                    onEvent = { viewModel.onEvent(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_SEND) {
            Toast.makeText(this, "Unsupported intent action", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val type = intent.type
        val fileUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }

        if (fileUri != null) {
            // File share (image, video, audio, document, etc.)
            val mimeType = type ?: "application/octet-stream"
            val fileName = getFileName(fileUri)
            val localPath = copySharedFileToInternal(fileUri, fileName)

            if (localPath == null) {
                Toast.makeText(this, "Failed to process shared file", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                viewModel.onEvent(
                    ShareUiEvent.LoadSharedContent(
                        text = null,
                        fileUri = fileUri.toString(),
                        mimeType = mimeType,
                        fileName = fileName,
                        localFilePath = localPath
                    )
                )
            }
        } else {
            // Text share
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (sharedText.isNullOrEmpty()) {
                Toast.makeText(this, "Shared content is empty", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                viewModel.onEvent(
                    ShareUiEvent.LoadSharedContent(
                        text = sharedText,
                        fileUri = null,
                        mimeType = null,
                        fileName = null,
                        localFilePath = null
                    )
                )
            }
        }
    }

    private fun getFileName(uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result ?: "shared_file"
    }

    private fun copySharedFileToInternal(uri: Uri, fileName: String): String? {
        return try {
            val destinationFile = File(filesDir, "shared_${System.currentTimeMillis()}_$fileName")
            contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(destinationFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            destinationFile.absolutePath
        } catch (e: Exception) {
            android.util.Log.e("ShareReceiverActivity", "Failed to copy file: ${e.message}")
            null
        }
    }
}
