// SPDX-License-Identifier: GPL-3.0-only
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import androidx.compose.ui.node.RootForTest;
import androidx.compose.ui.semantics.*;
import io.github.omegadestroyer.pairfree.protocol.bose.*;
import io.github.omegadestroyer.pairfree.protocol.huawei.*;
import java.io.*;
import java.util.*;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import io.github.omegadestroyer.pairfree.*;
import io.github.omegadestroyer.pairfree.island.*;
import io.github.omegadestroyer.pairfree.status.*;
import io.github.omegadestroyer.pairfree.protocol.sony.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35, qualifiers="zh-rCN-w400dp-h880dp-576dpi", shadows=HeadphoneScreen.Device.class,
    application=PairFreeApplication.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HeadphoneScreen {
    @Implements(BluetoothDevice.class)
    public static class Device extends ShadowBluetoothDevice {
        static volatile BluetoothSocket latest;
        @Implementation protected BluetoothSocket createRfcommSocketToServiceRecord(UUID service) throws IOException {
            // Robolectric 4.14 reuses one static, already-closed socket across different devices.
            // Android creates a new RFCOMM socket for each call.
            return latest = org.robolectric.shadow.api.Shadow.newInstanceOf(BluetoothSocket.class);
        }
    }
    private String address;
    private PairFreeApplication app;
    private Intent select(String name) {
        app=(PairFreeApplication)RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT);
        BluetoothAdapter bt=app.getSystemService(BluetoothManager.class).getAdapter();
        shadowOf(bt).setState(BluetoothAdapter.STATE_ON);
        shadowOf(bt).setEnabled(true);
        address=String.format(Locale.ROOT,"09:18:27:36:45:%02X",IslandModels.identify(name));
        BluetoothDevice pair=bt.getRemoteDevice(address);
        shadowOf(pair).setName(name);
        shadowOf(pair).setType(BluetoothDevice.DEVICE_TYPE_DUAL);
        shadowOf(pair).setBondState(BluetoothDevice.BOND_BONDED);
        shadowOf(bt).setBondedDevices(Collections.singleton(pair));
        var prefs = new StatusSettings(app.getSharedPreferences("pairfree",0));
        prefs.choose(address,StatusChoice.NONE);
        prefs.detected(address,false);
        assertSame("Hub and test must share the system adapter",bt,app.getHub().getAdapter());
        assertTrue("Pairing missing for "+name+" "+app.getHub().pairedEarbuds(),
            app.getHub().pairedEarbuds().stream().anyMatch(d->d.getAddress().equals(address)));
        Device.latest=null;
        return new Intent(app,MainActivity.class).putExtra("island",true).putExtra("target",address);
    }
    private static void frames(int count) throws InterruptedException {
        for(int i=0; i<count; i++) {
            Thread.sleep(8);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(18));
        }
    }
    private static void draw(Activity a,String name) throws Exception {
        frames(10);
        View view=a.getWindow().getDecorView();
        Bitmap b=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        try(FileOutputStream out=new FileOutputStream(name+".png")){
            view.draw(new Canvas(b));
            assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));
        } finally { b.recycle(); }
    }
    private static SemanticsNode root(View view) {
        if (view instanceof RootForTest compose) return compose.getSemanticsOwner().getRootSemanticsNode();
        if (view instanceof ViewGroup group) for(int i=0;i<group.getChildCount();i++) {
            var node=root(group.getChildAt(i));
            if (node!=null) return node;
        }
        return null;
    }
    private static SemanticsNode find(SemanticsNode node,String label) {
        var key=SemanticsProperties.INSTANCE.getText();
        if (node.getConfig().contains(key) && node.getConfig().get(key).stream().anyMatch(t -> t.getText().equals(label))) return node;
        for(var child:node.getChildren()) {
            var found=find(child,label);
            if(found!=null) return found;
        }
        return null;
    }
    private static SemanticsNode expect(Activity a, String text) throws Exception {
        for(int i=0;i<25;i++) {
            frames(2);
            var root=root(a.getWindow().getDecorView());
            if(root!=null) {
                var node=find(root,text);
                if(node!=null)return node;
            }
        }
        var hub=((PairFreeApplication)a.getApplication()).getHub();
        throw new AssertionError("Missing Compose text "+text+" status="+hub.getConnection().getStatus().getValue()+" state="+hub.getConnection().getState().getValue());
    }
    private static void press(Activity a,String text) throws Exception {
        var node=expect(a,text);
        var tap=SemanticsActions.INSTANCE.getOnClick();
        assertTrue("button "+text,node.getConfig().contains(tap));
        assertTrue(node.getConfig().get(tap).getAction().invoke());
        frames(6);
    }
    private void send(byte[]... messages) throws Exception {
        // Set 2 may first wait 2 s for Android to report LE Audio availability.
        for (int i=0;i<140 && Device.latest==null;i++)frames(2);
        assertNotNull("RFCOMM was not requested for "+address+" on "+app.getHub().getConnection().getStatus().getValue()+" toast="+ShadowToast.getTextOfLatestToast(),Device.latest);
        for(int i=0;i<80 && !(app.getHub().getConnection().getStatus().getValue() instanceof io.github.omegadestroyer.pairfree.bluetooth.LinkStatus.Connected);i++)frames(2);
        assertTrue("Must be connected before fixture responds: "+app.getHub().getConnection().getStatus().getValue(),
            app.getHub().getConnection().getStatus().getValue() instanceof io.github.omegadestroyer.pairfree.bluetooth.LinkStatus.Connected);
        var stream=shadowOf(Device.latest).getInputStreamFeeder();
        for (byte[] message:messages) stream.write(message);
        stream.flush();
        frames(25);
    }
    private static byte[] outgoing() throws IOException {
        var wire=shadowOf(Device.latest).getOutputStreamSink();
        return wire.readNBytes(wire.available());
    }
    private static void passMillis(int millis) throws Exception {
        for (int i=0;i<millis;i+=100) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
            Thread.sleep(5);
        }
        frames(2);
    }
    private static byte[] sony(int seq, int... bytes) {
        return SonyFrame.INSTANCE.build(SonyWire.TABLE1,seq,pack(bytes));
    }
    private static byte[] pack(int... bytes) {
        byte[] body=new byte[bytes.length];
        for(int i=0;i<bytes.length;i++)body[i]=(byte)bytes[i];
        return body;
    }
    private static byte[] bose(int function,int... values) {
        return new BosePacket(function,BoseOperator.STATUS,pack(values)).bytes();
    }
    private static byte[] clipEq(int value) {
        return new HuaweiPacket(0x2b,0x4a,List.of(new HuaweiTlv(2,pack(value)),new HuaweiTlv(3,pack(1,2,3,9)))).bytes();
    }
    @Test public void switchBetweenDevices() throws Exception {
        sonyViaRealEntry();
        wfLayoutOmitsUnreportedWindMode();
        boseRequiresTheRightModelAndAllThreeLevels();
        freeClipSelectsOnlyAReportedPreset();
        var log=app.getSharedPreferences("island-diagnostics",0).getString("entries","");
        assertEquals(4,log.lines().filter(s->s.contains("已读到设备电量")).count());
        assertEquals(4,log.lines().filter(s->s.contains("读回设置与请求一致")).count());
        assertEquals(1,log.lines().filter(s->s.contains("尚未读到目标设置")).count());
        assertFalse(log.contains("09:18:27:36:45:"));assertFalse(log.contains("%"));
    }
    private void sonyViaRealEntry() throws Exception {
        Intent intent=select("WH-1000XM3");
        try(var ctrl=Robolectric.buildActivity(MainActivity.class,intent).setup()){
            var a=ctrl.get();
            send(SonyFrame.INSTANCE.ack(0),sony(0,0x67,2,1,2,2,1,0,14),sony(1,0x11,0,78,0));
            draw(a,"sony");
            expect(a,"✓  专注降噪");
            assertEquals(Integer.valueOf(1),app.getHub().getConnection().getState().getValue()
                    .number(io.github.omegadestroyer.pairfree.protocol.Command.ANC_MODE));
            press(a,"交谈");
            expect(a,"已请求「交谈」，等待更新…");
            var commands=new SonyParser().feed(outgoing());
            assertTrue("actual write",commands.stream().anyMatch(m->Arrays.equals(m.getPayload(),pack(0x68,2,0x11,2,0,1,1,15))));
            send(SonyFrame.INSTANCE.ack(1),sony(0,0x69,2,1,2,0,1,1,15));
            expect(a,"✓  交谈");
            press(a,"媒体控制");
            var media=shadowOf(a).getNextStartedActivity();
            assertEquals(MediaActivity.class.getName(),media.getComponent().getClassName());
            assertEquals(1,media.getIntExtra("slot",-1));assertEquals(address,media.getStringExtra("address"));
        }
    }
    private void wfLayoutOmitsUnreportedWindMode() throws Exception {
        Intent intent=select("WF-1000XM3");
        try(var ctrl=Robolectric.buildActivity(MainActivity.class,intent).setup()){
            var a=ctrl.get();
            assertEquals(address,a.getIntent().getStringExtra("target"));
            expect(a,"媒体控制");
            send(SonyFrame.INSTANCE.ack(0),sony(0,0x67,0x17,1,1,1,0,12),sony(1,0x23,9,92,0,88,0),sony(0,0x23,10,75,0));
            draw(a,"sony-buds");
            expect(a,"✓  环境声");
            assertNull(find(root(a.getWindow().getDecorView()),"减风噪"));
            press(a,"专注降噪");
            assertTrue(new SonyParser().feed(outgoing()).stream()
                .anyMatch(m->Arrays.equals(m.getPayload(),pack(0x68,0x17,1,1,0,0,12))));
            send(SonyFrame.INSTANCE.ack(1),sony(1,0x69,0x17,1,1,0,0,12));
            expect(a,"✓  专注降噪");
        }
    }
    private void boseRequiresTheRightModelAndAllThreeLevels() throws Exception {
        Intent intent=select("Bose QuietComfort Earbuds II");
        try(var ctrl=Robolectric.buildActivity(MainActivity.class,intent).setup()){
            var a=ctrl.get();
            send(bose(BoseFunction.PRODUCT_INFO_PRODUCT_ID_VARIANTS,0x40,0x64,0),
                 bose(BoseFunction.STATUS_BATTERY_LEVEL,85,255,255,2,78,255,255,1,91,255,255,3));
            assertNull(find(root(a.getWindow().getDecorView()),"三段调音"));
            send(bose(BoseFunction.SETTINGS_RANGE_CONTROL,-10,10,0,0,-10,10,0,1,-10,10,0,2));
            draw(a,"bose");
            expect(a,"✓  均衡");
            press(a,"人声");
            expect(a,"已请求「人声」，等待更新…");
            // Leave unrelated startup queries unanswered, as on partially supported firmware.
            passMillis(6600);
            var writes=new BoseParser().feed(outgoing()).stream().filter(p->p.getOperator()==BoseOperator.SETGET).toList();
            int range=BoseFunction.SETTINGS_RANGE_CONTROL;
            assertEquals(List.of(BosePacket.Companion.setGet(range,254,0),BosePacket.Companion.setGet(range,2,1),
                    BosePacket.Companion.setGet(range,1,2)),writes);
            send(bose(BoseFunction.SETTINGS_RANGE_CONTROL,-10,10,-2,0,-10,10,2,1,-10,10,1,2));
            expect(a,"✓  人声");
        }
    }
    private void freeClipSelectsOnlyAReportedPreset() throws Exception {
        Intent intent=select("HUAWEI FreeClip 2");
        try(var ctrl=Robolectric.buildActivity(MainActivity.class,intent).setup()){
            var a=ctrl.get();
            expect(a,"已连接");
            passMillis(8400);
            draw(a,"waiting");
            press(a,"查看连接日志");
            assertEquals(FeedbackActivity.class.getName(),shadowOf(a).getNextStartedActivity().getComponent().getClassName());
            send(new HuaweiPacket(1,8,List.of(new HuaweiTlv(2,pack(98,87,70)))).bytes(),clipEq(1));
            draw(a,"freeclip");
            expect(a,"✓  默认");
            press(a,"人声");
            expect(a,"已请求「人声」，等待更新…");
            passMillis(1200);
            byte[] voice=new HuaweiPacket(0x2b,0x49,List.of(new HuaweiTlv(1,pack(9)))).bytes();
            assertTrue("FreeClip 2 EQ selection on wire",new HuaweiParser().feed(outgoing()).stream()
                .anyMatch(m->Arrays.equals(m.bytes(),voice)));
            send(clipEq(9));
            expect(a,"✓  人声");
            press(a,"低音增强");
            passMillis(8600);
            String missing="尚未读到目标设置，请检查设备或重新连接。";
            expect(a,missing);
            assertNull(find(root(a.getWindow().getDecorView()),"✓  低音增强"));
            send(clipEq(2));
            expect(a,"✓  低音增强");
            assertNull(find(root(a.getWindow().getDecorView()),missing));
        }
    }
}
