package com.example.virtualmidiplayer.midi

import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToLong

/**
 * Standard MIDI File (SMF Format 0 / 1) パーサー。
 * デルタタイム、ランニングステータス、Set Tempoメタイベント (0xFF 0x51) を正確に処理します。
 */
object MidiParser {

    private const val DEFAULT_TEMPO_MICROS = 500_000L // 120 BPM

    fun parse(inputStream: InputStream, fileName: String): MidiSong {
        val bytes = readAllBytes(inputStream)
        if (bytes.size < 14) {
            throw IllegalArgumentException("MIDIファイルが短すぎます（無効なファイルです）")
        }

        val reader = ByteReader(bytes)

        // Header chunk: "MThd"
        val headerId = reader.readAscii(4)
        if (headerId != "MThd") {
            throw IllegalArgumentException("MThdヘッダーが見つかりません。有効な .mid ファイルを選択してください。")
        }

        val headerLength = reader.readInt32()
        if (headerLength < 6) {
            throw IllegalArgumentException("MIDIヘッダー長が不正です。")
        }

        val format = reader.readUInt16()
        val numTracks = reader.readUInt16()
        val division = reader.readUInt16()

        if (headerLength > 6) {
            reader.skip(headerLength - 6)
        }

        val ticksPerQuarterNote: Int
        val smpteTicksPerSecond: Double?
        if ((division and 0x8000) == 0) {
            ticksPerQuarterNote = division.coerceAtLeast(1)
            smpteTicksPerSecond = null
        } else {
            // SMPTE時間コード形式への簡易フォールバック
            val fpsRaw = -((division shr 8).toByte().toInt())
            val fps = when (fpsRaw) {
                29 -> 29.97
                else -> fpsRaw.toDouble().coerceAtLeast(24.0)
            }
            val ticksPerFrame = (division and 0xFF).coerceAtLeast(1)
            smpteTicksPerSecond = fps * ticksPerFrame
            ticksPerQuarterNote = 480
        }

        val rawEvents = mutableListOf<RawEvent>()
        var orderCounter = 0

        for (trackIndex in 0 until numTracks) {
            if (!reader.hasRemaining(8)) break

            val chunkId = reader.readAscii(4)
            val chunkLength = reader.readInt32().coerceAtLeast(0)
            val trackEnd = (reader.position + chunkLength).coerceAtMost(bytes.size)

            if (chunkId != "MTrk") {
                reader.position = trackEnd
                continue
            }

            var currentTick = 0L
            var runningStatus = 0

            while (reader.position < trackEnd) {
                val delta = reader.readVarLen(trackEnd)
                currentTick += delta

                if (reader.position >= trackEnd) break

                val peek = reader.peekByte()
                val status: Int
                if (peek >= 0x80) {
                    status = reader.readUInt8()
                    if (status < 0xF0) {
                        runningStatus = status
                    }
                } else {
                    if (runningStatus == 0) {
                        // ランニングステータス不正時はスキップ
                        reader.readUInt8()
                        continue
                    }
                    status = runningStatus
                }

                when {
                    status == 0xFF -> {
                        // Meta event
                        if (reader.position >= trackEnd) break
                        val metaType = reader.readUInt8()
                        val metaLength = reader.readVarLen(trackEnd).toInt()
                        val dataEnd = (reader.position + metaLength).coerceAtMost(trackEnd)

                        when (metaType) {
                            0x51 -> {
                                // Set Tempo: 3 bytes (microseconds per quarter note)
                                if (dataEnd - reader.position >= 3) {
                                    val b0 = reader.readUInt8()
                                    val b1 = reader.readUInt8()
                                    val b2 = reader.readUInt8()
                                    val microsPerQuarter = ((b0 shl 16) or (b1 shl 8) or b2).toLong()
                                        .coerceAtLeast(1L)
                                    rawEvents.add(
                                        RawEvent(
                                            tick = currentTick,
                                            orderIndex = orderCounter++,
                                            trackIndex = trackIndex,
                                            data = ByteArray(0),
                                            tempoMicrosPerQuarter = microsPerQuarter
                                        )
                                    )
                                }
                            }
                            0x2F -> {
                                // End of Track
                                reader.position = trackEnd
                                break
                            }
                        }
                        reader.position = dataEnd
                    }

                    status == 0xF0 || status == 0xF7 -> {
                        // SysEx event（長さ分スキップ）
                        val sysexLength = reader.readVarLen(trackEnd).toInt()
                        reader.position = (reader.position + sysexLength).coerceAtMost(trackEnd)
                        runningStatus = 0
                    }

                    status in 0x80..0xEF -> {
                        val messageType = status and 0xF0
                        val dataByteCount = when (messageType) {
                            0xC0, 0xD0 -> 1 // Program Change / Channel Pressure
                            else -> 2       // Note Off, Note On, Poly Pressure, CC, Pitch Bend
                        }
                        if (reader.position + dataByteCount > trackEnd) {
                            reader.position = trackEnd
                            break
                        }
                        val msg = ByteArray(1 + dataByteCount)
                        msg[0] = status.toByte()
                        for (i in 0 until dataByteCount) {
                            msg[1 + i] = reader.readUInt8().toByte()
                        }

                        // Note On velocity 0 は Note Off として扱えるが、標準規格通りそのまま送信してもOK
                        rawEvents.add(
                            RawEvent(
                                tick = currentTick,
                                orderIndex = orderCounter++,
                                trackIndex = trackIndex,
                                data = msg,
                                tempoMicrosPerQuarter = null
                            )
                        )
                    }

                    else -> {
                        // その他のシステムメッセージはスキップ
                        reader.position = (reader.position + 1).coerceAtMost(trackEnd)
                    }
                }
            }

            reader.position = trackEnd
        }

        // tick順、同一tick内ではテンポ変更イベントを先に処理
        rawEvents.sortWith(
            compareBy<RawEvent> { it.tick }
                .thenBy { if (it.tempoMicrosPerQuarter != null) 0 else 1 }
                .thenBy { it.orderIndex }
        )

        var currentTempo = DEFAULT_TEMPO_MICROS
        var lastTick = 0L
        var currentTimeMicros = 0.0
        val timedEvents = ArrayList<TimedMidiEvent>(rawEvents.size)
        val activeChannels = sortedSetOf<Int>()

        for (raw in rawEvents) {
            val deltaTicks = (raw.tick - lastTick).coerceAtLeast(0L)
            if (deltaTicks > 0L) {
                currentTimeMicros += if (smpteTicksPerSecond != null) {
                    (deltaTicks.toDouble() / smpteTicksPerSecond) * 1_000_000.0
                } else {
                    (deltaTicks.toDouble() * currentTempo.toDouble()) / ticksPerQuarterNote.toDouble()
                }
                lastTick = raw.tick
            }

            if (raw.tempoMicrosPerQuarter != null) {
                currentTempo = raw.tempoMicrosPerQuarter
            } else if (raw.data.isNotEmpty()) {
                val status = raw.data[0].toInt() and 0xFF
                if (status in 0x80..0xEF) {
                    activeChannels.add(status and 0x0F)
                }
            }

            timedEvents.add(
                TimedMidiEvent(
                    tick = raw.tick,
                    timeMicros = currentTimeMicros.roundToLong(),
                    orderIndex = raw.orderIndex,
                    trackIndex = raw.trackIndex,
                    data = raw.data,
                    tempoMicrosPerQuarter = raw.tempoMicrosPerQuarter
                )
            )
        }

        val initialTempoEvent = timedEvents.firstOrNull { it.isMetaTempo && it.tick == 0L }
            ?: timedEvents.firstOrNull { it.isMetaTempo }
        val initialBpm = 60_000_000.0 / (initialTempoEvent?.tempoMicrosPerQuarter ?: DEFAULT_TEMPO_MICROS).toDouble()
        val durationMicros = timedEvents.lastOrNull()?.timeMicros ?: 0L

        return MidiSong(
            fileName = fileName,
            format = format,
            trackCount = numTracks,
            ticksPerQuarterNote = ticksPerQuarterNote,
            durationMicros = durationMicros,
            initialBpm = initialBpm,
            events = timedEvents,
            activeChannels = activeChannels
        )
    }

