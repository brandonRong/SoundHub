// SPDX-License-Identifier: GPL-3.0-only
import android.Manifest;
import android.app.*;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.*;
import java.time.Duration;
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
        TextView button=text(a,label);
        assertTrue(label,button.isEnabled());
        // CompoundButton toggles before dispatching to an optional OnClickListener.
        if (button instanceof CompoundButton choice) {
            boolean wasChecked=choice.isChecked();
            choice.performClick();
            assertNotEquals(label,wasChecked,choice.isChecked());
        } else {
            assertTrue(label,button.performClick());
        }
        ShadowLooper.idleMainLooper();
    }
    private static void render(Activity a,String name)throws Exception{
        ShadowLooper.idleMainLooper();
        View v=a.getWindow().getDecorView();
        if(v.getWidth()==1440) Preview.onePlusInsets(v);
        Preview.collect(v,name);
        Preview.checkEnd(v,name);
    }
    private static EditText description(Activity a) {
        return (EditText)Preview.find(a.getWindow().getDecorView()).stream()
                .filter(t->t instanceof EditText).findFirst().orElseThrow();
    }

    @Test public void gitCodeIsDefaultAndOnlyCopiesTheReviewedSnapshot() throws Exception {
        IslandLog.record(app,7,IslandLog.Event.CONNECTED);
        try (var controller=Robolectric.buildActivity(FeedbackActivity.class).setup()) {
            var a=controller.get();
            assertTrue(((RadioButton)text(a,"GitCode")).isChecked());
            assertFalse(((RadioButton)text(a,"GitHub")).isChecked());
            render(a,"feedback");
            ClipboardManager clipboard=a.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText("prior","untouched"));
            click(a,"预览反馈");
            assertNull(shadowOf(a).getNextStartedActivity());
            description(a).setText("连接 & 切歌 + ⚡");
            click(a,"预览反馈");
            var dialog=ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing());
            assertNull(shadowOf(a).getNextStartedActivity());
            assertEquals("untouched",clipboard.getPrimaryClip().getItemAt(0).getText().toString());
            String preview=shadowOf(dialog).getMessage().toString();
            assertTrue(preview.contains("FreeClip 2"));
            IslandLog.record(app,4,IslandLog.Event.VOLUME);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            ShadowLooper.idleMainLooper();
            Intent web=shadowOf(a).getNextStartedActivity();
            assertEquals(Intent.ACTION_VIEW,web.getAction());
            assertEquals("https://gitcode.com/brandonRong/SoundHub/issues/new",web.getDataString());
            assertNull(web.getData().getQuery());
            assertNull(shadowOf(a).getNextStartedActivity());
            ClipData clip=clipboard.getPrimaryClip();
            assertTrue(clip.getDescription().getExtras().getBoolean(ClipDescription.EXTRA_IS_SENSITIVE));
            String copied=clip.getItemAt(0).getText().toString();
            assertTrue(preview.endsWith("\n正文\n"+copied));
            assertTrue(copied.contains("连接 & 切歌 + ⚡"));
            assertTrue(copied.contains("FreeClip 2"));
            assertFalse(copied.contains(ADDRESS));
            assertFalse(copied.contains("Go 3"));
            click(a,"查看 GitCode 反馈");
            assertEquals("https://gitcode.com/brandonRong/SoundHub/issues",
                    shadowOf(a).getNextStartedActivity().getDataString());
        }
    }

    @Test public void platformSwitchSurvivesRecreationWithoutSendingOrReenablingLogs() {
        IslandLog.record(app,7,IslandLog.Event.CONNECTED);
        try (var controller=Robolectric.buildActivity(FeedbackActivity.class).setup()) {
            var a=controller.get();
            description(a).setText("通话收音异常");
            click(a,"附上最近的连接与操作记录");
            click(a,"GitHub");
            assertNull(shadowOf(a).getNextStartedActivity());
            controller.recreate();
            a=controller.get();
            assertTrue(((RadioButton)text(a,"GitHub")).isChecked());
            assertEquals("通话收音异常",description(a).getText().toString());
            click(a,"我的 GitHub 反馈");
            assertEquals("https://github.com/brandonRong/SoundHub/issues?q=is%3Aissue+author%3A%40me",
                    shadowOf(a).getNextStartedActivity().getDataString());
            click(a,"GitCode");
            click(a,"预览反馈");
            var preview=ShadowAlertDialog.getLatestAlertDialog();
            assertFalse(shadowOf(preview).getMessage().toString().contains("FreeClip 2"));
            preview.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
            ShadowLooper.idleMainLooper();
            assertNull(shadowOf(a).getNextStartedActivity());
            String body=a.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString();
            assertTrue(body.startsWith("通话收音异常"));
            assertFalse(body.contains("FreeClip 2"));
        }
    }

    @Test public void githubKeepsPrefillWithoutTouchingClipboard() throws Exception {
        IslandLog.record(app,7,IslandLog.Event.CONNECTED);
        try (var controller=Robolectric.buildActivity(FeedbackActivity.class).setup()) {
            var a=controller.get();
            ClipboardManager clipboard=a.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText("prior","untouched"));
            click(a,"GitHub");
            assertNull(shadowOf(a).getNextStartedActivity());
            description(a).setText("连接 & 切歌 + ⚡");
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
            assertEquals("untouched",clipboard.getPrimaryClip().getItemAt(0).getText().toString());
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

    @Test @Config(qualifiers="zh-rCN-w360dp-h800dp-night-xhdpi")
    public void githubDark() throws Exception {
        try(var ctl=Robolectric.buildActivity(FeedbackActivity.class).setup()) {
            click(ctl.get(),"GitHub");
            RadioButton code=(RadioButton)text(ctl.get(),"GitCode");
            RadioButton hub=(RadioButton)text(ctl.get(),"GitHub");
            assertTrue(hub.isChecked());
            assertFalse(code.isChecked());
            code.jumpDrawablesToCurrentState();
            hub.jumpDrawablesToCurrentState();
            render(ctl.get(),"github-dark");
        }
    }

    private static AudioDeviceInfo device(String address) {
        AudioDeviceInfo d=AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build();
        ReflectionHelpers.setField(ReflectionHelpers.getField(d,"mPort"),"mAddress",address);
        return d;
    }
    static void output(AudioManager audio,String address){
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
    private ScanResult broadcast(String address,int generation) {
        byte[] b=new byte[31];
        b[0]=30; b[1]=-1; b[2]=0x4c; b[4]=7; b[5]=25; b[6]=1;
        b[7]=(byte)(generation==2 ? 15 : 19); b[8]=32; b[10]=(byte)0x83; b[11]=6;
        return new ScanResult(app.getSystemService(BluetoothManager.class).getAdapter().getRemoteDevice(address),
                ScanRecord.parseFromBytes(b), -43, SystemClock.elapsedRealtimeNanos());
    }
    @Test public void podsOnlyOnRequestAndNeverAfterRouteLoss()throws Exception{
        var bt=app.getSystemService(BluetoothManager.class).getAdapter();
        shadowOf(bt).setEnabled(true);
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_SCAN);
        var scanner=shadowOf(bt.getBluetoothLeScanner());
        try (var ctl=media(5)){
            var a=ctl.get();
            AudioManager audio=a.getSystemService(AudioManager.class);
            assertFalse(text(a,"估算一次").isEnabled());
            output(audio,ADDRESS);click(a,"重新检查输出");
            assertTrue(scanner.getScanCallbacks().isEmpty());
            click(a,"估算一次");
            assertEquals(1,scanner.getScanCallbacks().size());
            ScanCallback callback=scanner.getScanCallbacks().iterator().next();
            var one=broadcast(ADDRESS,2);
            callback.onBatchScanResults(List.of(one,broadcast(ADDRESS,2),broadcast("33:44:55:66:77:88",3)));
            assertNotNull(text(a,"正在等待同型号电量广播…"));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9));
            assertTrue(scanner.getScanCallbacks().isEmpty());
            assertNotNull(text(a,"双耳约 30% / 80%  ·  盒约 60%"));
            render(a,"pods-reading");
            click(a,"估算一次");
            var second=scanner.getScanCallbacks().iterator().next();
            output(audio,"33:44:55:66:77:88");click(a,"重新检查输出");
            assertTrue(scanner.getScanCallbacks().isEmpty());
            second.onBatchScanResults(List.of(one,one));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9));
            assertNotNull(text(a,"切换到这副耳机后可估算"));
            output(audio,ADDRESS);click(a,"重新检查输出");click(a,"估算一次");
            assertFalse(scanner.getScanCallbacks().isEmpty());
            ctl.pause().stop();
            assertTrue(scanner.getScanCallbacks().isEmpty());
        }
    }
    @Test public void podsRefuseAnotherSameGenerationSignal()throws Exception{
        var bt=app.getSystemService(BluetoothManager.class).getAdapter();
        shadowOf(bt).setEnabled(true);
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_SCAN);
        var scanner=shadowOf(bt.getBluetoothLeScanner());
        try(var ctl=media(6)){
            var a=ctl.get();
            output(a.getSystemService(AudioManager.class),ADDRESS);click(a,"重新检查输出");click(a,"估算一次");
            var reader=scanner.getScanCallbacks().iterator().next();
            reader.onBatchScanResults(List.of(broadcast(ADDRESS,3),broadcast("33:44:55:66:77:88",3),broadcast(ADDRESS,3)));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9));
            assertTrue(scanner.getScanCallbacks().isEmpty());
            assertNotNull(text(a,"附近有多个同型号信号，无法区分。请远离其他耳机后重试。"));
            render(a,"pods3");
        }
    }
    @Test public void acceptsMixedCaseOfTheSameBluetoothAddress(){
        String target="00:11:22:33:AA:BB";
        Intent page=new Intent(app,MediaActivity.class).putExtra("slot",4).putExtra("address",target);
        try(var ctl=Robolectric.buildActivity(MediaActivity.class,page).setup()){
            var a=ctl.get();
            output(a.getSystemService(AudioManager.class),"00:11:22:33:aa:bb");
            click(a,"重新检查输出");
            assertTrue(text(a,"播放/暂停").isEnabled());
        }
    }
    @Test public void allSlotsRequireOneVerifiableRoute(){
        for(int i=0;i<IslandModels.COUNT;i++){
            try(var ctl=media(i)){
                var a=ctl.get(); AudioManager audio=a.getSystemService(AudioManager.class);
                AudioAttributes music=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
                output(audio,"02:00:00:00:00:00");click(a,"重新检查输出");
                assertFalse(text(a,"播放/暂停").isEnabled());
                shadowOf(audio).setAudioDevicesForAttributes(music,ImmutableList.of(device(ADDRESS),device("10:11:22:33:44:55")));
                click(a,"重新检查输出");
                assertFalse(text(a,"播放/暂停").isEnabled());
                output(audio,ADDRESS);click(a,"重新检查输出");
                assertTrue(text(a,"播放/暂停").isEnabled());
            }
        }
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
