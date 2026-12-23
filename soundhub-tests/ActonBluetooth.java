package io.github.omegadestroyer.pairfree.island;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.os.Looper;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.android.controller.ActivityController;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;
import static io.github.omegadestroyer.pairfree.island.ActonProtocol.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w400dp-h880dp-576dpi",shadows=ActonBluetooth.MockGatt.class)
public class ActonBluetooth implements ActonLink.Listener {
 @Implements(BluetoothGatt.class)
 public static class MockGatt extends ShadowBluetoothGatt {
   @Implementation protected boolean readCharacteristic(BluetoothGattCharacteristic c){
      return readIncomingCharacteristic(c);
   }
 }
 private BluetoothDevice device;
 private Application app;
 private String msg;
 private Reading reading;
 private ActonLink link;
 private ShadowBluetoothGatt server;
 private BluetoothGattCharacteristic volume, limit, tone;
 public void ready(Reading value,String detail) { reading=value; msg=detail; }
 public void disconnected(String reason) { reading=null; msg=reason; }
 @Before public void init(){
    app=RuntimeEnvironment.getApplication();
    shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_SCAN);
    BluetoothAdapter bt=app.getSystemService(BluetoothManager.class).getAdapter();
    shadowOf(bt).setState(BluetoothAdapter.STATE_ON);
    shadowOf(bt).setEnabled(true);
    device=bt.getRemoteDevice("0A:01:02:03:04:05");
    shadowOf(device).setName("ACTON III");
    shadowOf(device).setBondState(BluetoothDevice.BOND_BONDED);
    shadowOf(bt).setBondedDevices(Collections.singleton(device));
    link = new ActonLink(this);
 }
 private static BluetoothGattCharacteristic register(BluetoothGattService s,UUID id,int flags,byte... value){
   BluetoothGattCharacteristic c=new BluetoothGattCharacteristic(id,flags,17);
   c.setValue(value);
   s.addCharacteristic(c);
   return c;
 }
 void connect(int max) {
    link.connect(app,device);
    readyServer(max);
 }
 public String address() { return device.getAddress(); }
 public void readyServer(int max) {
    List<BluetoothGatt> sessions=shadowOf(device).getBluetoothGatts();
    assertTrue(sessions.size()>0);
    server=shadowOf(sessions.get(sessions.size()-1));
    BluetoothGattService s=new BluetoothGattService(SERVICE,0);
    int r=BluetoothGattCharacteristic.PROPERTY_READ, rw=r|BluetoothGattCharacteristic.PROPERTY_WRITE;
    limit=register(s,LIMIT,r,(byte)max);
    volume=register(s,VOLUME,rw,(byte)13);
    tone=register(s,TONE,rw,new byte[]{5,-1,-1,-1,6});
    server.addDiscoverableService(s);
    server.notifyConnection(device.getAddress());
 }
 @Test public void readThenWritePreservingPhysicalKnob(){
    connect(31);
    assertNotNull(msg,reading);
    assertEquals(13,reading.level);
    assertEquals(6,reading.treble);
    assertNull(server.getLatestWrittenBytes());
    tone.setValue(new byte[]{5,-1,-1,-1,3});
    link.set(Knob.BASS, 8);
    assertArrayEquals(new byte[]{8,-1,-1,-1,3},server.getLatestWrittenBytes());
    assertEquals(3,reading.treble);
    assertEquals(8,reading.bass);
    link.set(Knob.LEVEL, 12);
    assertArrayEquals(new byte[]{12},server.getLatestWrittenBytes());
    assertEquals(12,reading.level);
    link.close(); assertTrue(server.isClosed());
 }
 @Test public void aPresetIsOneToneWriteAndNeverMovesVolume(){
    connect(31);
    volume.setValue(new byte[]{0});
    link.applyTone(new Tone(7,5));
    assertArrayEquals(new byte[]{7,-1,-1,-1,5},server.getLatestWrittenBytes());
    assertEquals(0,reading.level);
    assertEquals(7,reading.bass);
    assertEquals(5,reading.treble);
    assertTrue(msg.contains("已核对音色"));
 }
 @Test public void stalePresetAfterTurnIsReadBackInsteadOfBeingWritten(){
    connect(31);
    tone.setValue(new byte[]{8,-1,-1,-1,2});
    link.applyTone(new Tone(4,6));
    assertNull(server.getLatestWrittenBytes());
    assertEquals(8,reading.bass);assertEquals(2,reading.treble);
    assertTrue(msg.contains("变化"));
    link.applyTone(new Tone(8,2));
    assertNull(server.getLatestWrittenBytes());
 }
 @Test public void lastMomentPhysicalBassChangeIsKept(){
    connect(31);
    tone.setValue(new byte[]{2,-1,-1,-1,6});
    link.set(Knob.BASS,9);
    assertNull(server.getLatestWrittenBytes());
    assertEquals(2,reading.bass);
 }
 @Test public void invalidPresetReplyAndUntrustedStoredValues(){
    connect(31);
    assertNull(Tone.decode(-1));assertNull(Tone.decode(121));
    assertThrows(IllegalArgumentException.class,()->new Tone(-1,7));
    assertThrows(IllegalArgumentException.class,()->new Tone(3,11));
    tone.setValue(new byte[]{3,-1,0,-1,7});
    link.applyTone(new Tone(4,6));
    assertNull(server.getLatestWrittenBytes());assertTrue(server.isClosed());
 }
 @Test public void unsupportedLayout(){
    connect(15); assertNull(reading); assertTrue(server.isClosed());
    link.set(Knob.LEVEL, 4); assertNull(server.getLatestWrittenBytes());
 }
 @Test public void changedWhileMovingSlider(){
    connect(31);
    volume.setValue(new byte[]{0});
    link.set(Knob.LEVEL, 15);
    assertEquals(0,reading.level);
    assertNull(server.getLatestWrittenBytes());
    assertTrue(msg.contains("变化"));
 }
 @Test public void invalidImmediatelyBeforeWrite(){
    connect(31);
    tone.setValue(new byte[]{5,-1,-1,0,3});
    link.set(Knob.TREBLE,8);
    assertNull(server.getLatestWrittenBytes());
    assertTrue(server.isClosed());
 }
 @Test public void lateCallbacksDiscarded(){
    connect(31); ShadowBluetoothGatt old=server; connect(31);
    old.notifyDisconnection(device.getAddress());
    assertNotNull(reading); assertTrue(old.isClosed()); assertFalse(server.isClosed());
    server.notifyDisconnection(device.getAddress());
    assertTrue(server.isClosed()); assertNull(reading);
 }
 @Test public void timeout(){
    link.connect(app,device);
    shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(13));
    assertTrue(msg.contains("超时"));
    assertTrue(shadowOf(shadowOf(device).getBluetoothGatts().get(0)).isClosed());
 }
 private android.widget.Button button(android.view.View v, String label){
    if(v instanceof android.widget.Button b && label.contentEquals(b.getText()))return b;
    if(v instanceof android.view.ViewGroup group)for(int i=0;i<group.getChildCount();i++){
       var child=button(group.getChildAt(i),label);
       if(child!=null)return child;
    }
    return null;
 }
 private AlertDialog openDialog(Activity page,String label){
    var key=button(page.getWindow().getDecorView(),label);
    assertNotNull(label,key);assertTrue(label,key.isEnabled());assertTrue(key.performClick());
    ShadowLooper.idleMainLooper();
    var d=ShadowAlertDialog.getLatestAlertDialog();assertTrue(d.isShowing());return d;
 }
 private void pick(AlertDialog d,int index){
    shadowOf(d).clickOnItem(index);
    ShadowLooper.idleMainLooper();
 }
 @Test public void favoriteSurvivesReopeningRestoresOnlyToneAndCanBeRemoved(){
    var i=new Intent(app, ActonActivity.class).putExtra("address",device.getAddress());
    try(var ctl=Robolectric.buildActivity(ActonActivity.class,i).setup()){
       ShadowLooper.idleMainLooper();readyServer(31);ShadowLooper.idleMainLooper();
       var d=openDialog(ctl.get(),"保存音色");
       assertTrue(shadowOf(d).getItems()[0].toString().contains("尚未保存"));
       pick(d,0);
       ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
       ShadowLooper.idleMainLooper();assertNull(server.getLatestWrittenBytes());
    }
    try(var ctl=Robolectric.buildActivity(ActonActivity.class,i).setup()){
       ShadowLooper.idleMainLooper();readyServer(31);ShadowLooper.idleMainLooper();
       var d=openDialog(ctl.get(),"切换音色");
       assertTrue(shadowOf(d).getItems()[0].toString().startsWith("桌面"));
       assertTrue(shadowOf(d).getItems()[3].toString().startsWith("低音"));
       pick(d,3);
       assertArrayEquals(new byte[]{7,-1,-1,-1,5},server.getLatestWrittenBytes());
       volume.setValue(new byte[]{3});
       pick(openDialog(ctl.get(),"切换音色"),0);
       assertArrayEquals(new byte[]{5,-1,-1,-1,6},server.getLatestWrittenBytes());
       assertArrayEquals(new byte[]{3},volume.getValue());
       pick(openDialog(ctl.get(),"保存音色"),0);
       ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
       ShadowLooper.idleMainLooper();
       assertEquals(3,shadowOf(openDialog(ctl.get(),"切换音色")).getItems().length);
    }
 }
 @Test public void unknownBindingDoesNotConnect(){
    Intent i=new Intent(app, ActonActivity.class).putExtra("address","02:05:03:00:01:00");
    try(ActivityController<ActonActivity> ctl=Robolectric.buildActivity(ActonActivity.class,i).setup()){
      ShadowLooper.idleMainLooper();
      assertTrue(shadowOf(device).getBluetoothGatts().isEmpty());
    }
 }
 @Test public void closeOnStop(){
    Intent i=new Intent(app, ActonActivity.class).putExtra("address",device.getAddress());
    try(ActivityController<ActonActivity> ctl=Robolectric.buildActivity(ActonActivity.class,i).setup()){
      ShadowLooper.idleMainLooper();
      readyServer(31);
      assertFalse(server.isClosed());
      ctl.pause().stop();
      assertTrue(server.isClosed());
    }
 }
}
