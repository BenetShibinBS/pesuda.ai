package com.flowtype.app

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View

object VoiceColors {
    val dark:Boolean get()=Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK==Configuration.UI_MODE_NIGHT_YES
    private fun color(light:Int,night:Int)=if(dark)night else light
    val outer get()=color(Color.rgb(238,243,239),Color.rgb(32,43,38))
    val body get()=color(Color.rgb(248,250,247),Color.rgb(38,49,44))
    val border get()=color(Color.rgb(213,223,214),Color.rgb(83,102,90))
    val accent get()=color(Color.rgb(35,59,47),Color.rgb(209,223,211))
    val onAccent get()=color(Color.WHITE,Color.rgb(35,57,44))
    val ink get()=color(Color.rgb(32,49,42),Color.rgb(237,244,238))
    val muted get()=color(Color.rgb(101,119,108),Color.rgb(183,199,189))
    val secondary get()=color(Color.rgb(233,239,234),Color.rgb(53,71,61))
    val mist get()=color(Color.rgb(175,200,184),Color.rgb(73,99,84))
    val blush get()=color(Color.rgb(232,214,206),Color.rgb(89,70,63))
}
fun pesudaWordmark():CharSequence=android.text.SpannableString("PESUDA.AI").apply{
    setSpan(android.text.style.TypefaceSpan("sans-serif-medium"),0,6,0)
    setSpan(android.text.style.RelativeSizeSpan(.8f),6,9,0)
    setSpan(android.text.style.ForegroundColorSpan(VoiceColors.accent),6,9,0)
}
object BrandArtwork {
    private var cached:Bitmap?=null
    fun bitmap(context:Context):Bitmap=cached?:BitmapFactory.decodeResource(context.resources,R.drawable.flowtype_brand).also{cached=it}
    fun draw(canvas:Canvas,context:Context,bounds:RectF,paint:Paint){
        val state=canvas.save();val clip=Path().apply{addRoundRect(bounds,bounds.width()*.23f,bounds.height()*.23f,Path.Direction.CW)}
        canvas.clipPath(clip);paint.shader=null;paint.style=Paint.Style.FILL;paint.color=Color.WHITE
        canvas.drawBitmap(bitmap(context),null,bounds,paint);canvas.restoreToCount(state)
    }
}
/** Native vector geometry matches the scalable PESUDA.AI speech/waveform mark. */
object FloatingMicArtwork {
    fun draw(canvas:Canvas,bounds:RectF,paint:Paint){
        if(bounds.isEmpty)return
        val state=canvas.save();canvas.translate(bounds.left,bounds.top);canvas.scale(bounds.width()/64f,bounds.height()/64f)
        paint.reset();paint.isAntiAlias=true;paint.color=Color.rgb(53,95,76)
        canvas.drawRoundRect(4f,4f,60f,60f,16f,16f,paint)
        paint.color=Color.WHITE;canvas.drawRoundRect(14f,15f,50f,43f,10f,10f,paint)
        val tail=Path().apply{moveTo(17f,34f);lineTo(17f,49f);lineTo(30f,40f);close()};canvas.drawPath(tail,paint)
        paint.color=Color.rgb(53,95,76)
        canvas.drawRoundRect(22f,26f,26f,34f,2f,2f,paint);canvas.drawRoundRect(30f,22f,34f,36f,2f,2f,paint)
        paint.color=Color.rgb(145,174,154);canvas.drawRoundRect(38f,25f,42f,34f,2f,2f,paint)
        canvas.restoreToCount(state)
        paint.reset();paint.isAntiAlias=true
    }
}
class SageBackdrop:Drawable(){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas:Canvas){
        val w=bounds.width().toFloat();val h=bounds.height().toFloat();if(w<=0||h<=0)return
        canvas.drawColor(VoiceColors.outer)
        paint.shader=RadialGradient(w*.04f,0f,maxOf(w,h)*.67f,intArrayOf(VoiceColors.mist,Color.TRANSPARENT),null,Shader.TileMode.CLAMP);canvas.drawRect(bounds,paint)
        paint.shader=RadialGradient(w,h,maxOf(w,h)*.55f,intArrayOf(VoiceColors.blush,Color.TRANSPARENT),null,Shader.TileMode.CLAMP);canvas.drawRect(bounds,paint);paint.shader=null
    }
    override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.OPAQUE
}
class SageHero(context:Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    override fun onDraw(canvas:Canvas){
        val x=width/2f;val y=height/2f;val radius=context.dip(75).toFloat()
        paint.shader=RadialGradient(x,y,radius,intArrayOf(VoiceColors.mist,Color.TRANSPARENT),null,Shader.TileMode.CLAMP);canvas.drawCircle(x,y,radius,paint);paint.shader=null
        val half=context.dip(34).toFloat();BrandArtwork.draw(canvas,context,RectF(x-half,y-half,x+half,y+half),paint)
    }
}
@Suppress("DEPRECATION") fun applyVoiceSystemBars(activity:Activity){
    activity.window.statusBarColor=VoiceColors.outer;activity.window.navigationBarColor=VoiceColors.body
    activity.window.decorView.systemUiVisibility=if(VoiceColors.dark)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
}
