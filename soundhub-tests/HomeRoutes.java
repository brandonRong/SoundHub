// SPDX-License-Identifier: GPL-3.0-only
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import io.github.omegadestroyer.pairfree.island.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.android.controller.ActivityController;
import java.util.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w400dp-h880dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
public class HomeRoutes {
 public static class Home extends IslandActivity {
   int slot=-99;
   String target;
   protected void openAudio(int id,String address) {slot=id;target=address;}
   protected void releaseAudio(){}
 }
 ActivityController<Home> ctrl;
 Home h;
 BluetoothAdapter bt;
 Application app;
 @Before public void start(){
   app=RuntimeEnvironment.getApplication();
   shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT);
   bt=app.getSystemService(BluetoothManager.class).getAdapter();
   shadowOf(bt).setState(BluetoothAdapter.STATE_ON);
   shadowOf(bt).setEnabled(true);
 }
 @After public void end(){ if(ctrl!=null)ctrl.close(); }
 BluetoothDevice device(int id,String name,int type){
    BluetoothDevice d=ShadowBluetoothDevice.newInstance(String.format(Locale.ROOT,"1A:24:33:42:59:%02X",id));
    shadowOf(d).setName(name);shadowOf(d).setType(type);shadowOf(d).setBondState(BluetoothDevice.BOND_BONDED);
    return d;
 }
 void launch(BluetoothDevice... ds) {
    shadowOf(bt).setBondedDevices(new LinkedHashSet<>(Arrays.asList(ds)));
    ctrl=Robolectric.buildActivity(Home.class).setup();h=ctrl.get();
 }
 View find(View v,String label){
   if(label.equals(v.getContentDescription()))return v;
   if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
     var x=find(g.getChildAt(i),label);if(x!=null)return x;
   }
   return null;
 }
 View card(String name){View v=find(h.getWindow().getDecorView(),name);assertNotNull(name,v);return v;}
 @Test public void switchAllFourAndIgnoreLowEnergyTwins() {
   BluetoothDevice qc=device(1,"Bose QC Earbuds Ⅱ",3),wh=device(2,"WH-1000XM3",1),
      wf=device(3,"WF-1000XM3",3),sp=device(4,"Marshall Acton Ⅲ",3),le=device(5,"WF-1000XM3",2);
   launch(sp,le,wf,wh,qc);
   for(int i:new int[]{2,1,0,2}){
      assertTrue(card(IslandModels.NAME[i]+" 控制").performClick());
      assertEquals(i,h.slot);
      assertEquals(new BluetoothDevice[]{qc,wh,wf}[i].getAddress(),h.target);
   }
   assertTrue(card("Acton III").performClick());
   Intent intent=shadowOf(h).getNextStartedActivity();
   assertNotNull(intent);
   assertEquals(ActonActivity.class.getName(),intent.getComponent().getClassName());
   assertEquals(sp.getAddress(),intent.getStringExtra("address"));
   assertTrue(card("全部耳机").performClick());assertNull(h.target);assertEquals(-1,h.slot);
 }
 @Test public void oneLocalAliasDoesNotOverrideRemoteModel() {
    BluetoothDevice wh=device(1,"WH-1000XM3",3);shadowOf(wh).setAlias("WF-1000XM3");
    launch(wh);card("WH-1000XM3").performClick();assertEquals(1,h.slot);
    assertEquals(wh.getAddress(),h.target);
    card("WF-1000XM3").performClick();assertNotNull(ShadowAlertDialog.getLatestAlertDialog());
    assertEquals(1,h.slot);
 }
 @Test public void requiresChoiceForTwoDevicesOfOneModel() {
    BluetoothDevice x=device(1,"WF-1000XM3",3),y=device(2,"WF-1000XM3",1);
    launch(x,y);card("WF-1000XM3").performClick();assertNull(h.target);
    AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dlg);
    assertEquals(2,dlg.getListView().getCount());
    shadowOf(dlg).clickOnItem(1);assertEquals(2,h.slot);
    assertEquals(y.getAddress(),h.target);
 }
 @Test public void staleDeviceCannotBeOpened() {
    launch(device(1,"Bose QuietComfort Earbuds II",3));
    shadowOf(bt).setBondedDevices(Collections.emptySet());
    card("QC Earbuds II").performClick();assertNull(h.target);
    assertNotNull(ShadowAlertDialog.getLatestAlertDialog());
 }
 @Test public void noConnectPermissionNoControl(){
    shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT);
    launch(device(1,"Bose QC Earbuds II",3));
    TextView v=(TextView)card("QC Earbuds II 授权");
    assertEquals("授权",v.getText().toString());v.performClick();assertNull(h.target);
 }
 @Test public void bluetoothOffOpensSystemSettings(){
    shadowOf(bt).setEnabled(false);shadowOf(bt).setState(BluetoothAdapter.STATE_OFF);
    launch(device(1,"WH-1000XM3",1));card("WH-1000XM3").performClick();
    assertNull(h.target);assertEquals(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,shadowOf(h).getNextStartedActivity().getAction());
 }
 @Test public void genericAirPodsCanBeLinkedOneAtATime() {
    BluetoothDevice one=device(1,"AirPods",3), two=device(2,"AirPods",3);
    launch(two,one);
    for(int i=0;i<2;i++) {
        card(IslandModels.NAME[5+i]).performClick();
        AlertDialog pairing=ShadowAlertDialog.getLatestAlertDialog();
        pairing.getButton(AlertDialog.BUTTON_NEUTRAL).performClick(); ShadowLooper.idleMainLooper();
        AlertDialog choice=ShadowAlertDialog.getLatestAlertDialog();
        assertEquals(2-i,choice.getListView().getCount());
        shadowOf(choice).clickOnItem(0);ShadowLooper.idleMainLooper();
        AlertDialog confirm=ShadowAlertDialog.getLatestAlertDialog();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick();ShadowLooper.idleMainLooper();
        assertEquals(i+5,h.slot);
        assertEquals((i==0?one:two).getAddress(),h.target);
    }
    card("AirPods 2").performClick();
    assertEquals(one.getAddress(),h.target);
    card("AirPods 3").performClick();
    assertEquals(two.getAddress(),h.target);
    card("AirPods 2 详情").performClick();
    AlertDialog options=ShadowAlertDialog.getLatestAlertDialog();
    shadowOf(options).clickOnItem(options.getListView().getCount()-1);ShadowLooper.idleMainLooper();
    assertFalse(app.getSharedPreferences("island",0).contains("device5"));
    assertEquals(two.getAddress(),app.getSharedPreferences("island",0).getString("device6",null));
 }
 @Test public void staleSelectionCannotStartControl() {
    BluetoothDevice one=device(1,"AirPods 3",3), two=device(2,"AirPods 3",3);
    launch(one,two);
    card("AirPods 3").performClick();
    AlertDialog choice=ShadowAlertDialog.getLatestAlertDialog();
    shadowOf(bt).setBondedDevices(Collections.singleton(two));
    shadowOf(choice).clickOnItem(0);
    assertNull(h.target);
 }
 @Test public void releaseAndDevelopmentLinksStaySeparate() {
    launch();
    String[] targets={"https://gitcode.com/brandonRong/SoundHub","https://github.com/brandonRong/SoundHub","https://github.com/Omega-Destroyer/PairFree/releases/latest",
        "https://github.com/Omega-Destroyer/PairFree/compare/"+FeedbackReport.BASE+"...main"};
    for(int i=0;i<targets.length;i++){
        card("版本与更新  ·  PairFree "+FeedbackReport.BASE).performClick();
        shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(i);
        assertEquals(targets[i],shadowOf(h).getNextStartedActivity().getDataString());
    }
 }
}
