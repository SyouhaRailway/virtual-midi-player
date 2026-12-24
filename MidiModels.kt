package com.example.virtualmidiplayer.midi

/**
 * SMF（Standard MIDI File）から抽出した1件のMIDIイベント
 */
data class TimedMidiEvent(
    val tick: Long,
    val timeMicros: Long,
    val orderIndex: Int,
    val trackIndex: Int,
    val data: ByteArray,
    val tempoMicrosPerQuarter: Long? = null
) {
    val isMetaTempo: Boolean get() = tempoMicrosPerQuarter != null
    val statusByte: Int get() = if (data.isNotEmpty()) data[0].toInt() and 0xFF else 0
    val messageType: Int get() = statusByte and 0xF0
    val channel: Int get() = statusByte and 0x0F
}

/**
 * パース済みMIDI楽曲データ
 */
data class MidiSong(
    val fileName: String,
    val format: Int,
    val trackCount: Int,
    val ticksPerQuarterNote: Int,
    val durationMicros: Long,
    val initialBpm: Double,
    val events: List<TimedMidiEvent>,
    val activeChannels: Set<Int>
) {
    val playableEventCount: Int
        get() = events.count { !it.isMetaTempo && it.data.isNotEmpty() }
}

/**
 * 再生状態
 */
enum class PlaybackState {
    IDLE,
    READY,
    PLAYING,
    PAUSED,
    STOPPED
}

/**
 * 仮想MIDI出力ポート接続状態
 */
data class MidiConnectionState(
    val serviceRunning: Boolean = false,
    val connectedReceiverCount: Int = 0,
    val portName: String = "Virtual MIDI Out"
) {
    val isConnected: Boolean get() = connectedReceiverCount > 0
}

/**
 * UIに共有するプレイヤーのリアルタイムスナップショット
 */
data class PlayerUiState(
    val song: MidiSong? = null,
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val positionMicros: Long = 0L,
    val currentBpm: Double = 120.0,
    val tempoMultiplier: Float = 1.0f,
    val isLooping: Boolean = false,
    val channelLevels: List<Float> = List(16) { 0f },
    val activeNotes: Set<Int> = emptySet(),
    val lastSentCount: Long = 0L,
    val errorMessage: String? = null,
    val isLoading: Boolean = false
)
