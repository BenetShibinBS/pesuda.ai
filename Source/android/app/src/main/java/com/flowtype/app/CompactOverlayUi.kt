package com.flowtype.app

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.*
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Opaque, locally drawn satin surface; no background capture or blur permission. */
class GlossVoiceSurface(private val context:Context,private val base:Int,private val radiusDp:Int,private val edged:Boolean=true):Drawable(){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity=255
    private fun blend(a:Int,b:Int,t:Float)=Color.rgb((Color.red(a)*(1-t)+Color.red(b)*t).roundToInt(),(Color.green(a)*(1-t)+Color.green(b)*t).roundToInt(),(Color.blue(a)*(1-t)+Color.blue(b)*t).roundToInt())
    override fun draw(canvas:Canvas){
        if(bounds.isEmpty)return
        val stroke=context.resources.displayMetrics.density*.65f
        val rect=RectF(bounds).apply{inset(stroke/2,stroke/2)}
        val radius=context.dip(radiusDp).toFloat()
        val lift=if(VoiceColors.dark).065f else .045f
        paint.style=Paint.Style.FILL;paint.alpha=opacity
        paint.shader=LinearGradient(0f,rect.top,0f,rect.bottom,intArrayOf(blend(base,Color.WHITE,lift),blend(base,Color.WHITE,lift*.35f),base,blend(base,Color.BLACK,.025f)),floatArrayOf(0f,.24f,.60f,1f),Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect,radius,radius,paint);paint.shader=null
        if(edged){paint.style=Paint.Style.STROKE;paint.strokeWidth=stroke;paint.color=VoiceColors.border;paint.alpha=(opacity*.72f).roundToInt();canvas.drawRoundRect(rect,radius,radius,paint)}
        paint.alpha=255;paint.style=Paint.Style.FILL
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
    override fun getOutline(outline:Outline){outline.setRoundRect(bounds,context.dip(radiusDp).toFloat())}
}
fun compactVoiceButton(context:Context,value:String,primary:Boolean=false,action:()->Unit)=voiceButton(context,value,primary,action).apply{
    textSize=13f;includeFontPadding=false;gravity=android.view.Gravity.CENTER
    setSingleLine();setHorizontallyScrolling(false);ellipsize=android.text.TextUtils.TruncateAt.END
    setPadding(context.dip(8),0,context.dip(8),0);stateListAnimator=null;elevation=0f
    val vertical=if(context.resources.configuration.fontScale>1.3f)4 else 7
    val surface=InsetDrawable(GlossVoiceSurface(context,if(primary)VoiceColors.accent else VoiceColors.secondary,28),context.dip(2),context.dip(vertical),context.dip(2),context.dip(vertical))
    val mask=InsetDrawable(voiceBackground(context,Color.WHITE,28),context.dip(2),context.dip(vertical),context.dip(2),context.dip(vertical))
    background=RippleDrawable(ColorStateList.valueOf(Color.argb(32,101,119,108)),surface,mask)
    // Set after the inset background, whose padding must not replace the label inset.
    setPadding(context.dip(8),0,context.dip(8),0)
}
object CompactOverlaySizing{
    fun resultWidth(availablePx:Int,density:Float,fontScale:Float):Int{
        val d=density.coerceAtLeast(.1f);val available=availablePx.coerceAtLeast(1)
        var desired=(240f+(fontScale-1f).coerceIn(0f,1f)*48f)*d
        if(available/d<300f)desired=minOf(desired,maxOf(208f*d,available*if(fontScale>1.3f).94f else .82f))
        return desired.roundToInt().coerceIn(1,available)
    }
}
class CappedResultScroll(context:Context):ScrollView(context){
    var viewportLimit=context.dip(72)
    init{isFillViewport=false;isNestedScrollingEnabled=true}
    override fun onMeasure(width:Int,height:Int){
        val size=MeasureSpec.getSize(height);val mode=MeasureSpec.getMode(height)
        val limit=if(mode==MeasureSpec.UNSPECIFIED)viewportLimit else minOf(viewportLimit,size)
        super.onMeasure(width,MeasureSpec.makeMeasureSpec(limit.coerceAtLeast(1),MeasureSpec.AT_MOST))
    }
}
/** Compact visuals remain inside separate, non-overlapping 48dp tap targets. */
class CompactResultHeader(context:Context,val title:TextView,val tone:android.widget.Button,val close:android.widget.Button):ViewGroup(context){
    private val gap=context.dip(4)
    private var stacked=false
    private fun preferred(view:TextView)=ceil(view.paint.measureText(view.text.toString())).toInt()+view.paddingLeft+view.paddingRight
    fun targetHeight()=maxOf(context.dip(48),maxOf(ceil(tone.paint.fontMetrics.descent-tone.paint.fontMetrics.ascent).toInt(),ceil(close.paint.fontMetrics.descent-close.paint.fontMetrics.ascent).toInt())+context.dip(14))
    private fun toneWidth(available:Int)=maxOf(context.dip(64),preferred(tone)).coerceAtMost((available-context.dip(48)-gap).coerceAtLeast(1))
    private fun needsStack(width:Int)=preferred(title)+toneWidth(width)+context.dip(48)+gap*2>width
    fun heightForWidth(width:Int):Int{
        val available=(width-paddingLeft-paddingRight).coerceAtLeast(1)
        return targetHeight()+if(needsStack(available))ceil(title.paint.fontMetrics.descent-title.paint.fontMetrics.ascent).toInt()+gap else 0
    }
    init{setPadding(context.dip(8),0,0,0);addView(title);addView(tone);addView(close)}
    override fun onMeasure(widthSpec:Int,heightSpec:Int){
        val w=MeasureSpec.getSize(widthSpec);val available=(w-paddingLeft-paddingRight).coerceAtLeast(1);val target=targetHeight();val tw=toneWidth(available)
        stacked=needsStack(available)
        tone.measure(MeasureSpec.makeMeasureSpec(tw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(target,MeasureSpec.EXACTLY))
        close.measure(MeasureSpec.makeMeasureSpec(context.dip(48),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(target,MeasureSpec.EXACTLY))
        val titleWidth=if(stacked)available else (available-tw-close.measuredWidth-gap*2).coerceAtLeast(1)
        title.measure(MeasureSpec.makeMeasureSpec(titleWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(if(stacked)0 else target,if(stacked)MeasureSpec.UNSPECIFIED else MeasureSpec.EXACTLY))
        setMeasuredDimension(w,paddingTop+paddingBottom+target+if(stacked)title.measuredHeight+gap else 0)
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
        val start=paddingLeft;val end=width-paddingRight;val rowTop=paddingTop+if(stacked)title.measuredHeight+gap else 0
        fun place(view:View,left:Int,top:Int,right:Int,bottom:Int){if(layoutDirection==View.LAYOUT_DIRECTION_RTL)view.layout(width-right,top,width-left,bottom)else view.layout(left,top,right,bottom)}
        place(title,start,paddingTop,start+title.measuredWidth,paddingTop+title.measuredHeight)
        val toneLeft=if(stacked)start else end-close.measuredWidth-gap-tone.measuredWidth
        place(tone,toneLeft,rowTop,toneLeft+tone.measuredWidth,rowTop+tone.measuredHeight)
        place(close,end-close.measuredWidth,rowTop,end,rowTop+close.measuredHeight)
    }
}
