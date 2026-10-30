package com.flowtype.app
import android.app.Activity
import android.os.Bundle
import android.view.*
import android.widget.Toast
import android.widget.LinearLayout

class VoicePreviewActivity:Activity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);showResult()}
    private val panelHost by lazy{FloatingPanelHost(this,FloatingAnchor(.92f,.5f))}
    private fun showResult(){lateinit var card:VoiceResultCard
        card=VoiceResultCard(this,{finish()},{Toast.makeText(this,"Design preview only. Real results can be edited.",Toast.LENGTH_SHORT).show()},{Toast.makeText(this,"Design preview only. No text was copied.",Toast.LENGTH_SHORT).show()},{tone->card.selectTone(tone);card.text.text=when(tone){"casual"->"What should I work on next?";"professional"->"Could you please let me know which task I should start next?";else->"What should I work on after I finish this task?"}})
        card.text.text="What should I work on after I finish this task?";card.caption.text="Design preview · sample text · microphone off";val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(card);addView(voiceButton(this@VoicePreviewActivity,"Preview recorder · microphone off",false){showPill()})};panelHost.show(root,FloatingSizes.resultWidth)
    }
    private fun showPill(){val pill=RecordingPill(this,{finish()},{showResult()});pill.caption.text="Preview · mic off";pill.wave.amplitude=.4f;panelHost.show(pill,FloatingSizes.recorderWidth)}
}
