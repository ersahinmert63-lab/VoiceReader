package com.voicestudio.reader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voicestudio.reader.ui.ReaderViewModel
import com.voicestudio.reader.ui.screens.ReaderScreen
import com.voicestudio.reader.ui.theme.VoiceReaderTheme
import com.voicestudio.reader.ui.theme.paletteFor

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }

        setContent {
            val vm: ReaderViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val targetPalette = paletteFor(state.settings.themeMode)

            LaunchedEffect(targetPalette.isDark) {
                if (targetPalette.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            val filePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.importBookFile(uri)
            }

            val markdownExporter = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/markdown")
            ) { uri ->
                if (uri != null) vm.exportBookmarksToUri(uri)
            }

            VoiceReaderTheme(mode = state.settings.themeMode) {
                ReaderScreen(
                    state = state,
                    viewModel = vm,
                    onPickBookFile = {
                        filePicker.launch(
                            arrayOf(
                                "application/epub+zip",
                                "application/pdf",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    onExportNotesMarkdown = {
                        val safeName = (state.book?.title ?: "VoiceReader")
                            .replace(Regex("[^a-zA-Z0-9çğıöşüÇĞİÖŞÜ_-]"), "_")
                            .take(28)
                        markdownExporter.launch("${safeName}_Notlar.md")
                    },
                    onShareNotesMarkdown = {
                        val md = vm.buildBookmarksMarkdown()
                        if (md.isNotBlank()) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "VoiceReader Yer İmleri & Notlar")
                                putExtra(Intent.EXTRA_TEXT, md)
                            }
                            runCatching {
                                startActivity(Intent.createChooser(share, "Notları Paylaş"))
                            }
                        }
                    }
                )
            }
        }
    }
}
