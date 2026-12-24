package com.example.virtualmidiplayer.midi

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * MIDIファイルの読み込み・高精度タイミング再生・一時停止・停止・シークを統括するコントローラー。
 * Activityや画面分割の状態変化に強いシングルトン構造です。
 */
object MidiPlaybackController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var appContext: Context? = null

    private var currentEventIndex: Int = 0
    private var pausedPositionMicros: Long = 0L

    private val channelEnergy = FloatArray(16)
    private val activeNoteSet = mutableSetOf<Int>()
    private var sentEventCounter = 0L

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun loadMidiFile(context: Context, uri: Uri) {
        init(context)
        stop()

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        scope.launch {
            try {
                val fileName = resolveFileName(context, uri)
                val song = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        MidiParser.parse(stream, fileName)
                    } ?: throw IllegalStateException("ファイルを開けませんでした。")
                }

                pausedPositionMicros = 0L
                currentEventIndex = 0
                sentEventCounter = 0L
                activeNoteSet.clear()
                channelEnergy.fill(0f)

                _uiState.update {
                    it.copy(
                        song = song,
                        playbackState = PlaybackState.READY,
                        positionMicros = 0L,
                        currentBpm = song.initialBpm,
                        channelLevels = List(16) { 0f },
                        activeNotes = emptySet(),
                        lastSentCount = 0L,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        playbackState = PlaybackState.IDLE,
                        errorMessage = e.message ?: "MIDIファイルの読み込みに失敗しました。"
                    )
                }
            }
        }
    }

    fun play() {
        val song = _uiState.value.song ?: return
        if (_uiState.value.playbackState == PlaybackState.PLAYING) return

        // バックグラウンド / 画面分割時にOSに止められないよう Foreground Service を起動
        appContext?.let { ctx ->
            try {
                val intent = Intent(ctx, MidiPlaybackService::class.java).apply {
                    action = MidiPlaybackService.ACTION_START
                }
                ContextCompat.startForegroundService(ctx, intent)
            } catch (_: Exception) {
                // 通知権限未許可等でもアプリ内再生は継続する
            }
        }

        val startPosMicros = pausedPositionMicros.coerceIn(0L, song.durationMicros)
        currentEventIndex = findEventIndexForTime(song.events, startPosMicros)

        _uiState.update {
            it.copy(playbackState = PlaybackState.PLAYING, errorMessage = null)
        }

        playbackJob?.cancel()
        playbackJob = scope.launch {
            runPlaybackLoop(song, startPosMicros)
        }
    }

    fun pause() {
        if (_uiState.value.playbackState != PlaybackState.PLAYING) return
        playbackJob?.cancel()
        playbackJob = null

        pausedPositionMicros = _uiState.value.positionMicros
        activeNoteSet.clear()
        VirtualMidiBus.sendAllNotesOff()

        _uiState.update {
            it.copy(
                playbackState = PlaybackState.PAUSED,
                activeNotes = emptySet(),
                channelLevels = List(16) { 0f }
            )
        }
        stopForegroundService()
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null

        pausedPositionMicros = 0L
        currentEventIndex = 0
        activeNoteSet.clear()
        channelEnergy.fill(0f)

        // 停止時は全チャンネルに All Notes Off (0xB0..0xBF 0x7B 0x00) を送信
        VirtualMidiBus.sendAllNotesOff()

        _uiState.update { state ->
            state.copy(
                playbackState = if (state.song != null) PlaybackState.STOPPED else PlaybackState.IDLE,
                positionMicros = 0L,
                currentBpm = state.song?.initialBpm ?: 120.0,
                activeNotes = emptySet(),
                channelLevels = List(16) { 0f }
            )
        }
        stopForegroundService()
    }

    fun seekTo(targetMicros: Long) {
        val song = _uiState.value.song ?: return
        val clamped = targetMicros.coerceIn(0L, song.durationMicros)
        val wasPlaying = _uiState.value.playbackState == PlaybackState.PLAYING

        playbackJob?.cancel()
        playbackJob = null
        activeNoteSet.clear()
        VirtualMidiBus.sendAllNotesOff()

        pausedPositionMicros = clamped
        currentEventIndex = findEventIndexForTime(song.events, clamped)

        val bpmAtPosition = findTempoAtTime(song, clamped)
        _uiState.update {
            it.copy(
                positionMicros = clamped,
                currentBpm = bpmAtPosition,
                activeNotes = emptySet(),
                channelLevels = List(16) { 0f }
            )
        }

        if (wasPlaying) {
            play()
        }
    }

    fun setLooping(enabled: Boolean) {
        _uiState.update { it.copy(isLooping = enabled) }
    }

    fun setTempoMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.5f, 2.0f)
        val wasPlaying = _uiState.value.playbackState == PlaybackState.PLAYING
        val currentPos = _uiState.value.positionMicros

        _uiState.update { it.copy(tempoMultiplier = clamped) }

        if (wasPlaying) {
            playbackJob?.cancel()
            pausedPositionMicros = currentPos
            val song = _uiState.value.song ?: return
            currentEventIndex = findEventIndexForTime(song.events, currentPos)
            playbackJob = scope.launch {
                runPlaybackLoop(song, currentPos)
            }
        }
    }

    fun panicAllNotesOff() {
        activeNoteSet.clear()
        channelEnergy.fill(0f)
        VirtualMidiBus.sendAllNotesOff()
        _uiState.update {
            it.copy(
                activeNotes = emptySet(),
                channelLevels = List(16) { 0f }
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private suspend fun runPlaybackLoop(song: MidiSong, startOffsetMicros: Long) {
        val events = song.events
        var speed = _uiState.value.tempoMultiplier.toDouble()
        var wallStartNs = System.nanoTime()
        var offsetMicros = startOffsetMicros
        var lastUiUpdateNs = 0L

        var currentBpm = findTempoAtTime(song, startOffsetMicros)
        var idx = currentEventIndex

        while (scope.isActive) {
            val currentSpeed = _uiState.value.tempoMultiplier.toDouble()
            if (currentSpeed != speed) {
                val now = System.nanoTime()
                offsetMicros += ((now - wallStartNs) / 1000.0 * speed).toLong()
                wallStartNs = now
                speed = currentSpeed
            }

            if (idx >= events.size) {
                // 曲終了
                if (_uiState.value.isLooping) {
                    VirtualMidiBus.sendAllNotesOff()
                    activeNoteSet.clear()
                    channelEnergy.fill(0f)
                    idx = 0
                    offsetMicros = 0L
                    wallStartNs = System.nanoTime()
                    currentBpm = song.initialBpm
                    pausedPositionMicros = 0L
                    continue
                } else {
                    break
                }
            }

            val event = events[idx]
            val nowNs = System.nanoTime()
            val elapsedSongMicros = offsetMicros + ((nowNs - wallStartNs) / 1000.0 * speed).toLong()
            val waitSongMicros = event.timeMicros - elapsedSongMicros

            if (waitSongMicros > 0L) {
                val waitRealMicros = (waitSongMicros / speed).toLong()
                if (waitRealMicros > 3_000L) {
                    delay(minOf(waitRealMicros / 1000L - 1L, 30L))
                } else if (waitRealMicros > 800L) {
                    delay(1L)
                } else {
                    Thread.yield()
                }

                // UIメーター＆経過時間を約30fpsで更新
                val uiNow = System.nanoTime()
                if (uiNow - lastUiUpdateNs >= 33_000_000L) {
                    decayChannelEnergy()
                    val pos = elapsedSongMicros.coerceIn(0L, song.durationMicros)
                    pausedPositionMicros = pos
                    _uiState.update {
                        it.copy(
                            positionMicros = pos,
                            currentBpm = currentBpm,
                            channelLevels = channelEnergy.toList(),
                            activeNotes = activeNoteSet.toSet(),
                            lastSentCount = sentEventCounter
                        )
                    }
                    lastUiUpdateNs = uiNow
                }
                continue
            }

            // 発音・送信時刻に到達
            if (event.isMetaTempo) {
                event.tempoMicrosPerQuarter?.let { tempo ->
                    currentBpm = 60_000_000.0 / tempo.toDouble()
                }
            } else if (event.data.isNotEmpty()) {
                val sent = VirtualMidiBus.sendMidiMessage(event.data, System.nanoTime())
                if (sent) sentEventCounter++
                trackVisualActivity(event)
            }

            idx++
            currentEventIndex = idx

            val uiNow = System.nanoTime()
            if (uiNow - lastUiUpdateNs >= 33_000_000L) {
                decayChannelEnergy()
                val pos = event.timeMicros.coerceIn(0L, song.durationMicros)
                pausedPositionMicros = pos
                _uiState.update {
                    it.copy(
                        positionMicros = pos,
                        currentBpm = currentBpm,
                        channelLevels = channelEnergy.toList(),
                        activeNotes = activeNoteSet.toSet(),
                        lastSentCount = sentEventCounter
                    )
                }
                lastUiUpdateNs = uiNow
            }
        }

        // 再生完了後のクリーンアップ
        activeNoteSet.clear()
        channelEnergy.fill(0f)
        pausedPositionMicros = 0L
        currentEventIndex = 0
        VirtualMidiBus.sendAllNotesOff()

        _uiState.update {
            it.copy(
                playbackState = PlaybackState.STOPPED,
                positionMicros = song.durationMicros,
                activeNotes = emptySet(),
                channelLevels = List(16) { 0f },
                lastSentCount = sentEventCounter
            )
        }
        stopForegroundService()
    }

    private fun trackVisualActivity(event: TimedMidiEvent) {
        val data = event.data
        val type = event.messageType
        val ch = event.channel.coerceIn(0, 15)

        when (type) {
            0x90 -> {
                if (data.size >= 3) {
                    val note = data[1].toInt() and 0x7F
                    val velocity = data[2].toInt() and 0x7F
                    if (velocity > 0) {
                        channelEnergy[ch] = max(channelEnergy[ch], velocity / 127f)
                        activeNoteSet.add(note)
                    } else {
                        activeNoteSet.remove(note)
                    }
                }
            }
            0x80 -> {
                if (data.size >= 2) {
                    val note = data[1].toInt() and 0x7F
                    activeNoteSet.remove(note)
                }
            }
            0xB0, 0xE0 -> {
                channelEnergy[ch] = max(channelEnergy[ch], 0.35f)
            }
        }
    }

    private fun decayChannelEnergy() {
        for (i in 0..15) {
            channelEnergy[i] = (channelEnergy[i] * 0.84f).let { if (it < 0.02f) 0f else it }
        }
    }

    private fun findEventIndexForTime(events: List<TimedMidiEvent>, targetMicros: Long): Int {
        var low = 0
        var high = events.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (events[mid].timeMicros < targetMicros) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return low
    }

    private fun findTempoAtTime(song: MidiSong, targetMicros: Long): Double {
        var tempoMicros = 500_000L
        for (event in song.events) {
            if (event.timeMicros > targetMicros) break
            event.tempoMicrosPerQuarter?.let { tempoMicros = it }
        }
        return 60_000_000.0 / tempoMicros.toDouble()
    }

    private fun stopForegroundService() {
        appContext?.let { ctx ->
            try {
                ctx.stopService(Intent(ctx, MidiPlaybackService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val name = cursor.getString(nameIdx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "MIDI File.mid"
    }
}
