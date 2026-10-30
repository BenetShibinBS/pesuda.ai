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
object BrandArtwork {
    private var cached:Bitmap?=null
    fun bitmap(context:Context):Bitmap=cached?:BitmapFactory.decodeResource(context.resources,R.drawable.flowtype_brand).also{cached=it}
    fun draw(canvas:Canvas,context:Context,bounds:RectF,paint:Paint){
        val state=canvas.save();val clip=Path().apply{addRoundRect(bounds,bounds.width()*.23f,bounds.height()*.23f,Path.Direction.CW)}
        canvas.clipPath(clip);paint.shader=null;paint.style=Paint.Style.FILL;paint.color=Color.WHITE
        canvas.drawBitmap(bitmap(context),null,bounds,paint);canvas.restoreToCount(state)
    }
}
/** Resolution-independent floating mark; avoid resampling the bitmap's baked rim. */
object FloatingMicArtwork {
    fun draw(canvas:Canvas,bounds:RectF,paint:Paint){
        val cx=bounds.centerX();val cy=bounds.centerY();val r=minOf(bounds.width(),bounds.height())*.415f
        if(r<=0)return
        val unit=r/20f
        paint.reset();paint.isAntiAlias=true;paint.isDither=true
        // Keep the soft shadow fully inside the transparent overlay window.
        paint.shader=RadialGradient(cx,cy+unit,r*1.10f,intArrayOf(Color.argb(40,8,25,17),Color.TRANSPARENT),floatArrayOf(.88f,1f),Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy+unit,r*1.10f,paint)
        paint.shader=LinearGradient(cx-r*.6f,cy-r,cx+r*.5f,cy+r,intArrayOf(Color.rgb(111,151,131),Color.rgb(53,94,72),Color.rgb(19,46,33)),floatArrayOf(0f,.48f,1f),Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy,r,paint)
        paint.shader=RadialGradient(cx-r*.48f,cy-r*.66f,r*1.45f,intArrayOf(Color.argb(42,238,255,245),Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy,r,paint)
        paint.shader=null;paint.style=Paint.Style.STROKE;paint.strokeWidth=(r*.018f).coerceAtLeast(.6f)
        paint.color=Color.argb(95,199,225,207)
        canvas.drawCircle(cx,cy,r-paint.strokeWidth/2,paint)
        paint.strokeWidth=.65f*unit;paint.strokeCap=Paint.Cap.ROUND;paint.color=Color.argb(37,231,249,239)
        canvas.drawArc(cx-r*.80f,cy-r*.82f,cx+r*.80f,cy+r*.80f,218f,88f,false,paint)
        paint.style=Paint.Style.FILL;paint.color=Color.WHITE
        paint.shader=LinearGradient(cx,cy-12f*unit,cx,cy+13f*unit,Color.rgb(253,255,251),Color.rgb(218,235,223),Shader.TileMode.CLAMP)
        canvas.drawRoundRect(cx-3.4f*unit,cy-11.7f*unit,cx+3.4f*unit,cy+2.9f*unit,3.4f*unit,3.4f*unit,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=1.65f*unit;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND
        canvas.drawArc(cx-6.5f*unit,cy-4.5f*unit,cx+6.5f*unit,cy+7.4f*unit,0f,180f,false,paint)
        canvas.drawLine(cx,cy+7.4f*unit,cx,cy+12.2f*unit,paint)
        canvas.drawLine(cx-3.1f*unit,cy+12.2f*unit,cx+3.1f*unit,cy+12.2f*unit,paint)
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
