package com.example.virtualmidiplayer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.virtualmidiplayer.midi.MidiConnectionState
import com.example.virtualmidiplayer.midi.PlaybackState
import com.example.virtualmidiplayer.midi.PlayerUiState
import com.example.virtualmidiplayer.ui.theme.AccentAmber
import com.example.virtualmidiplayer.ui.theme.AccentCyan
import com.example.virtualmidiplayer.ui.theme.AccentEmerald
import com.example.virtualmidiplayer.ui.theme.AccentRose
import com.example.virtualmidiplayer.ui.theme.AccentViolet
import com.example.virtualmidiplayer.ui.theme.StudioBg
import com.example.virtualmidiplayer.ui.theme.StudioBorder
import com.example.virtualmidiplayer.ui.theme.StudioSurface
import com.example.virtualmidiplayer.ui.theme.StudioSurfaceElevated
import com.example.virtualmidiplayer.ui.theme.TextMuted
import com.example.virtualmidiplayer.ui.theme.TextPrimary
import com.example.virtualmidiplayer.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun MidiPlayerScreen(
    uiState: PlayerUiState,
    connectionState: MidiConnectionState,
    onPickFile: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLoop: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onPanic: () -> Unit,
    onDismissError: () -> Unit
) {
    val scrollState = rememberScrollState()
    var showGuide by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1320),
                        StudioBg,
                        Color(0xFF080A0F)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. ヘッダー & 接続ステータスバッジ
            StudioHeader(connectionState = connectionState)

            // エラー表示バナー
            AnimatedVisibility(visible = uiState.errorMessage != null) {
                ErrorBanner(
                    message = uiState.errorMessage.orEmpty(),
                    onDismiss = onDismissError
                )
            }

            // 2. メイン再生カード（楽曲情報 + 16chリアルタイムビジュアライザー + ミニ鍵盤）
            NowPlayingCard(
                uiState = uiState,
                connectionState = connectionState,
                onPickFile = onPickFile
            )

            // 3. シークバー（進行状況）
            ProgressCard(
                uiState = uiState,
                onSeek = onSeek
            )

            // 4. 再生コントロールバー（Play / Pause / Stop / Loop / Panic）
            TransportControlCard(
                uiState = uiState,
                onPlay = onPlay,
                onPause = onPause,
                onStop = onStop,
                onToggleLoop = onToggleLoop,
                onPanic = onPanic
            )

            // 5. 再生速度（テンポ倍率）& ファイル選択
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TempoChipsCard(
                    modifier = Modifier.weight(1f),
                    selectedSpeed = uiState.tempoMultiplier,
                    onSelectSpeed = onSelectSpeed
                )
            }

            // 6. ファイル選択メインボタン
            Button(
                onClick = onPickFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioSurfaceElevated,
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = AccentCyan
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (uiState.song == null) "MIDIファイル (.mid) を選択" else "別のMIDIファイルを選択",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 7. 初心者向け：SoundFont Pro 接続ガイド（折りたたみ式）
            ConnectionGuideCard(
                expanded = showGuide,
                onToggle = { showGuide = !showGuide },
                portName = connectionState.portName
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StudioHeader(connectionState: MidiConnectionState) {
    val isConnected = connectionState.isConnected
    val badgeColor by animateColorAsState(
        targetValue = if (isConnected) AccentEmerald else AccentAmber,
        animationSpec = tween(300),
        label = "badgeColor"
    )
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(AccentCyan, AccentViolet))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Color(0xFF071018),
                    modifier = Modifier.size(24.dp)
                )
            }
            Column {
                Text(
                    text = "Virtual MIDI",
                    color = TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = "OUT: ${connectionState.portName}",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = badgeColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(if (isConnected) pulseAlpha else 0.9f)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = if (isConnected) "接続済み (${connectionState.connectedReceiverCount})" else "接続待機中",
                    color = badgeColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AccentRose.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                color = Color(0xFFFFB4C2),
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "閉じる",
                    tint = Color(0xFFFFB4C2),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    uiState: PlayerUiState,
    connectionState: MidiConnectionState,
    onPickFile: () -> Unit
) {
    val song = uiState.song
    val statusLabel = when (uiState.playbackState) {
        PlaybackState.PLAYING -> "PLAYING"
        PlaybackState.PAUSED -> "PAUSED"
        PlaybackState.READY -> "READY"
        PlaybackState.STOPPED -> "STOPPED"
        PlaybackState.IDLE -> "NO FILE"
    }
    val statusColor = when (uiState.playbackState) {
        PlaybackState.PLAYING -> AccentCyan
        PlaybackState.PAUSED -> AccentAmber
        PlaybackState.READY -> AccentEmerald
        PlaybackState.STOPPED -> TextSecondary
        PlaybackState.IDLE -> TextMuted
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ステータスとMIDI情報
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                if (song != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetaPill("SMF ${song.format}")
                        MetaPill("${song.trackCount} TRK")
                        MetaPill("${(uiState.currentBpm * uiState.tempoMultiplier).roundToInt()} BPM")
                    }
                }
            }

            // 曲名 / ファイル選択促し
            if (uiState.isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = AccentCyan,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("MIDIファイルを解析中...", color = TextSecondary, fontSize = 14.sp)
                }
            } else if (song == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioSurfaceElevated.copy(alpha = 0.6f))
                        .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                        .clickable { onPickFile() }
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "タップして .mid ファイルを選択",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "仮想ポートから SoundFont Pro などへ送信します",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = song.fileName.removeSuffix(".mid").removeSuffix(".MID"),
                        color = TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "使用チャンネル: ${song.activeChannels.size} ch  •  送信済みイベント: ${uiState.lastSentCount}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            // 16チャンネル リアルタイム・レベルメーター
            ChannelVisualizer(
                levels = uiState.channelLevels,
                isPlaying = uiState.playbackState == PlaybackState.PLAYING
            )

            // ミニ鍵盤ビジュアライザー（C2〜C6）
            MiniPianoStrip(activeNotes = uiState.activeNotes)

            // 接続ヒント（未接続時のみ控えめに表示）
            if (!connectionState.isConnected) {
                Text(
                    text = "※ 受信アプリ（SoundFont Pro等）の MIDI Inputs で「${connectionState.portName}」を選ぶと音が出ます",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = TextSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ChannelVisualizer(
    levels: List<Float>,
    isPlaying: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "MIDI CHANNELS (1–16)",
            color = TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0A0D14))
                .border(1.dp, StudioBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val count = 16
            val gap = 6.dp.toPx()
            val barWidth = (size.width - gap * (count - 1)) / count
            for (i in 0 until count) {
                val x = i * (barWidth + gap)
                // 背景スロット
                drawRoundRect(
                    color = Color(0xFF1A2233),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                val level = levels.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                val activeHeight = if (isPlaying) {
                    (size.height * level).coerceAtLeast(if (level > 0f) 4.dp.toPx() else 0f)
                } else {
                    0f
                }
                if (activeHeight > 0f) {
                    val brush = Brush.verticalGradient(
                        colors = listOf(AccentCyan, AccentViolet),
                        startY = size.height - activeHeight,
                        endY = size.height
                    )
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, size.height - activeHeight),
                        size = Size(barWidth, activeHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPianoStrip(activeNotes: Set<Int>) {
    // 3オクターブ分の簡易鍵盤（MIDIノート 36..83）
    val startNote = 36
    val endNote = 83
    val whiteNotes = remember {
        (startNote..endNote).filter { (it % 12) in setOf(0, 2, 4, 5, 7, 9, 11) }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0D14))
            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
    ) {
        val whiteWidth = size.width / whiteNotes.size.toFloat()
        whiteNotes.forEachIndexed { index, midiNote ->
            val isPressed = activeNotes.contains(midiNote)
            val left = index * whiteWidth
            drawRect(
                color = if (isPressed) AccentCyan else Color(0xFF1F2738),
                topLeft = Offset(left + 1f, 1f),
                size = Size((whiteWidth - 2f).coerceAtLeast(1f), size.height - 2f)
            )
            // 黒鍵の描画
            val semitone = midiNote % 12
            if (semitone in setOf(0, 2, 5, 7, 9)) {
                val blackNote = midiNote + 1
                if (blackNote <= endNote) {
                    val blackPressed = activeNotes.contains(blackNote)
                    val blackW = whiteWidth * 0.62f
                    val blackLeft = left + whiteWidth - blackW / 2f
                    drawRect(
                        color = if (blackPressed) AccentViolet else Color(0xFF090B10),
                        topLeft = Offset(blackLeft, 0f),
                        size = Size(blackW, size.height * 0.60f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    uiState: PlayerUiState,
    onSeek: (Long) -> Unit
) {
    val duration = uiState.song?.durationMicros?.coerceAtLeast(1L) ?: 1L
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val actualFraction = (uiState.positionMicros.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else actualFraction
    val displayMicros = if (isDragging) (dragFraction * duration).toLong() else uiState.positionMicros

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Slider(
                value = displayFraction,
                onValueChange = {
                    isDragging = true
                    dragFraction = it
                },
                onValueChangeFinished = {
                    isDragging = false
                    onSeek((dragFraction * duration).toLong())
                },
                enabled = uiState.song != null,
                colors = SliderDefaults.colors(
                    thumbColor = AccentCyan,
                    activeTrackColor = AccentCyan,
                    inactiveTrackColor = Color(0xFF232B3E),
                    disabledThumbColor = TextMuted,
                    disabledActiveTrackColor = TextMuted
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(displayMicros),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = formatTime(uiState.song?.durationMicros ?: 0L),
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun TransportControlCard(
    uiState: PlayerUiState,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onToggleLoop: () -> Unit,
    onPanic: () -> Unit
) {
    val hasSong = uiState.song != null
    val isPlaying = uiState.playbackState == PlaybackState.PLAYING

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Loopボタン
            RoundControlButton(
                icon = Icons.Rounded.Repeat,
                label = "ループ",
                active = uiState.isLooping,
                activeTint = AccentViolet,
                enabled = hasSong,
                onClick = onToggleLoop
            )

            // 停止ボタン（All Notes Off送信）
            RoundControlButton(
                icon = Icons.Rounded.Stop,
                label = "停止",
                active = false,
                activeTint = TextPrimary,
                enabled = hasSong,
                onClick = onStop
            )

            // メイン 再生 / 一時停止 ボタン
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (hasSong) {
                            Brush.linearGradient(listOf(AccentCyan, AccentViolet))
                        } else {
                            Brush.linearGradient(listOf(Color(0xFF232B3E), Color(0xFF1A202E)))
                        }
                    )
                    .clickable(enabled = hasSong) {
                        if (isPlaying) onPause() else onPlay()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "一時停止" else "再生",
                    tint = if (hasSong) Color(0xFF061018) else TextMuted,
                    modifier = Modifier.size(38.dp)
                )
            }

            // パニック（全音停止）ボタン
            RoundControlButton(
                icon = Icons.Rounded.VolumeOff,
                label = "全音OFF",
                active = false,
                activeTint = AccentRose,
                enabled = true,
                onClick = onPanic
            )
        }
    }
}

@Composable
private fun RoundControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeTint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clickable(enabled = enabled, onClick = onClick),
            shape = CircleShape,
            color = if (active) activeTint.copy(alpha = 0.2f) else StudioSurfaceElevated,
            border = BorderStroke(
                width = 1.dp,
                color = if (active) activeTint.copy(alpha = 0.7f) else StudioBorder
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> TextMuted
                        active -> activeTint
                        else -> TextPrimary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            color = if (active) activeTint else TextMuted,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun TempoChipsCard(
    modifier: Modifier = Modifier,
    selectedSpeed: Float,
    onSelectSpeed: (Float) -> Unit
) {
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "テンポ",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                speeds.forEach { speed ->
                    val isSelected = selectedSpeed == speed
                    OutlinedButton(
                        onClick = { onSelectSpeed(speed) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AccentCyan else StudioBorder
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSelected) AccentCyan.copy(alpha = 0.16f) else Color.Transparent,
                            contentColor = if (isSelected) AccentCyan else TextSecondary
                        )
                    ) {
                        Text(
                            text = "${speed}x",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionGuideCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    portName: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SoundFont Pro への接続手順",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextMuted
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "1. SoundFont Pro を起動し、設定の「MIDI Inputs」を開く",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "2. 「Virtual MIDI Player / $portName」を有効（ON）にする",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "3. このアプリに戻り、上部のバッジが緑の「接続済み」になったことを確認",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "4. .mid ファイルを選んで再生を押すと、SoundFont Pro から音が鳴ります",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

private fun formatTime(micros: Long): String {
    val totalSeconds = (micros / 1_000_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
