package com.flowtype.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VoiceUiTest {
    @org.junit.Before fun skipAccessIntroForMainScreenChecks(){AccessSetupPreferences(RuntimeEnvironment.getApplication()).seen=true}
    private val context get()=RuntimeEnvironment.getApplication()
    private fun layout(view:View){view.measure(View.MeasureSpec.makeMeasureSpec(context.dip(if(view is RecordingPill)FloatingSizes.recorderWidth else FloatingSizes.resultWidth),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1000,View.MeasureSpec.AT_MOST));view.layout(0,0,view.measuredWidth,view.measuredHeight)}
    private fun render(view:View,name:String){layout(view);val image=Bitmap.createBitmap(view.measuredWidth,view.measuredHeight,Bitmap.Config.ARGB_8888);val canvas=Canvas(image);canvas.drawColor(Color.rgb(225,228,235));view.draw(canvas);val folder=File("build/reports/voice-ui");folder.mkdirs();File(folder,name).outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};File(folder,name+".txt").writeText(texts(view).joinToString("\n"){v->"${v.text}: w=${v.width} h=${v.height} padding=${v.paddingLeft},${v.paddingTop},${v.paddingRight},${v.paddingBottom} layout=${v.layout?.width}x${v.layout?.height} extended=${v.extendedPaddingTop},${v.extendedPaddingBottom} color=${v.currentTextColor} alpha=${v.alpha} baseline=${v.baseline}"});image.recycle()}
    private fun texts(view:View):List<TextView>{val result=mutableListOf<TextView>();if(view is TextView)result.add(view);if(view is ViewGroup)for(i in 0 until view.childCount)result.addAll(texts(view.getChildAt(i)));return result}
    @Test fun floatingMicHasSmoothTransparentEdgesAtPhoneDensities(){
        val folder=File("build/reports/voice-ui");folder.mkdirs()
        val preview=Bitmap.createBitmap(440,230,Bitmap.Config.ARGB_8888);val sheet=Canvas(preview)
        sheet.drawColor(Color.rgb(11,19,22))
        val background=android.graphics.Paint().apply{color=Color.rgb(244,247,242)};sheet.drawRect(0f,115f,440f,230f,background)
        for((index,size)in listOf(48,72,108,144).withIndex()){
            val view=RoundVoiceAction(context,"mic",true,4)
            view.measure(View.MeasureSpec.makeMeasureSpec(size,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(size,View.MeasureSpec.EXACTLY));view.layout(0,0,size,size)
            val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);view.draw(Canvas(bitmap))
            assertTrue(view.isClickable);assertEquals("Start voice dictation",view.contentDescription)
            for(i in 0 until size){assertEquals(0,Color.alpha(bitmap.getPixel(i,0)));assertEquals(0,Color.alpha(bitmap.getPixel(0,i)));assertEquals(0,Color.alpha(bitmap.getPixel(i,size-1)));assertEquals(0,Color.alpha(bitmap.getPixel(size-1,i)))}
            // Raster output must include fractional coverage rather than a hard binary cutout.
            val bubblePixel=bitmap.getPixel((size*.32f).toInt(),size/2);assertTrue("White speech bubble must remain bright",Color.red(bubblePixel)>220&&Color.green(bubblePixel)>220&&Color.blue(bubblePixel)>220)
            assertTrue("Curved icon edges must retain fractional alpha",(0 until size).any{y->(0 until size).any{x->Color.alpha(bitmap.getPixel(x,y)) in 1..254}})
            val x=listOf(4f,65f,154f,280f)[index];val display=minOf(size,104).toFloat()
            val paint=android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            sheet.drawBitmap(bitmap,null,android.graphics.RectF(x,4f,x+display,4f+display),paint)
            sheet.drawBitmap(bitmap,null,android.graphics.RectF(x,119f,x+display,119f+display),paint)
            File(folder,"floating-mic-$size.png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        }
        File(folder,"floating-mic-smooth-preview.png").outputStream().use{preview.compress(Bitmap.CompressFormat.PNG,100,it)};preview.recycle()
    }
    @Test fun recorderPillHasDistinctCancelAndFinishTargets(){var cancel=0;var finish=0;val view=RecordingPill(context,{cancel++},{finish++});layout(view);assertTrue(view.getChildAt(0).width>=48);assertTrue(view.getChildAt(2).width>=48);view.getChildAt(0).performClick();view.getChildAt(2).performClick();assertEquals(1,cancel);assertEquals(1,finish);view.wave.amplitude=.55f;view.caption.text="Preview · mic off";render(view,"recording-pill.png");assertTrue(view.height<=54);assertEquals(200,view.width)}
    @Test fun resultCardBlocksActionsWhilePreviewIsBusy(){val view=VoiceResultCard(context,{},{},{},{});view.busy(true);assertEquals(View.VISIBLE,view.caption.visibility);assertFalse(texts(view).first{it.text.toString()=="Copy"}.isEnabled);assertFalse(texts(view).first{it.text.toString()=="Edit"}.isEnabled);view.busy(false);assertEquals(View.GONE,view.caption.visibility);assertTrue(texts(view).first{it.text.toString()=="Copy"}.isEnabled)}
    @Test fun resultCardHasPesudaBrandAndFunctionalActions(){var edits=0;var copies=0;val view=VoiceResultCard(context,{},{edits++},{copies++},{});view.text.text="Which task should I start after I finish this one?";view.caption.text="English · sample UI preview";view.selectTone("clean");view.busy(false);texts(view).first{it.text.toString()=="Edit"}.performClick();texts(view).first{it.text.toString()=="Copy"}.performClick();assertEquals(1,edits);assertEquals(1,copies);assertTrue(texts(view).any{it.text.toString()=="PESUDA.AI"});render(view,"english-result.png")}
    @Test fun setupShowsGoogleBeforeEmailWithoutStartingNetwork(){
        context.getSharedPreferences("flowtype",android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val controller=org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try{val activity=controller.get();val view=activity.findViewById<ViewGroup>(android.R.id.content);view.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));view.layout(0,0,360,800)
            val labels=texts(view);val google=labels.first{it.text.toString()=="Continue with Google"};val email=labels.first{it.text.toString()=="Sign in with email"};assertTrue(google.isEnabled);assertTrue(google.height>=48);assertTrue(labels.indexOf(google)<labels.indexOf(email));assertTrue(labels.any{it.text.toString()=="Create cloud account"})
            val image=Bitmap.createBitmap(360,800,Bitmap.Config.ARGB_8888);view.draw(Canvas(image));val folder=File("build/reports/voice-ui");folder.mkdirs();File(folder,"google-sign-in.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
        }finally{controller.pause().stop().destroy()}
    }
    @Test fun manualCredentialsAreHiddenUntilMoreSettings(){
        context.getSharedPreferences("flowtype",android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val controller=org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try{val content=controller.get().findViewById<ViewGroup>(android.R.id.content);val labels=texts(content);val emailLogin=labels.first{it.text.toString()=="Sign in with email"};val personal=labels.first{it.text.toString()=="Use my own OpenAI key"};assertFalse(emailLogin.isShown);assertFalse(personal.isShown);assertTrue(labels.first{it.text.toString()=="Continue with Google"}.isShown);labels.first{it.text.toString()=="More settings"}.performClick();assertTrue(emailLogin.isShown);assertTrue(personal.isShown)}finally{controller.pause().stop().destroy()}
    }
    @Test fun compactResultKeepsActionsAndScrollableText(){val view=VoiceResultCard(context,{},{},{},{});view.text.text="A completed English result that can be reviewed and copied.";layout(view);assertTrue(view.measuredHeight<=220);assertTrue(texts(view).first{it.text.toString()=="Copy"}.height>=48);assertEquals(14f,view.text.textSize,0.01f)}
    @Test fun previewUsesAnchorInsteadOfBottomGravity(){val controller=org.robolectric.Robolectric.buildActivity(VoicePreviewActivity::class.java).setup();try{org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();val attrs=controller.get().window.attributes;assertEquals(android.view.Gravity.TOP or android.view.Gravity.LEFT,attrs.gravity);assertTrue(attrs.width<=260);assertTrue(attrs.x>=0&&attrs.y>=0)}finally{controller.pause().stop().destroy()}}
    @Test fun toneMenuRetainsAllStylesAndIsDisabledDuringPreview(){var selected="";val activity=org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup();try{val view=VoiceResultCard(activity.get(),{},{},{},{selected=it});activity.get().setContentView(view);val tone=texts(view).first{it.contentDescription?.toString()=="Choose writing tone"};view.busy(true);assertFalse(tone.isEnabled);view.busy(false);tone.performClick();val menu=org.robolectric.shadows.ShadowPopupMenu.getLatestPopupMenu();assertEquals(3,menu.menu.size());org.robolectric.Shadows.shadowOf(menu).onMenuItemClickListener.onMenuItemClick(menu.menu.getItem(2));assertEquals("professional",selected);menu.dismiss()}finally{activity.pause().stop().destroy()}}
    private fun contrast(a:Int,b:Int):Double{
        fun luminance(c:Int):Double{fun linear(v:Int):Double{val x=v/255.0;return if(x<=.04045)x/12.92 else Math.pow((x+.055)/1.055,2.4)};return .2126*linear(Color.red(c))+.7152*linear(Color.green(c))+.0722*linear(Color.blue(c))}
        val x=luminance(a);val y=luminance(b);return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }
    @Test fun sageLightPaletteAndSuppliedIconRemainReadable(){assertFalse(VoiceColors.dark);assertTrue(contrast(VoiceColors.ink,VoiceColors.body)>=7);assertTrue(contrast(VoiceColors.onAccent,VoiceColors.accent)>=4.5);val bitmap=BrandArtwork.bitmap(context);assertEquals(512,bitmap.width);assertEquals(512,bitmap.height)}
    @Test @Config(qualifiers="w360dp-h800dp-night-mdpi") fun sageNightResultAndActionsRemainReadable(){assertTrue(VoiceColors.dark);assertTrue(contrast(VoiceColors.ink,VoiceColors.body)>=7);assertTrue(contrast(VoiceColors.onAccent,VoiceColors.accent)>=4.5);val view=VoiceResultCard(context,{},{},{},{});view.text.text="Which task should I start next, sir?";render(view,"english-result-night.png");val pill=RecordingPill(context,{},{});pill.caption.text="Preview · mic off";render(pill,"recording-pill-night.png")}
    @Test fun sageMainDoesNotRecordBeforeSignInAndAllowsSetupChanges(){
        context.getSharedPreferences("flowtype",android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val controller=org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try{val activity=controller.get();val labels=texts(activity.findViewById(android.R.id.content));assertTrue(labels.any{it.text.toString()=="Clear English."});assertFalse(labels.first{it.text.toString()=="Start recording"}.isEnabled);assertNull(org.robolectric.Shadows.shadowOf(activity).nextStartedActivity);labels.first{it.text.toString()=="More settings"}.performClick();assertTrue(labels.first{it.text.toString()=="Save setup"}.isShown);assertTrue(labels.first{it.text.toString()=="Show mic now"}.isShown)}finally{controller.pause().stop().destroy()}
    }

    @Test fun shortResultsShrinkAndLongResultsScrollWithoutLosingText(){
        val view=VoiceResultCard(context,{},{},{},{});view.text.text="What’s next?";layout(view)
        val shortHeight=view.height;assertTrue("Short card should fit in 150dp: $shortHeight",shortHeight<=context.dip(150));render(view,"compact-short.png")
        val longText=("This is the complete English result. Review it and copy it when ready. ").repeat(12)
        view.text.text=longText;layout(view);assertTrue(view.height>shortHeight);assertTrue(view.height<=context.dip(185));assertEquals(longText,view.text.text.toString())
        val scroll=view.text.parent as android.widget.ScrollView;assertTrue(view.text.height>scroll.height);assertTrue(scroll.height<=context.dip(72));render(view,"compact-long.png")
    }
    @Test fun narrowLargeTextLayoutKeepsButtonsSeparateAndReadable(){
        val config=android.content.res.Configuration(context.resources.configuration).apply{fontScale=1.6f;screenWidthDp=280;screenHeightDp=480}
        val large=context.createConfigurationContext(config);val view=VoiceResultCard(large,{},{},{},{});view.text.text="What should I work on next?"
        val width=large.dip(208);view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(large.dip(400),View.MeasureSpec.AT_MOST));view.layout(0,0,width,view.measuredHeight)
        val tone=texts(view).first{it.contentDescription=="Choose writing tone"};val close=texts(view).first{it.contentDescription=="Close PESUDA.AI result"}
        assertTrue(tone.height>=large.dip(48));assertTrue(close.width>=large.dip(48));assertTrue(tone.right<=close.left)
        for(label in listOf("Edit","Copy")){val button=texts(view).first{it.text.toString()==label};assertTrue(button.height>=large.dip(48));assertTrue(button.width>=button.paint.measureText(label)+button.paddingLeft+button.paddingRight)}
        val image=Bitmap.createBitmap(width,view.height,Bitmap.Config.ARGB_8888);view.draw(Canvas(image));val folder=File("build/reports/voice-ui");folder.mkdirs();File(folder,"compact-large-text.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
    }
    @Test fun resultWidthAdaptsToDensitySmallDisplaysAndFontScale(){
        assertEquals(240,CompactOverlaySizing.resultWidth(344,1f,1f));assertEquals(208,CompactOverlaySizing.resultWidth(224,1f,1f));assertEquals(269,CompactOverlaySizing.resultWidth(344,1f,1.6f));assertEquals(480,CompactOverlaySizing.resultWidth(688,2f,1f));assertEquals(160,CompactOverlaySizing.resultWidth(160,1f,1f))
    }
    @Test fun shortLandscapeAreaCapsLongResultViewport(){
        val view=VoiceResultCard(context,{},{},{},{});view.text.text="A long result with every word retained. ".repeat(30);view.adaptToArea(context.dip(156));layout(view)
        assertTrue("Height ${view.height}",view.height<=context.dip(156));assertTrue((view.text.parent as View).height>=context.dip(20))
    }
    @Test @Config(qualifiers="w360dp-h800dp-night-mdpi") fun compactNightShortResult(){val view=VoiceResultCard(context,{},{},{},{});view.text.text="What’s next?";render(view,"compact-short-night.png");assertTrue(view.height<=context.dip(150))}

    @Test fun compactButtonLabelsAreVisibleInsideTheirOwnBounds(){
        val view=VoiceResultCard(context,{},{},{},{});view.text.text="What next?";layout(view)
        val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888);view.draw(Canvas(image))
        try{for(button in texts(view).filterIsInstance<android.widget.Button>()){
            assertTrue("${button.text} layout is bounded",button.layout.width<=button.width)
            val rect=android.graphics.Rect(0,0,button.width,button.height);view.offsetDescendantRectToMyCoords(button,rect)
            val ink=button.currentTextColor;var pixels=0
            for(y in rect.top until rect.bottom)for(x in rect.left until rect.right){val pixel=image.getPixel(x,y);if(kotlin.math.abs(Color.red(pixel)-Color.red(ink))<20&&kotlin.math.abs(Color.green(pixel)-Color.green(ink))<20&&kotlin.math.abs(Color.blue(pixel)-Color.blue(ink))<20)pixels++}
            assertTrue("${button.text} has visible label pixels: $pixels",pixels>=8)
        }}finally{image.recycle()}
    }

}