    private fun readAllBytes(input: InputStream): ByteArray {
        val buffer = ByteArrayOutputStream()
        val data = ByteArray(8192)
        var read: Int
        while (input.read(data).also { read = it } != -1) {
            buffer.write(data, 0, read)
        }
        return buffer.toByteArray()
    }

    private data class RawEvent(
        val tick: Long,
        val orderIndex: Int,
        val trackIndex: Int,
        val data: ByteArray,
        val tempoMicrosPerQuarter: Long?
    )

    private class ByteReader(private val data: ByteArray) {
        var position: Int = 0

        fun hasRemaining(count: Int): Boolean = position + count <= data.size

        fun skip(count: Int) {
            position = (position + count).coerceAtMost(data.size)
        }

        fun peekByte(): Int = data[position].toInt() and 0xFF

        fun readUInt8(): Int {
            val value = data[position].toInt() and 0xFF
            position += 1
            return value
        }

        fun readUInt16(): Int {
            val b0 = readUInt8()
            val b1 = readUInt8()
            return (b0 shl 8) or b1
        }

        fun readInt32(): Int {
            val b0 = readUInt8()
            val b1 = readUInt8()
            val b2 = readUInt8()
            val b3 = readUInt8()
            return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }

        fun readAscii(length: Int): String {
            val str = String(data, position, length, Charsets.US_ASCII)
            position += length
            return str
        }

        fun readVarLen(limit: Int): Long {
            var value = 0L
            var count = 0
            while (position < limit && count < 4) {
                val b = readUInt8()
                value = (value shl 7) or (b and 0x7F).toLong()
                count++
                if ((b and 0x80) == 0) break
            }
            return value
        }
    }
}
