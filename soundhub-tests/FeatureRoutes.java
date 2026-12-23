// SPDX-License-Identifier: GPL-3.0-only
import android.Manifest;
import android.app.*;
import android.bluetooth.BluetoothManager;
import android.content.*;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import io.github.omegadestroyer.pairfree.island.*;
import com.google.common.collect.ImmutableList;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w400dp-h880dp-576dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FeatureRoutes {
    private Application app;
    private static final String ADDRESS="00:11:22:33:44:55";
    @Before public void start(){
        app=RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT);
    }
    private static TextView text(Activity a,String text) {
        return Preview.find(a.getWindow().getDecorView()).stream()
                .filter(t->t.getText().toString().equals(text)).findFirst().orElseThrow(()->new AssertionError(text));
    }
    private static void click(Activity a,String label) {
        TextView button=text(a,label);assertTrue(label,button.isEnabled());assertTrue(button.performClick());
        ShadowLooper.idleMainLooper();
    }
    private static void render(Activity a,String name)throws Exception{
        ShadowLooper.idleMainLooper();
        View v=a.getWindow().getDecorView();
        if(v.getWidth()==1440) Preview.onePlusInsets(v);
        Preview.collect(v,name);
        Preview.checkEnd(v,name);
    }
    @Test public void feedbackRequiresReviewAndDoesNotIncludeAliasOrAddress() throws Exception {
        IslandLog.record(app,7,IslandLog.Event.CONNECTED);
        try (var controller=Robolectric.buildActivity(FeedbackActivity.class).setup()) {
            var a=controller.get();
            render(a,"feedback");
            click(a,"预览反馈");
            assertNull(shadowOf(a).getNextStartedActivity());
            EditText note=(EditText)Preview.find(a.getWindow().getDecorView()).stream().filter(t->t instanceof EditText).findFirst().get();
            note.setText("连接 & 切歌 + ⚡");
            click(a,"预览反馈");
            AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing());assertNull(shadowOf(a).getNextStartedActivity());
            String preview=shadowOf(dialog).getMessage().toString();
            assertTrue(preview.contains("FreeClip 2"));
            IslandLog.record(app,4,IslandLog.Event.VOLUME);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            ShadowLooper.idleMainLooper();
            Intent web=shadowOf(a).getNextStartedActivity();
            assertEquals(Intent.ACTION_VIEW,web.getAction());
            Uri link=web.getData();
            assertEquals("github.com",link.getHost());
            assertEquals("/brandonRong/SoundHub/issues/new",link.getPath());
            String body=link.getQueryParameter("body");
            assertTrue(preview.endsWith(body));
            assertTrue(body.contains("连接 & 切歌 + ⚡"));
            assertFalse(body.contains(ADDRESS));
            assertFalse(body.contains("Go 3"));
            assertNull(shadowOf(a).getNextStartedActivity());
        }
    }

    @Test public void boundedPauseClearAndExport()throws Exception{
        for (int i=0;i<90;i++)IslandLog.record(app, i==0?4:2, IslandLog.Event.CONNECTING);
        try (var controller=Robolectric.buildActivity(FeedbackActivity.class).setup()){
            var a=controller.get();
            click(a,"暂停记录");IslandLog.record(a,0,IslandLog.Event.COULD_NOT_OPEN);
            click(a,"复制日志");
            String content=a.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString();
            assertEquals(81,content.lines().count());
            assertFalse(content.contains("Go 3"));assertFalse(content.contains("QC Earbuds"));
            click(a,"导出文本");
            var pick=shadowOf(a).getNextStartedActivityForResult();
            assertEquals(Intent.ACTION_CREATE_DOCUMENT,pick.intent.getAction());
            Uri uri=Uri.parse("content://test-export/log.txt");
            CountDownLatch write=new CountDownLatch(1);
            ByteArrayOutputStream buffer=new ByteArrayOutputStream(){
                @Override public void close() throws IOException {super.close();write.countDown();}
            };
            shadowOf(a.getContentResolver()).registerOutputStream(uri,buffer);
            shadowOf(a).receiveResult(pick.intent,Activity.RESULT_OK,new Intent().setData(uri));
            assertTrue(write.await(5,TimeUnit.SECONDS));
            assertEquals(content,buffer.toString("UTF-8"));
            click(a,"清空日志");
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            ShadowLooper.idleMainLooper();
            assertNotNull(text(a,"暂无记录"));
            click(a,"继续记录");
            IslandLog.record(app,4,IslandLog.Event.MEDIA);
            click(a,"复制日志");
            String second=a.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString();
            assertTrue(second.contains("Go 3"));assertFalse(second.contains("WF-1000XM3"));
        }
    }

    @Test @Config(qualifiers="zh-rCN-w320dp-h640dp-xhdpi",fontScale=1.3f)
    public void feedbackSmall()throws Exception{
        try(var ctl=Robolectric.buildActivity(FeedbackActivity.class).setup()){render(ctl.get(),"feedback-small");}
    }

    private static AudioDeviceInfo device(String address) {
        AudioDeviceInfo d=AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build();
        ReflectionHelpers.setField(ReflectionHelpers.getField(d,"mPort"),"mAddress",address);
        return d;
    }
    private static void output(AudioManager audio,String address){
        AudioAttributes music=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        shadowOf(audio).setAudioDevicesForAttributes(music, ImmutableList.of(device(address)));
    }
    private ActivityController<MediaActivity> media(int slot){
        Intent i=new Intent(app,MediaActivity.class).putExtra("address",ADDRESS).putExtra("slot",slot);
        return Robolectric.buildActivity(MediaActivity.class,i).setup();
    }
    @Test public void lostOutputNeverAdjustsAnotherSpeaker()throws Exception{
        try (var ctl=media(4)){
            MediaActivity a=ctl.get();AudioManager audio=a.getSystemService(AudioManager.class);
            assertFalse(text(a,"播放/暂停").isEnabled());
            output(audio,ADDRESS);click(a,"重新检查输出");
            render(a,"go3");
            click(a,"播放/暂停");
            List<KeyEvent> keys=shadowOf(audio).getDispatchedMediaKeyEvents();
            assertEquals(2,keys.size());
            assertEquals(KeyEvent.ACTION_DOWN,keys.get(0).getAction());
            assertEquals(KeyEvent.ACTION_UP,keys.get(1).getAction());
            assertEquals(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,keys.get(0).getKeyCode());
            audio.setStreamVolume(AudioManager.STREAM_MUSIC,4,0);
            click(a,"重新检查输出");click(a,"+");
            assertEquals(5,audio.getStreamVolume(AudioManager.STREAM_MUSIC));
            output(audio,"10:11:22:33:44:55");
            text(a,"下一首").performClick();
            assertEquals(2,shadowOf(audio).getDispatchedMediaKeyEvents().size());
            assertFalse(text(a,"+").isEnabled());
            assertEquals(5,audio.getStreamVolume(AudioManager.STREAM_MUSIC));
            output(audio,ADDRESS);click(a,"重新检查输出");
            shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT);
            text(a,"−").performClick();
            assertEquals(5,audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        }
    }
    @Test @Config(qualifiers="zh-rCN-w320dp-h640dp-xhdpi",fontScale=1.3f)
    public void airpodsSmall()throws Exception{
        try(var ctl=media(5)){render(ctl.get(),"airpods-small");}
    }
    @Test public void photoOpensPickerAndCancelPreservesDefault()throws Exception{
        Intent i=new Intent(app,PhotoActivity.class).putExtra("slot",7);
        try(var ctl=Robolectric.buildActivity(PhotoActivity.class,i).setup()){
            PhotoActivity a=ctl.get();
            render(a,"photo");
            assertFalse(text(a,"恢复默认照片").isEnabled());
            click(a,"从相册选择");
            var picker=shadowOf(a).getNextStartedActivityForResult();
            assertEquals("image/*",picker.intent.getType());
            shadowOf(a).receiveResult(picker.intent,Activity.RESULT_CANCELED,null);
            assertFalse(text(a,"恢复默认照片").isEnabled());
            click(a,"查看品牌资料");
            assertEquals("consumer.huawei.com",shadowOf(a).getNextStartedActivity().getData().getHost());
        }
    }
}
