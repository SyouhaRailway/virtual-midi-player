# Virtual MIDI Player (Android)

端末内の MIDI ファイル（`.mid`）を読み込み、Android MIDI API の `MidiDeviceService` で公開した仮想MIDI出力ポート（`Virtual MIDI Out`）経由で SoundFont Pro などの外部アプリへMIDI信号を送信するアプリです。

## 初心者向け：APK の作り方（2つの方法）

### 方法A：GitHub にアップロードして自動で APK を作る（パソコンに Android Studio 不要！）
1. GitHub（無料）で新しいリポジトリを作成します。
2. このフォルダの中身（`.github` フォルダを含むすべて）をアップロードします。
3. 上部メニューの **「Actions」** タブを開き、**「Build Android APK」** が完了するのを待ちます（緑のチェックマーク）。
4. 完了した実行をクリックし、下の **「Artifacts」→ `VirtualMidiPlayer-debug-apk`** をクリックすると `.apk`（ZIP入り）がダウンロードできます。

### 方法B：Android Studio で開いて APK を作る
1. Android Studio を開き、**Open** からこの `VirtualMidiPlayer` フォルダを選びます。
2. 初回は右下の Gradle Sync が自動で終わるまで数分待ちます。
3. 上部メニューの **Build → Build Bundle(s) / APK(s) → Build APK(s)** をクリックします。
4. 完成した APK は `app/build/outputs/apk/debug/app-debug.apk` に保存されます。

## SoundFont Pro との接続テスト手順
1. スマホに `app-debug.apk` をインストールして **Virtual MIDI Player** を一度起動します。
2. **SoundFont Pro** を起動し、設定（MIDI設定）から **「MIDI Inputs」** を開きます。
3. 一覧に表示される **「Virtual MIDI Player」 / 「Virtual MIDI Out」** をオン（選択）にします。
4. 画面分割（マルチウィンドウ）またはアプリ切り替えで **Virtual MIDI Player** を開きます。
5. 右上のバッジが緑色の **「接続済み (1)」** に変わっていれば接続成功です！
6. **「MIDIファイル (.mid) を選択」** から任意の `.mid` を選び、再生ボタンを押してください。
