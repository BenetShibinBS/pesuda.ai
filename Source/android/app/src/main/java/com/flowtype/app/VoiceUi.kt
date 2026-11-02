package com.flowtype.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.sqrt

fun Context.dip(value: Int) = (value * resources.displayMetrics.density).toInt()
fun voiceBackground(context: Context, color: Int, radius: Int = 26, stroke: Boolean = false) = GradientDrawable().apply {
    setColor(color); cornerRadius = context.dip(radius).toFloat(); if (stroke) setStroke(context.dip(1),VoiceColors.border)
}
fun voiceButton(context: Context, value: String, primary: Boolean = false, action: () -> Unit) = Button(context).apply {
    text = value; isAllCaps = false; textSize = 16f; setTextColor(if (primary) VoiceColors.onAccent else VoiceColors.ink)
    typeface = Typeface.create(if(primary)"sans-serif-medium" else "sans-serif",Typeface.NORMAL); minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
    setPadding(context.dip(20),context.dip(10),context.dip(20),context.dip(10))
    background = RippleDrawable(ColorStateList.valueOf(Color.argb(40,101,119,108)),GlossVoiceSurface(context,if(primary)VoiceColors.accent else VoiceColors.secondary,40),null)
    setOnClickListener { action() }
}
class RoundVoiceAction(context: Context, private val glyph: String, primary: Boolean = false, private val visualInsetDp:Int=0): View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = if(primary) VoiceColors.accent else VoiceColors.secondary
    private val glyphInk = if(primary) VoiceColors.onAccent else VoiceColors.ink
    init { isClickable = true; isFocusable = true; contentDescription = if(glyph=="check") "Stop recording and convert to English" else if(glyph=="mic") "Start voice dictation" else "Cancel and close" }
    override fun onDraw(canvas: Canvas) {
        val cx=width/2f; val cy=height/2f; val visualSize=(minOf(width,height)-2*context.dip(visualInsetDp)).coerceAtLeast(1); val unit=visualSize/40f
        if(glyph=="mic"){val half=visualSize/2f;FloatingMicArtwork.draw(canvas,RectF(cx-half,cy-half,cx+half,cy+half),paint);return}
        paint.style=Paint.Style.FILL;paint.color=fill
        val top=Color.rgb((Color.red(fill)*.91f+255*.09f).toInt(),(Color.green(fill)*.91f+255*.09f).toInt(),(Color.blue(fill)*.91f+255*.09f).toInt())
        paint.shader=LinearGradient(0f,cy-visualSize/2,0f,cy+visualSize/2,top,fill,Shader.TileMode.CLAMP);canvas.drawCircle(cx,cy,visualSize/2f,paint);paint.shader=null
        paint.color=glyphInk; paint.strokeWidth=2.8f*unit; paint.strokeCap=Paint.Cap.ROUND; paint.strokeJoin=Paint.Join.ROUND; paint.style=Paint.Style.STROKE
        if(glyph=="check") {
            val path=Path(); path.moveTo(cx-10*unit,cy); path.lineTo(cx-3*unit,cy+7*unit); path.lineTo(cx+12*unit,cy-9*unit); canvas.drawPath(path,paint)
        } else if(glyph=="mic") {
            canvas.drawRoundRect(cx-4*unit,cy-13*unit,cx+4*unit,cy+3*unit,4*unit,4*unit,paint)
            canvas.drawArc(cx-9*unit,cy-7*unit,cx+9*unit,cy+11*unit,0f,180f,false,paint); canvas.drawLine(cx,cy+11*unit,cx,cy+16*unit,paint)
        } else {
            canvas.drawLine(cx-9*unit,cy-9*unit,cx+9*unit,cy+9*unit,paint); canvas.drawLine(cx+9*unit,cy-9*unit,cx-9*unit,cy+9*unit,paint)
        }
    }
}
class LiveWaveView(context: Context): View(context) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=VoiceColors.accent }
    private val profile=floatArrayOf(.22f,.35f,.5f,.7f,.9f,1f,.9f,.7f,.5f,.35f,.22f)
    var amplitude=0f; set(value) { field=value.coerceIn(0f,1f); invalidate() }
    override fun onDraw(canvas: Canvas) {
        val gap=width/(profile.size+1f); val bar=minOf(context.dip(4).toFloat(),gap*.42f); val level=sqrt(amplitude)*.9f
        for(i in profile.indices) { val h=context.dip(4)+height*.60f*level*profile[i]; val x=gap*(i+1); canvas.drawRoundRect(x-bar/2,height/2-h/2,x+bar/2,height/2+h/2,bar,bar,paint) }
    }
}
class RecordingPill(context: Context, cancel: () -> Unit, finish: () -> Unit): LinearLayout(context) {
    val wave=LiveWaveView(context)
    val caption=TextView(context).apply { text="Listening"; textSize=10f;maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END; gravity=Gravity.CENTER; setTextColor(VoiceColors.muted) }
    init {
        orientation=HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(context.dip(4),context.dip(2),context.dip(4),context.dip(2)); background=GlossVoiceSurface(context,VoiceColors.body,32)
        val left=RoundVoiceAction(context,"close",false,8);left.setOnClickListener{cancel()};addView(left,LayoutParams(context.dip(48),context.dip(48)))
        val center=LinearLayout(context).apply { orientation=VERTICAL; gravity=Gravity.CENTER }
        center.addView(wave,LayoutParams(LayoutParams.MATCH_PARENT,context.dip(18)));center.addView(caption,LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT))
        addView(center,LayoutParams(0,LayoutParams.WRAP_CONTENT,1f).apply{setMargins(context.dip(4),0,context.dip(4),0)})
        val right=RoundVoiceAction(context,"check",true,8);right.setOnClickListener{finish()};addView(right,LayoutParams(context.dip(48),context.dip(48)))
    }
}
class ToneIcon(context: Context, private val index: Int): View(context) {
    var highlighted=false;set(value){field=value;isSelected=value;invalidate()}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val cx=width/2f;val cy=height/2f;val r=minOf(width,height)*.34f
        paint.color=if(highlighted)VoiceColors.accent else VoiceColors.muted;paint.style=Paint.Style.STROKE;paint.strokeWidth=context.dip(1).toFloat()
        if(index<2){c.drawCircle(cx,cy,r,paint);c.drawArc(cx-r*.5f,cy-r*.1f,cx+r*.5f,cy+r*.6f,0f,180f,false,paint);paint.style=Paint.Style.FILL;c.drawCircle(cx-r*.35f,cy-r*.25f,context.dip(1).toFloat(),paint);c.drawCircle(cx+r*.35f,cy-r*.25f,context.dip(1).toFloat(),paint)}
        else{c.drawRoundRect(cx-r,cy-r*.55f,cx+r,cy+r*.65f,context.dip(3).toFloat(),context.dip(3).toFloat(),paint);c.drawRect(cx-r*.35f,cy-r*.9f,cx+r*.35f,cy-r*.55f,paint);c.drawLine(cx-r,cy,cx+r,cy,paint)}
    }
}
class VoiceResultCard(context:Context,close:()->Unit,edit:()->Unit,copy:()->Unit,tone:(String)->Unit,private val editable:Boolean=false,apply:(()->Unit)?=null):LinearLayout(context){
    val text:TextView=(if(editable)EditText(context).apply{
        inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO;filters=arrayOf(android.text.InputFilter.LengthFilter(24000));contentDescription="Editable English preview"
    }else TextView(context)).apply{textSize=14f;setTextColor(VoiceColors.ink);if(!editable)setTextIsSelectable(true);minLines=1;setLineSpacing(context.dip(2).toFloat(),1f);setPadding(context.dip(8),context.dip(4),context.dip(8),context.dip(4))}
    val caption=TextView(context).apply{text="English";textSize=10f;maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END;setTextColor(VoiceColors.muted);setPadding(context.dip(8),context.dip(2),context.dip(8),0);visibility=View.GONE}
    private val editButton=compactVoiceButton(context,"Edit",false,edit)
    private val copyButton=compactVoiceButton(context,if(editable)"COPY"else"Copy",!editable,copy)
    private val applyButton=compactVoiceButton(context,"APPLY",true){apply?.invoke()}.apply{visibility=View.GONE;contentDescription="Apply edited English to the original text field"}
    private val targetHint=TextView(context).apply{textSize=11f;setTextColor(VoiceColors.muted);setPadding(context.dip(8),context.dip(4),context.dip(8),context.dip(2));visibility=View.GONE;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
    private var processing=false
    private var canApply=false
    private val firstAction get()=if(editable)applyButton else editButton
    private val toneButton=compactVoiceButton(context,"Neutral ▾",false){}.apply{textSize=11f;contentDescription="Choose writing tone"}
    private val closeButton=compactVoiceButton(context,"×",false,close).apply{setPadding(0,0,0,0);textSize=20f;contentDescription="Close PESUDA.AI result"}
    private val title=TextView(context).apply{text=pesudaWordmark();textSize=13f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);setTextColor(VoiceColors.ink);gravity=Gravity.CENTER_VERTICAL;includeFontPadding=false;maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
    private val header=CompactResultHeader(context,title,toneButton,closeButton)
    private val scroll=CappedResultScroll(context).apply{addView(text)}
    private val actions=LinearLayout(context).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(context.dip(6),context.dip(2),context.dip(6),context.dip(2))}
    private val spacer=View(context)
    private var availableHeight=context.dip((resources.configuration.screenHeightDp-72).coerceAtLeast(160))
    var selectedTone="clean";private set
    init{
        orientation=VERTICAL;background=GlossVoiceSurface(context,VoiceColors.body,24);setPadding(context.dip(4),context.dip(4),context.dip(4),context.dip(4));if(editable)isFocusableInTouchMode=true
        addView(header,LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT))
        addView(caption);addView(scroll,LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT))
        addView(targetHint,LayoutParams(-1,-2))
        actions.addView(firstAction,LayoutParams(context.dip(72),context.dip(48)));actions.addView(spacer,LayoutParams(0,1,1f));actions.addView(copyButton,LayoutParams(context.dip(80),context.dip(48)));addView(actions)
        toneButton.setOnClickListener{
            val popup=PopupMenu(context,toneButton)
            listOf("Neutral" to "clean","Casual" to "casual","Formal" to "professional").forEachIndexed{index,entry->popup.menu.add(1,index,index,entry.first).apply{isCheckable=true;isChecked=selectedTone==entry.second}}
            popup.menu.setGroupCheckable(1,true,true)
            popup.setOnMenuItemClickListener{item->tone(listOf("clean","casual","professional")[item.itemId]);true};popup.show()
        };selectTone("clean")
    }
    fun adaptToArea(heightPx:Int){availableHeight=heightPx.coerceAtLeast(1)}
    override fun onMeasure(widthSpec:Int,heightSpec:Int){
        val w=MeasureSpec.getSize(widthSpec);val inner=(w-paddingLeft-paddingRight).coerceAtLeast(1)
        fun desired(button:Button,minimum:Int)=maxOf(context.dip(minimum),kotlin.math.ceil(button.paint.measureText(button.text.toString())).toInt()+context.dip(20))
        val editWidth=if(firstAction.visibility==View.GONE)0 else desired(firstAction,if(editable)72 else 64);val copyWidth=desired(copyButton,80);val rowHeight=maxOf(context.dip(48),kotlin.math.ceil(copyButton.paint.fontMetrics.descent-copyButton.paint.fontMetrics.ascent).toInt()+context.dip(14))
        val stacked=editWidth+copyWidth+actions.paddingLeft+actions.paddingRight+context.dip(4)>inner
        actions.orientation=if(stacked)VERTICAL else HORIZONTAL
        (firstAction.layoutParams as LayoutParams).apply{width=if(stacked)LayoutParams.MATCH_PARENT else editWidth;height=rowHeight}
        (copyButton.layoutParams as LayoutParams).apply{width=if(stacked)LayoutParams.MATCH_PARENT else copyWidth;height=rowHeight}
        (spacer.layoutParams as LayoutParams).apply{width=if(stacked)1 else 0;height=if(stacked)context.dip(4)else 1;weight=if(stacked)0f else 1f}
        val footer=(if(stacked)rowHeight*2+context.dip(4)else rowHeight)+actions.paddingTop+actions.paddingBottom
        val captionHeight=if(caption.visibility==View.GONE)0 else kotlin.math.ceil(caption.paint.fontMetrics.bottom-caption.paint.fontMetrics.top).toInt()+caption.paddingTop
        targetHint.measure(MeasureSpec.makeMeasureSpec(inner,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED))
        val reserve=header.heightForWidth(inner)+footer+captionHeight+(if(targetHint.visibility==View.GONE)0 else targetHint.measuredHeight)+paddingTop+paddingBottom
        val preferred=context.dip(if(resources.configuration.fontScale>1.3f)96 else 72)
        scroll.viewportLimit=minOf(preferred,(availableHeight-reserve).coerceAtLeast(context.dip(20)))
        super.onMeasure(widthSpec,heightSpec)
    }
    fun selectTone(value:String){selectedTone=value;toneButton.text=when(value){"casual"->"Casual ▾";"professional"->"Formal ▾";else->"Neutral ▾"}}
    fun applyAvailability(value:ApplyAvailability){canApply=value.available;targetHint.text=value.message;targetHint.visibility=if(editable&&!processing&&value.message.isNotBlank())View.VISIBLE else View.GONE;applyButton.visibility=if(editable&&canApply&&!processing)View.VISIBLE else View.GONE;applyButton.isEnabled=canApply&&!processing;requestLayout()}
    fun busy(value:Boolean){processing=value;copyButton.isEnabled=!value;copyButton.alpha=if(value).4f else 1f;editButton.isEnabled=!value;editButton.alpha=copyButton.alpha;toneButton.isEnabled=!value;toneButton.alpha=copyButton.alpha;caption.visibility=if(value)View.VISIBLE else View.GONE;if(editable){text.isEnabled=!value;applyAvailability(ApplyAvailability(canApply,targetHint.text.toString()))}}
}
