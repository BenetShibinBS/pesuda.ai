package com.flowtype.app

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable

/** Quiet, size-cached artwork used only by the Home/Settings launcher. */
internal class HomeAmbientBackdrop(context:Context):Drawable(){
    private val density=context.resources.displayMetrics.density
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val topShape=Path()
    private val bottomShape=Path()
    private var topWash:Shader?=null
    private var bottomWash:Shader?=null
    private var opacity=255
    override fun onBoundsChange(bounds:Rect){
        val w=bounds.width().toFloat();val h=bounds.height().toFloat()
        if(w<=0||h<=0)return
        val radius=minOf(w*.90f,360*density)
        topWash=RadialGradient(w*.96f,28*density,radius,cornerColor,Color.TRANSPARENT,Shader.TileMode.CLAMP)
        bottomWash=RadialGradient(w*.03f,h-28*density,minOf(w*.85f,300*density),cornerColor,Color.TRANSPARENT,Shader.TileMode.CLAMP)
        topShape.rewind();topShape.moveTo(w*.57f,0f)
        topShape.cubicTo(w*.51f,70*density,w*.96f,122*density,w,204*density)
        topShape.lineTo(w,0f);topShape.close()
        bottomShape.rewind();bottomShape.moveTo(0f,h-190*density)
        bottomShape.cubicTo(w*.20f,h-175*density,w*.34f,h-42*density,w*.61f,h)
        bottomShape.lineTo(0f,h);bottomShape.close()
    }
    override fun draw(canvas:Canvas){
        val saved=canvas.save();canvas.translate(bounds.left.toFloat(),bounds.top.toFloat())
        val w=bounds.width().toFloat();val h=bounds.height().toFloat()
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=baseColor;paint.alpha=opacity
        canvas.drawRect(0f,0f,w,h,paint)
        paint.shader=topWash;canvas.drawRect(0f,0f,w,h,paint)
        paint.shader=bottomWash;canvas.drawRect(0f,0f,w,h,paint)
        paint.shader=null;paint.color=cornerColor;paint.alpha=opacity/3
        canvas.drawPath(topShape,paint);canvas.drawPath(bottomShape,paint)
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
    companion object{
        val baseColor get()=if(VoiceColors.dark)Color.rgb(36,50,41)else Color.rgb(243,247,240)
        val cornerColor get()=if(VoiceColors.dark)Color.rgb(47,71,55)else Color.rgb(231,239,226)
        val recordingColor get()=if(VoiceColors.dark)Color.rgb(49,70,55)else Color.rgb(252,253,250)
        val badgeColor get()=if(VoiceColors.dark)Color.rgb(54,77,61)else Color.rgb(227,237,222)
    }
}

internal class SettingsGroupBadge(context:Context,kind:String,ink:Int):Drawable(){
    private val size=context.dip(24)
    private val inset=context.dip(4)
    private val radius=context.dip(7).toFloat()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=HomeAmbientBackdrop.badgeColor}
    private val icon=HomeSettingsIcon(kind,context.dip(16),ink)
    override fun getIntrinsicWidth()=size
    override fun getIntrinsicHeight()=size
    override fun draw(canvas:Canvas){
        canvas.drawRoundRect(bounds.left.toFloat(),bounds.top.toFloat(),bounds.right.toFloat(),bounds.bottom.toFloat(),radius,radius,paint)
        icon.setBounds(bounds.left+inset,bounds.top+inset,bounds.right-inset,bounds.bottom-inset);icon.draw(canvas)
    }
    override fun setAlpha(alpha:Int){paint.alpha=alpha;icon.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;icon.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}

internal class SettingsGroupDivider(context:Context):Drawable(){
    private val inset=context.dip(4).toFloat()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=VoiceColors.border;alpha=125;strokeWidth=context.dip(1).toFloat()}
    override fun draw(canvas:Canvas){canvas.drawLine(bounds.left+inset,bounds.top+1f,bounds.right-inset,bounds.top+1f,paint)}
    override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
