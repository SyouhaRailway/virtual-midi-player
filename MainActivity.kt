package com.example.virtualmidiplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.virtualmidiplayer.midi.MidiPlaybackController
import com.example.virtualmidiplayer.midi.VirtualMidiBus
import com.example.virtualmidiplayer.ui.MidiPlayerScreen
import com.example.virtualmidiplayer.ui.theme.VirtualMidiPlayerTheme

class MainActivity : ComponentActivity() {

    private val openMidiLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                // アプリ再起動後もアクセス権を保持できる場合は保持しておく
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            MidiPlaybackController.loadMidiFile(this, uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 拒否されてもアプリ内再生は継続できるため追加処理不要 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MidiPlaybackController.init(this)
        requestNotificationPermissionIfNeeded()

        setContent {
            VirtualMidiPlayerTheme {
                val uiState by MidiPlaybackController.uiState.collectAsStateWithLifecycle()
                val connectionState by VirtualMidiBus.connectionState.collectAsStateWithLifecycle()

                MidiPlayerScreen(
                    uiState = uiState,
                    connectionState = connectionState,
                    onPickFile = {
                        openMidiLauncher.launch(
                            arrayOf(
                                "audio/midi",
                                "audio/x-midi",
                                "audio/mid",
                                "application/x-midi",
                                "*/*"
                            )
                        )
                    },
                    onPlay = { MidiPlaybackController.play() },
                    onPause = { MidiPlaybackController.pause() },
                    onStop = { MidiPlaybackController.stop() },
                    onSeek = { MidiPlaybackController.seekTo(it) },
                    onToggleLoop = {
                        MidiPlaybackController.setLooping(!uiState.isLooping)
                    },
                    onSelectSpeed = { MidiPlaybackController.setTempoMultiplier(it) },
                    onPanic = { MidiPlaybackController.panicAllNotesOff() },
                    onDismissError = { MidiPlaybackController.clearError() }
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
