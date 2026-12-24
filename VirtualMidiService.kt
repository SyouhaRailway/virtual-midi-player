package com.example.virtualmidiplayer.midi

import android.media.midi.MidiDeviceService
import android.media.midi.MidiDeviceStatus
import android.media.midi.MidiReceiver

/**
 * Androidシステム上に仮想MIDI出力ポート ("Virtual MIDI Out") を公開するサービス。
 *
 * SoundFont Pro などの受信アプリは、このサービスが公開する Output Port を
 * 「MIDI Inputs」一覧から検出し、接続してMIDIデータを受信します。
 */
class VirtualMidiService : MidiDeviceService() {

    override fun onCreate() {
        super.onCreate()
        VirtualMidiBus.attachService(this)
    }

    override fun onGetInputPortReceivers(): Array<MidiReceiver> {
        // このアプリはMIDI信号を送信専用で公開するため、入力ポートは空を返す
        return emptyArray()
    }

    override fun onDeviceStatusChanged(status: MidiDeviceStatus) {
        super.onDeviceStatusChanged(status)
        // Output Port 0 に接続中の外部アプリ数をリアルタイム反映
        val openCount = try {
            status.getOutputPortOpenCount(0)
        } catch (_: Exception) {
            0
        }
        VirtualMidiBus.updateReceiverCount(openCount)
    }

    override fun onClose() {
        VirtualMidiBus.detachService(this)
        super.onClose()
    }

    override fun onDestroy() {
        VirtualMidiBus.detachService(this)
        super.onDestroy()
    }
}
