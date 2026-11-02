package com.flowtype.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.io.File
import java.util.concurrent.Executors

class VoiceImeService : InputMethodService() {
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var client: DictationClient? = null
    private var recorder: MediaRecorder? = null
    private var live:LiveDictationCapture?=null
    private var recordingFile: File? = null
    private var generation = 0
    private var busy = false
    private var blocked = false
    private var result: Dictation? = null
    private var selectedText = ""
    private var style = "clean"
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var record: Button
    private lateinit var insert: Button
    private val stopAtLimit = Runnable { finishRecording() }
    override fun onCreateInputView(): View {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 12, 16, 12); setBackgroundColor(VoiceColors.body) }
        fun text(value: String, size: Float) = TextView(this).apply { text = value; textSize = size; setTextColor(VoiceColors.ink); layout.addView(this) }
        fun button(value: String, action: () -> Unit) = voiceButton(this,value,value == "● Record" || value == "Insert text",action).also { layout.addView(it,LinearLayout.LayoutParams(-1,dip(48)).apply { setMargins(0,dip(4),0,dip(4)) }) }
        text("PESUDA.AI", 20f).apply { text = pesudaWordmark() }
        status = text("Tap to dictate · 60 seconds max", 12f)
        val styles = Spinner(this).apply { adapter = ArrayAdapter(this@VoiceImeService, android.R.layout.simple_spinner_dropdown_item, arrayOf("Clean English", "Faithful English", "Professional English")) }
        styles.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) { style = arrayOf("clean", "verbatim", "professional")[position] }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }; layout.addView(styles)
        record = button("● Record") { if (recorder == null && live==null) startRecording() else finishRecording() }
        preview = text("Your transcript appears here.", 16f).apply { maxLines = 4; minHeight = 60 }
        insert = button("Insert text") {
            if (!blocked && selectedText.isNotBlank() && isInputViewShown) {
                val committed = currentInputConnection?.commitText(selectedText, 1) == true
                if (committed) { wipeResult(); status.text = "Inserted." } else status.text = "Tap a text field and try again."
            }
        }
        val row = LinearLayout(this)
        fun key(label: String, action: () -> Unit) { row.addView(Button(this).apply { text = label; setOnClickListener { action() } }, LinearLayout.LayoutParams(0, (48 * resources.displayMetrics.density).toInt(), 1f)) }
        key("🌐") { if (Build.VERSION.SDK_INT >= 28) switchToNextInputMethod(false) else (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showInputMethodPicker() }; key("Space") { currentInputConnection?.commitText(" ", 1) }
        key("⌫") { currentInputConnection?.deleteSurroundingTextInCodePoints(1, 0) }
        key("Enter") { sendDefaultEditorAction(true) }
        layout.addView(row)
        button("Settings / permission") { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        updateControls(); return layout
    }
    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting); cancelSession()
        val type = info?.inputType ?: InputType.TYPE_NULL
        val variation = type and InputType.TYPE_MASK_VARIATION
        val clazz = type and InputType.TYPE_MASK_CLASS
        blocked = type == InputType.TYPE_NULL || (clazz == InputType.TYPE_CLASS_TEXT && variation in setOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
            (clazz == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) || ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
        if (::status.isInitialized) { status.text = if (blocked) "Voice disabled in password/private fields." else "Tap to dictate · 60 seconds max"; updateControls() }
    }
    private fun startRecording() {
        if (busy || blocked) return
        val settings = Settings(this)
        if (!settings.consent || !settings.credentialReady || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { status.text = "Open PESUDA.AI: finish sign-in/setup, accept cloud processing and grant microphone permission."; return }
        wipeResult()
        if(settings.cloudMode&&settings.liveMode){startLive(settings);return}
        val file = File.createTempFile("dictation-", ".m4a", cacheDir); recordingFile = file
        try {
            @Suppress("DEPRECATION")
            val capture = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            recorder = capture
            capture.setAudioSource(MediaRecorder.AudioSource.MIC); capture.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            capture.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); capture.setAudioSamplingRate(44100); capture.setAudioEncodingBitRate(64000)
            capture.setOutputFile(file.absolutePath); capture.prepare(); capture.start()
            status.text = "Listening… tap Stop when ready."; record.text = "■ Stop & transcribe"
            main.postDelayed(stopAtLimit, 60000)
        } catch (_: Exception) { cancelSession(); status.text = "Microphone unavailable. Check permission or another recording app." }
    }
    private fun finishRecording() {
        live?.let{request->main.removeCallbacks(stopAtLimit);busy=true;record.text="● Record";updateControls();status.text="Finishing live speech…";request.finish();return}
        val capture = recorder ?: return
        main.removeCallbacks(stopAtLimit)
        var valid = true
        try { capture.stop() } catch (_: Exception) { valid = false } finally { capture.release(); recorder = null }
        val file = recordingFile; recordingFile = null; record.text = "● Record"
        if (!valid || file == null) { file?.delete(); status.text = "Recording too short. Please try again."; return }
        busy = true; updateControls(); status.text = "Converting speech to grammatical English…"
        val session = generation; val chosenStyle = style
        val requestClient = DictationClient(); client = requestClient
        executor.execute {
            try {
                var provisional = ""
                val response = requestClient.transcribe(file, Settings(this), chosenStyle) { stage, delta ->
                    if (stage == "delta") { provisional += delta ?: ""; require(provisional.length <= 24000) { "Preview too long." } }
                    val snapshot = provisional
                    main.post {
                        if (session == generation && isInputViewShown) {
                            if (stage == "delta") preview.text = snapshot
                            status.text = when (stage) { "transcribing" -> "Recognizing speech…"; "writing" -> "Writing natural English…"; else -> "English preview arriving… wait before inserting." }
                        }
                    }
                }
                main.post {
                    if (session == generation && isInputViewShown) {
                        result = response; selectedText = response.text; preview.text = selectedText; busy = false; updateControls()
                        status.text = (if (response.demo) "DEMO: fixed sample, not your audio. " else "Review, then insert. ") + response.warning
                    }
                }
            } catch (e: Exception) { main.post { if (session == generation) { busy = false; wipeResult(); updateControls(); status.text = e.message ?: "Connection failed. Try again." } } }
            finally { file.delete() }
        }
    }
    private fun startLive(settings:Settings){
        val session=generation;val provisional=StringBuilder();status.text="Connecting live speech…";record.text="■ Stop & transcribe"
        lateinit var request:LiveDictationCapture
        request=LiveDictationCapture(this,settings,style,{main.post{if(session==generation&&live===request){status.text=if(request.isReady)"Listening live… tap Stop when ready."else"Listening… connecting to cloud";main.postDelayed(stopAtLimit,60000)}}},{stage,delta->
            if(stage=="writing")provisional.setLength(0)
            if(stage=="delta")provisional.append(delta?:"")
            val snapshot=provisional.toString()
            main.post{if(session==generation&&live===request&&isInputViewShown){if(stage=="transcript")preview.text=delta?:"" else if(stage=="delta")preview.text=snapshot else if(stage=="writing")preview.text="";status.text=when(stage){"connected"->if(busy)"Finishing live speech…"else"Listening live… tap Stop when ready.";"transcript"->"Live transcript · keep speaking";"writing"->"Writing natural English…";else->"English preview arriving… wait before inserting."}}}
        },{response->main.post{if(session==generation&&live===request&&isInputViewShown){live=null;result=response;selectedText=response.text;preview.text=selectedText;busy=false;record.text="● Record";updateControls();status.text="Review, then insert."}}},{message->main.post{if(session==generation&&live===request){live=null;main.removeCallbacks(stopAtLimit);busy=false;record.text="● Record";wipeResult();status.text=message}}})
        live=request;request.start()
    }
    private fun updateControls() { if (::record.isInitialized) { record.isEnabled = !busy && !blocked; insert.isEnabled = !blocked && !busy && selectedText.isNotBlank() } }
    private fun wipeResult() { result = null; selectedText = ""; if (::preview.isInitialized) preview.text = "Your transcript appears here."; updateControls() }
    private fun cancelSession() {
        generation++; main.removeCallbacks(stopAtLimit);live?.cancel();live=null;client?.cancel(); client = null
        recorder?.let { try { it.stop() } catch (_: Exception) {} finally { it.release() } }; recorder = null
        recordingFile?.delete(); recordingFile = null; busy = false; wipeResult()
        if (::record.isInitialized) record.text = "● Record"
    }
    override fun onFinishInputView(finishingInput: Boolean) { cancelSession(); super.onFinishInputView(finishingInput) }
    override fun onWindowHidden() { cancelSession(); super.onWindowHidden() }
    override fun onFinishInput() { cancelSession(); super.onFinishInput() }
    override fun onDestroy() { cancelSession(); executor.shutdownNow(); super.onDestroy() }
}
