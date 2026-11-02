package com.flowtype.app

import android.app.Activity
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.*
import android.widget.ScrollView

/** Positions a visible recorder Activity beside the mic, constrained to the usable display. */
class FloatingPanelHost(private val activity:Activity,private val anchor:FloatingAnchor){
    private var panel:View?=null
    private var wantedWidth=FloatingSizes.recorderWidth
    private var sizeListener:View.OnLayoutChangeListener?=null
    private var pendingPosition=false
    private fun schedulePosition(){if(pendingPosition||activity.isFinishing)return;pendingPosition=true;activity.window.decorView.post{pendingPosition=false;position()}}
    private fun results(view:View):List<VoiceResultCard>{if(view is VoiceResultCard)return listOf(view);if(view is ViewGroup)return (0 until view.childCount).flatMap{results(view.getChildAt(it))};return emptyList()}
    fun show(content:View,widthDp:Int){
        sizeListener?.let{panel?.removeOnLayoutChangeListener(it)}
        panel=content;wantedWidth=widthDp
        sizeListener=View.OnLayoutChangeListener{_,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom->if(right-left!=oldRight-oldLeft||bottom-top!=oldBottom-oldTop)schedulePosition()}
        content.addOnLayoutChangeListener(sizeListener)
        val scroll=ScrollView(activity).apply{isFillViewport=false;isVerticalScrollBarEnabled=false;addView(content,ViewGroup.LayoutParams(-1,-2));setOnApplyWindowInsetsListener{_,insets->post{position()};insets}}
        activity.setContentView(scroll)
        activity.window.apply{addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);setGravity(Gravity.TOP or Gravity.LEFT);setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)}
        position();scroll.post{position()}
    }
    @Suppress("DEPRECATION") fun position(){
        val content=panel?:return
        if(activity.isFinishing)return
        val metrics=DisplayMetrics();activity.windowManager.defaultDisplay.getRealMetrics(metrics)
        val screenWidth=metrics.widthPixels.coerceAtLeast(1);val screenHeight=metrics.heightPixels.coerceAtLeast(1);val gap=activity.dip(8)
        var left=gap;var top=activity.dip(28);var right=screenWidth-gap;var bottom=screenHeight-activity.dip(48)
        if(Build.VERSION.SDK_INT>=30){
            val insets=activity.windowManager.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            left=insets.left+gap;right=screenWidth-insets.right-gap;top=insets.top+gap;bottom=screenHeight-insets.bottom-gap
            val ime=activity.window.decorView.rootWindowInsets?.getInsets(WindowInsets.Type.ime())
            if(ime!=null&&ime.bottom>insets.bottom)bottom=screenHeight-ime.bottom-gap
        }else{
            val visible=Rect();activity.window.decorView.getWindowVisibleDisplayFrame(visible)
            if(visible.width()>screenWidth/2&&visible.height()>activity.dip(120)){
                left=maxOf(left,visible.left+gap);top=maxOf(top,visible.top+gap);right=minOf(right,visible.right-gap);bottom=minOf(bottom,visible.bottom-gap)
            }
        }
        right=maxOf(right,left+1);bottom=maxOf(bottom,top+1)
        val area=FloatingArea(left,top,right,bottom)
        val cards=results(content)
        val width=if(cards.isEmpty())minOf(activity.dip(wantedWidth),area.width)else CompactOverlaySizing.resultWidth(area.width,metrics.density,activity.resources.configuration.fontScale)
        cards.forEach{it.adaptToArea(area.height)}
        content.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
        val placed=FloatingPlacement.place(area,screenWidth,screenHeight,anchor,width,content.measuredHeight.coerceAtLeast(1),activity.dip(20),gap)
        val attrs=activity.window.attributes
        if(attrs.width!=placed.width||attrs.height!=placed.height||attrs.x!=placed.x||attrs.y!=placed.y){attrs.width=placed.width;attrs.height=placed.height;attrs.x=placed.x;attrs.y=placed.y;activity.window.attributes=attrs}
    }
}
