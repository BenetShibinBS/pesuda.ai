package com.flowtype.app

import kotlin.math.roundToInt

data class FloatingAnchor(val x:Float=.92f,val y:Float=.5f){
    fun safe()=FloatingAnchor(if(x.isFinite())x.coerceIn(0f,1f)else .92f,if(y.isFinite())y.coerceIn(0f,1f)else .5f)
}
data class FloatingArea(val left:Int,val top:Int,val right:Int,val bottom:Int){val width get()=(right-left).coerceAtLeast(1);val height get()=(bottom-top).coerceAtLeast(1)}
data class FloatingPanel(val x:Int,val y:Int,val width:Int,val height:Int)
object FloatingPlacement {
    fun place(area:FloatingArea,screenWidth:Int,screenHeight:Int,anchor:FloatingAnchor,wantedWidth:Int,wantedHeight:Int,radius:Int,gap:Int):FloatingPanel{
        val point=anchor.safe();val w=wantedWidth.coerceIn(1,area.width);val h=wantedHeight.coerceIn(1,area.height)
        val cx=(point.x*screenWidth).roundToInt();val cy=(point.y*screenHeight).roundToInt()
        val right=cx+radius+gap;val left=cx-radius-gap-w
        val x=when{right+w<=area.right&&right>=area.left->right;left>=area.left&&left+w<=area.right->left;else->cx-w/2}.coerceIn(area.left,area.right-w)
        val y=(cy-h/2).coerceIn(area.top,area.bottom-h)
        return FloatingPanel(x,y,w,h)
    }
}
class ShortcutGate {
    private var enabled=false
    private var opening=false
    var generation=0;private set
    fun enable(){enabled=true}
    fun stop(){enabled=false;opening=false;generation++}
    fun mayShow(unlocked:Boolean,captureOpen:Boolean)=enabled&&unlocked&&!opening&&!captureOpen
    fun beginCapture():Boolean{if(!enabled||opening)return false;opening=true;generation++;return true}
    fun captureEnded(expected:Int=generation):Boolean{if(expected!=generation)return false;opening=false;generation++;return true}
}
