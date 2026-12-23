// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.app.Application;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w400dp-h880dp-576dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhotoChecks {
    private final Application app=RuntimeEnvironment.getApplication();

    @Test public void allPackagedPortraitsReachTheirViews()throws Exception {
        boolean expect=Boolean.getBoolean("soundhub.photos");
        assertEquals(expect?8:0,java.util.Arrays.stream(app.getAssets().list("devices")).filter(x->x.endsWith(".photo")).count());
        for(int i=0;i<IslandModels.COUNT;i++) {
            Intent intent=new Intent(app,PhotoActivity.class).putExtra("slot",i);
            try(var ctl=Robolectric.buildActivity(PhotoActivity.class,intent).setup()){
                PhotoActivity a=ctl.get();
                ShadowLooper.idleMainLooper();
                IslandPhotos.IO.submit(()->{}).get(10,TimeUnit.SECONDS);
                ShadowLooper.idleMainLooper();
                IslandArt view=org.robolectric.util.ReflectionHelpers.getField(a,"art");
                IslandPhotos.Image displayed=org.robolectric.util.ReflectionHelpers.getField(view,"image");
                assertNotNull(IslandModels.NAME[i],displayed);
                assertEquals(IslandModels.NAME[i],expect,displayed.bitmap!=null);
                if (expect) {
                    assertTrue(displayed.bitmap.getWidth()<=720 && displayed.bitmap.getHeight()<=720);
                    assertTrue(displayed.bitmap.getAllocationByteCount()>0);
                    if(i==1 || i==2)assertNotNull(displayed.source);
                }
            }
        }
    }

    @Test public void userChoiceSurvivesSourceLossAndBadReplacementUntilReset()throws Exception{
        Uri uri=Uri.parse("content://soundhub.qa/secret-name.png");
        // The Windows native graphics runtime handles streams, but not Android file descriptors.
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        Bitmap input=Bitmap.createBitmap(1440,720,Bitmap.Config.ARGB_8888);
        input.eraseColor(0xff5511aa);
        assertTrue(input.compress(Bitmap.CompressFormat.PNG,100,bytes));
        shadowOf(app.getContentResolver()).registerInputStream(uri,new ByteArrayInputStream(bytes.toByteArray()));
        input.recycle();
        int i=IslandModels.PODS3;
        IslandPhotos.importFrom(app,i,uri);
        assertTrue(IslandPhotos.custom(app,i));
        assertFalse(IslandPhotos.custom(app,IslandModels.PODS2));
        shadowOf(app.getContentResolver()).registerInputStream(uri,new ByteArrayInputStream(new byte[]{0}));
        try{IslandPhotos.importFrom(app,i,uri);fail("invalid image replaced the original");}catch(IOException | RuntimeException expected){}

        IslandPhotos.Image saved=IslandPhotos.load(app,i);
        assertTrue(saved.custom);
        assertEquals(720,saved.bitmap.getWidth());assertEquals(360,saved.bitmap.getHeight());
        assertEquals(0xff5511aa,saved.bitmap.getPixel(150,180));
        assertTrue(IslandLog.entries(app).isEmpty());
        IslandPhotos.reset(app,i);
        assertFalse(IslandPhotos.custom(app,i));
        assertFalse(IslandPhotos.load(app,i).custom);
    }
}
