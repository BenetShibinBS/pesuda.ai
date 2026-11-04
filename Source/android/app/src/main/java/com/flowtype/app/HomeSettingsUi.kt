package com.flowtype.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

/** Scoped to the launcher. Recording, floating results and keyboard keep their UI. */
internal class HomeSettingsUi(private val context:Context) {
    val surface get()=if(VoiceColors.dark)VoiceColors.body else Color.WHITE
    val background get()=HomeAmbientBackdrop.baseColor
    val cornerTone get()=HomeAmbientBackdrop.cornerColor
    val recordingSurface get()=HomeAmbientBackdrop.recordingColor
    val muted get()=if(VoiceColors.dark)VoiceColors.muted else Color.rgb(92,109,98)
    val danger get()=if(VoiceColors.dark)Color.rgb(238,174,161)else Color.rgb(151,64,49)
    fun column()=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL}
    fun text(value:String,size:Float=14f,muted:Boolean=false)=TextView(context).apply{
        text=value;textSize=size;setTextColor(if(muted)this@HomeSettingsUi.muted else VoiceColors.ink)
        typeface=Typeface.create("sans-serif",Typeface.NORMAL);includeFontPadding=false
        setLineSpacing(context.dip(3).toFloat(),1f)
    }
    fun title(value:String,size:Float=28f)=text(value,size).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
    fun section(parent:LinearLayout,value:String,spaceBefore:Int=28,icon:String?=null){parent.addView(text(value.uppercase(java.util.Locale.ROOT),11f,true).apply{
        letterSpacing=.10f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        setPadding(context.dip(4),context.dip(if(icon==null)spaceBefore else (spaceBefore-8).coerceAtLeast(0)),context.dip(4),context.dip(if(icon==null)10 else 8))
        if(icon!=null){compoundDrawablePadding=context.dip(10);setCompoundDrawablesRelativeWithIntrinsicBounds(SettingsGroupBadge(context,icon,muted),null,null,null);background=SettingsGroupDivider(context)}
        if(android.os.Build.VERSION.SDK_INT>=28)isAccessibilityHeading=true
    })}
    fun separator(parent:LinearLayout){parent.addView(View(context).apply{setBackgroundColor(VoiceColors.border);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},LinearLayout.LayoutParams(-1,context.dip(1)).apply{marginStart=context.dip(44)})}
    private fun ripple(color:Int,radius:Int=14,border:Boolean=false)=RippleDrawable(
        ColorStateList.valueOf(VoiceColors.mist),voiceBackground(context,color,radius,border),null)
    fun primary(value:String,action:()->Unit)=object:Button(context){
        override fun onMeasure(widthSpec:Int,heightSpec:Int){
            val mode=MeasureSpec.getMode(widthSpec)
            val bounded=if(mode==MeasureSpec.UNSPECIFIED)widthSpec else MeasureSpec.makeMeasureSpec(minOf(MeasureSpec.getSize(widthSpec),context.dip(360)),mode)
            super.onMeasure(bounded,heightSpec)
        }
    }.apply{
        text=value;isAllCaps=false;textSize=16f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        setTextColor(VoiceColors.onAccent);background=ripple(VoiceColors.accent,16)
        minHeight=context.dip(52);minimumHeight=context.dip(52);minimumWidth=0;minWidth=0
        setPadding(context.dip(20),context.dip(14),context.dip(20),context.dip(14));setOnClickListener{action()}
    }
    fun outline(value:String,action:()->Unit)=primary(value,action).apply{
        setTextColor(VoiceColors.ink);background=ripple(surface,16,true)
    }
    // API-23 Layout constants equal the API-29 LineBreaker aliases; retain min-26 compatibility.
    @android.annotation.SuppressLint("WrongConstant")
    fun row(value:String,action:()->Unit,settingsRow:Boolean=false)=Button(context).apply{
        text=value;isAllCaps=false;textSize=if(settingsRow)15f else 14f;gravity=Gravity.START or Gravity.CENTER_VERTICAL;isSingleLine=false;maxLines=Int.MAX_VALUE;ellipsize=null
        typeface=Typeface.create(if(settingsRow)"sans-serif-medium"else"sans-serif",Typeface.NORMAL);setTextColor(VoiceColors.ink)
        if(settingsRow){breakStrategy=android.text.Layout.BREAK_STRATEGY_BALANCED;hyphenationFrequency=android.text.Layout.HYPHENATION_FREQUENCY_NORMAL}
        minHeight=context.dip(if(settingsRow)58 else 56);minimumHeight=minHeight;minimumWidth=0;minWidth=0
        setPadding(context.dip(10),context.dip(14),context.dip(10),context.dip(14))
        compoundDrawablePadding=context.dip(14)
        val destructive=value=="Sign out"||value=="Delete saved keys and sign-in"
        val color=if(destructive)danger else muted
        setCompoundDrawablesRelativeWithIntrinsicBounds(HomeSettingsIcon(iconFor(value),context.dip(20),color),null,HomeSettingsIcon("chevron",context.dip(16),color),null)
        if(destructive)setTextColor(danger)
        background=ripple(Color.TRANSPARENT,12);setOnClickListener{action()}
    }
    fun switch(value:String,checked:Boolean)=Switch(context).apply{
        text=value;textSize=15f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);setTextColor(VoiceColors.ink);isChecked=checked
        minHeight=context.dip(68);minimumHeight=context.dip(68);setPadding(context.dip(10),context.dip(14),context.dip(10),context.dip(14))
        switchPadding=context.dip(14);compoundDrawablePadding=context.dip(14)
        setCompoundDrawablesRelativeWithIntrinsicBounds(HomeSettingsIcon(if(value.startsWith("Live"))"wave"else"key",context.dip(20),muted),null,null,null)
        thumbTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(VoiceColors.accent,muted))
        trackTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(VoiceColors.mist,VoiceColors.border))
    }
    fun field(view:EditText){view.apply{
        textSize=15f;minHeight=context.dip(52);minimumHeight=context.dip(52)
        setPadding(context.dip(14),context.dip(12),context.dip(14),context.dip(12))
        background=voiceBackground(context,surface,12,true)
        highlightColor=VoiceColors.mist
        if(android.os.Build.VERSION.SDK_INT>=29)textCursorDrawable?.setTint(VoiceColors.accent)
    }}
    fun iconButton(kind:String,description:String,action:()->Unit)=ImageButton(context).apply{
        setImageDrawable(HomeSettingsIcon(kind,context.dip(22),VoiceColors.ink));contentDescription=description
        background=ripple(VoiceColors.secondary,16);setPadding(context.dip(13),context.dip(13),context.dip(13),context.dip(13))
        setOnClickListener{action()}
    }
    private fun iconFor(value:String)=when{
        value.contains("permissions")->"shield"
        value.contains("keyboard",true)->"keyboard"
        value.contains("key",true)&&!value.startsWith("Delete")->"key"
        value.startsWith("Delete")->"trash"
        value=="Sign out"->"logout"
        value.contains("settings",true)||value=="Save setup"->"settings"
        value.contains("Preview")->"eye"
        value.contains("mic",true)->"mic"
        value.contains("shortcut",true)->"wave"
        else->"cloud"
    }
}

