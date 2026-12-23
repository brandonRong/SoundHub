// SPDX-License-Identifier: GPL-3.0-only
import android.Manifest;
import android.os.ParcelUuid;
import io.github.omegadestroyer.pairfree.Hub;
import io.github.omegadestroyer.pairfree.protocol.sony.SonyWire;
import io.github.omegadestroyer.pairfree.protocol.bose.BoseService;
import io.github.omegadestroyer.pairfree.bluetooth.Paired;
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
public class HubRoutes {
 BluetoothAdapter bt;
 Application app;
 @Before public void start(){
   app=RuntimeEnvironment.getApplication();
   shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT);
   bt=app.getSystemService(BluetoothManager.class).getAdapter();
   shadowOf(bt).setState(BluetoothAdapter.STATE_ON);
   shadowOf(bt).setEnabled(true);
 }
 BluetoothDevice device(int id,String name,int type){
    BluetoothDevice d=ShadowBluetoothDevice.newInstance(String.format(Locale.ROOT,"1A:24:33:42:59:%02X",id));
    shadowOf(d).setName(name);shadowOf(d).setType(type);shadowOf(d).setBondState(BluetoothDevice.BOND_BONDED);
    return d;
 }
 @Test public void canonicalModelsAndSpeakers() {
   BluetoothDevice a=device(5,"AirPods (第 2 代)",3);
   BluetoothDevice b=device(6,"小明的 AirPods 3",3);
   BluetoothDevice c=device(7,"HUAWEI FreeClip 2",3);
   shadowOf(bt).setBondedDevices(new LinkedHashSet<>(Arrays.asList(a,b,c,device(4,"JBL GO 3",3),device(3,"ACTON III",3))));
   Hub hub=new Hub(app);
   Map<String,Paired> m=new HashMap<>();
   for (Paired p:hub.pairedEarbuds())m.put(p.getAddress(),p);
   assertEquals(3,m.size());
   assertEquals("AirPods (2nd generation)",m.get(a.getAddress()).getName());
   assertEquals("AirPods (3rd generation)",m.get(b.getAddress()).getName());
   assertEquals("FreeClip 2",m.get(c.getAddress()).getModel());
   assertEquals("HUAWEI",m.get(c.getAddress()).getBrand().name());
   assertEquals("APPLE",m.get(a.getAddress()).getBrand().name());
 }
 @Test public void twoPlainAirPodsUseDifferentConfirmedAssociations() {
   BluetoothDevice a=device(5,"AirPods",3), b=device(6,"AirPods",3);
   shadowOf(bt).setBondedDevices(new LinkedHashSet<>(Arrays.asList(a,b)));
   app.getSharedPreferences("island",0).edit().putString("device5",b.getAddress()).putString("device6",a.getAddress()).apply();
   Hub hub=new Hub(app);
   List<Paired> all=hub.pairedEarbuds();
   assertEquals(2,all.size());
   for (Paired p:all)assertEquals(p.getAddress().equals(a.getAddress())?"AirPods (3rd generation)":"AirPods (2nd generation)",p.getName());
 }
 @Test public void modelAndServiceForThreeHeadphones(){
   BluetoothDevice qc=device(1,"QC Earbuds Ⅱ",3),wh=device(2,"WH1000XM3",1),wf=device(3,"ＷＦ－１０００ＸＭ３",3);
   shadowOf(qc).setUuids(new ParcelUuid[]{ParcelUuid.fromString(BoseService.BMAP)});
   shadowOf(bt).setBondedDevices(new LinkedHashSet<>(Arrays.asList(qc,wh,wf,device(4,"Marshall Acton III",3))));
   Hub hub=new Hub(app);
   Map<String,Paired> m=new HashMap<>();
   for(Paired p:hub.pairedEarbuds())m.put(p.getAddress(),p);
   assertEquals(3,m.size());
   assertEquals("Bose QC Earbuds II",m.get(qc.getAddress()).getName());
   assertEquals(BoseService.BMAP,m.get(qc.getAddress()).getService());
   assertEquals("WH-1000XM3",m.get(wh.getAddress()).getModel());
   assertEquals(SonyWire.SET1_SERVICE,m.get(wh.getAddress()).getService());
   assertEquals("WF-1000XM3",m.get(wf.getAddress()).getModel());
   assertEquals(SonyWire.SET2_SERVICE,m.get(wf.getAddress()).getService());
   shadowOf(wf).setUuids(new ParcelUuid[]{ParcelUuid.fromString(SonyWire.SET1_SERVICE)});
   for(Paired p:hub.pairedEarbuds())if(p.getAddress().equals(wf.getAddress()))assertEquals(SonyWire.SET1_SERVICE,p.getService());
 }
 @Test public void manualLinkOnlyAfterSelection(){
   BluetoothDevice d=device(1,"My travel pair",3);
   shadowOf(bt).setBondedDevices(Collections.singleton(d));
   Hub hub=new Hub(app); assertTrue(hub.pairedEarbuds().isEmpty());
   app.getSharedPreferences("island",0).edit().putString("device1",d.getAddress()).apply();
   assertEquals("WH-1000XM3",hub.pairedEarbuds().get(0).getModel());
   app.getSharedPreferences("island",0).edit().remove("device1").apply();
   assertTrue(hub.pairedEarbuds().isEmpty());
 }
}
