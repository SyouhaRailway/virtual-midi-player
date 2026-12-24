package com.example.virtualmidiplayer.midi

import android.media.midi.MidiReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.lang.ref.WeakReference

/**
 * VirtualMidiService と再生エンジン / UI をつなぐブリッジ。
 * 出力ポートの接続状況監視と MIDI バイト配列送信を一元管理します。
 */
object VirtualMidiBus {

    private val _connectionState = MutableStateFlow(MidiConnectionState())
    val connectionState: StateFlow<MidiConnectionState> = _connectionState.asStateFlow()

    @Volatile
    private var serviceRef: WeakReference<VirtualMidiService>? = null

    fun attachService(service: VirtualMidiService) {
        serviceRef = WeakReference(service)
        _connectionState.value = _connectionState.value.copy(serviceRunning = true)
    }

    fun detachService(service: VirtualMidiService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
            _connectionState.value = MidiConnectionState(
                serviceRunning = false,
                connectedReceiverCount = 0
            )
        }
    }

    fun updateReceiverCount(count: Int) {
        _connectionState.value = _connectionState.value.copy(
            serviceRunning = serviceRef?.get() != null,
            connectedReceiverCount = count.coerceAtLeast(0)
        )
    }

    /**
     * 公開中の仮想MIDI出力ポート (Output Port 0) へ MIDI メッセージを送信する
     */
    fun sendMidiMessage(bytes: ByteArray, timestampNs: Long = System.nanoTime()): Boolean {
        val service = serviceRef?.get() ?: return false
        val receivers: Array<MidiReceiver>? = try {
            service.outputPortReceivers
        } catch (_: Exception) {
            null
        }
        val outputReceiver = receivers?.firstOrNull() ?: return false
        return try {
            outputReceiver.send(bytes, 0, bytes.size, timestampNs)
            true
        } catch (_: IOException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 全16チャンネルに All Notes Off (CC #123 = 0) と Sustain Off (CC #64 = 0) を送信
     */
    fun sendAllNotesOff() {
        val now = System.nanoTime()
        for (channel in 0..15) {
            val status = (0xB0 or channel).toByte()
            // Sustain Pedal Off (CC 64)
            sendMidiMessage(byteArrayOf(status, 0x40.toByte(), 0x00.toByte()), now)
            // All Notes Off (CC 123)
            sendMidiMessage(byteArrayOf(status, 0x7B.toByte(), 0x00.toByte()), now)
        }
    }
}