/** Native line geometry; no icon font, downloaded artwork or bitmap density cost. */
internal class HomeSettingsIcon(private val kind:String,private val size:Int,private val ink:Int):Drawable(){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=1.65f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND;color=ink}
    private var mirror=true
    override fun isAutoMirrored()=mirror
    override fun setAutoMirrored(mirrored:Boolean){mirror=mirrored;invalidateSelf()}
    override fun onLayoutDirectionChanged(layoutDirection:Int):Boolean{invalidateSelf();return true}
    override fun getIntrinsicWidth()=size
    override fun getIntrinsicHeight()=size
    override fun draw(canvas:Canvas){
        val saved=canvas.save();canvas.translate(bounds.left.toFloat(),bounds.top.toFloat());canvas.scale(bounds.width()/24f,bounds.height()/24f)
        if(isAutoMirrored&&layoutDirection==View.LAYOUT_DIRECTION_RTL){canvas.translate(24f,0f);canvas.scale(-1f,1f)}
        fun line(vararg xy:Float){val path=Path();path.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)path.lineTo(xy[i],xy[i+1]);canvas.drawPath(path,paint)}
        when(kind){
            "account"->{canvas.drawCircle(12f,7.5f,3.5f,paint);canvas.drawArc(5f,12f,19f,25f,180f,180f,false,paint)}
            "mic"->{canvas.drawRoundRect(9f,3f,15f,14f,3f,3f,paint);canvas.drawArc(6f,6f,18f,18f,0f,180f,false,paint);line(12f,18f,12f,22f);line(8f,22f,16f,22f)}
            "wave"->{line(4f,10f,4f,14f);line(8f,6f,8f,18f);line(12f,3f,12f,21f);line(16f,7f,16f,17f);line(20f,10f,20f,14f)}
            "settings"->{canvas.drawCircle(12f,12f,7f,paint);canvas.drawCircle(12f,12f,2.5f,paint);for(i in 0..7){val a=i*Math.PI/4;line((12+7*kotlin.math.cos(a)).toFloat(),(12+7*kotlin.math.sin(a)).toFloat(),(12+10*kotlin.math.cos(a)).toFloat(),(12+10*kotlin.math.sin(a)).toFloat())}}
            "shield"->{line(12f,3f,20f,6f,19f,14f,16f,18f,12f,21f,8f,18f,5f,14f,4f,6f,12f,3f);line(8f,12f,11f,15f,16f,10f)}
            "key"->{canvas.drawCircle(8f,8f,4f,paint);line(11f,11f,20f,20f,22f,18f);line(17f,17f,19f,15f)}
            "keyboard"->{canvas.drawRoundRect(3f,5f,21f,19f,3f,3f,paint);for(y in listOf(9f,12f))for(x in listOf(7f,10f,13f,16f))line(x,y,x+.3f,y);line(8f,16f,16f,16f)}
            "eye"->{val p=Path();p.moveTo(2f,12f);p.cubicTo(7f,3f,17f,3f,22f,12f);p.cubicTo(17f,21f,7f,21f,2f,12f);canvas.drawPath(p,paint);canvas.drawCircle(12f,12f,3f,paint)}
            "logout"->{line(10f,4f,4f,4f,4f,20f,10f,20f);line(10f,12f,22f,12f);line(18f,8f,22f,12f,18f,16f)}
            "trash"->{line(4f,7f,20f,7f);line(8f,7f,8f,3f,16f,3f,16f,7f);line(6f,7f,7f,21f,17f,21f,18f,7f);line(10f,11f,10f,17f);line(14f,11f,14f,17f)}
            "back"->line(15f,5f,8f,12f,15f,19f)
            "chevron"->line(9f,6f,15f,12f,9f,18f)
            else->{canvas.drawRoundRect(3f,7f,21f,18f,5f,5f,paint);canvas.drawArc(7f,3f,17f,15f,180f,180f,false,paint)}
        }
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}

/** One readable column on phones and tablets, with fluid height and no fixed text boxes. */
internal class HomeSettingsColumn(context:Context):LinearLayout(context){
    init{orientation=VERTICAL;clipChildren=false}
    override fun onMeasure(widthSpec:Int,heightSpec:Int){
        val side=maxOf(context.dip(20),(View.MeasureSpec.getSize(widthSpec)-context.dip(560))/2)
        if(paddingLeft!=side)setPadding(side,context.dip(16),side,context.dip(24))
        super.onMeasure(widthSpec,heightSpec)
    }
}
