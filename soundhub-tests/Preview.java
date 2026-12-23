import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import android.text.Layout;
import io.github.omegadestroyer.pairfree.island.IslandActivity;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.android.controller.ActivityController;
import java.util.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="zh-rCN-w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Preview { public static class TestHome extends IslandActivity { int which=-1;String addr;protected void openAudio(int n,String a){which=n;addr=a;} protected void releaseAudio(){}
       protected String recentPower(int slot,String address){
           return slot==2 && address.equals("10:10:25:12:30:02") ? "左92%  右88%  盒75%  ·  10:18" : null;
       }
   }
   static List<TextView> find(View v){
       List<TextView> set=new ArrayList<>();
       if(v.getVisibility()!=View.VISIBLE)return set;
       if(v instanceof TextView)set.add((TextView)v);
       if(v instanceof ViewGroup){
           ViewGroup g=(ViewGroup)v;
           for(int i=0;i<g.getChildCount();i++)set.addAll(find(g.getChildAt(i)));
       }
       return set;
   }
   static void collect(View v,String filename) throws Exception{
       awaitPhotos();
       int w=v.getWidth(),h=v.getHeight();
       System.out.println("-- "+filename+" "+w+"x"+h);
       for(TextView t:find(v)){
           String desc=t.getText().toString().replace("\n"," ");
           if(desc.length()>45) desc=desc.substring(0,45);
           int[] loc={0,0};t.getLocationOnScreen(loc);
           Layout lay=t.getLayout();
           int cut=0;
           if(lay!=null)for(int i=0;i<lay.getLineCount();i++)cut+=lay.getEllipsisCount(i);
           if(!filename.endsWith("-gallery")&&!filename.endsWith("-consent")){
               Assert.assertEquals(desc+" truncated",0,cut);
               Assert.assertTrue(desc+" off screen",loc[0]>=0 && loc[0]+t.getWidth()<=w);
               if(t.isClickable()&&!t.isTextSelectable()&&!(t instanceof EditText)){
                   Assert.assertTrue("Button title must fit "+desc,t.getLineCount()==1);
                   boolean sufficient=false;
                   for(View u=t;u!=null;){
                       if(u.isClickable()&&u.getHeight()>=Math.round(48*t.getResources().getDisplayMetrics().density)&&u.getWidth()>=Math.round(48*t.getResources().getDisplayMetrics().density)){sufficient=true;break;}
                       u=(u.getParent() instanceof View)?(View)u.getParent():null;
                   }
                   Assert.assertTrue("Clickable target below 48dp "+desc,sufficient);
               }
           }
           System.out.println((t.isClickable()?"BTN ": "TXT ")+loc[0]+","+loc[1]+" "+t.getWidth()+"x"+t.getHeight()+" "+t.getLineCount()+"l "+cut+"cut "+desc);
       }
       if(!"NATIVE".equals("NATIVE"))return;
       Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
       Canvas c=new Canvas(b);
       v.draw(c);
       try(FileOutputStream f=new FileOutputStream(filename+".png")){
           if(!b.compress(Bitmap.CompressFormat.PNG,100,f))throw new IOException("compress");
       }
       b.recycle();
   }
   static ScrollView scroll(View v){
       if(v instanceof ScrollView)return (ScrollView)v;
       if(v instanceof ViewGroup){
           ViewGroup g=(ViewGroup)v;
           for(int i=0;i<g.getChildCount();i++){
               ScrollView child=scroll(g.getChildAt(i));
               if(child!=null)return child;
           }
       }
       return null;
   }
   static void checkEnd(View parent,String name) throws Exception{
       ScrollView target=scroll(parent);
       if(target==null || target.getChildCount()<1)return;
       int limit=target.getChildAt(0).getHeight()-target.getHeight();
       if(limit<=0)return;
       target.scrollTo(0,limit); ShadowLooper.idleMainLooper();
       Assert.assertTrue("could not reach "+name+" bottom",target.getScrollY()>=limit);
       System.out.println("Page scroll "+name+" "+limit+"px");
       Bitmap b=Bitmap.createBitmap(parent.getWidth(),parent.getHeight(),Bitmap.Config.ARGB_8888);
       parent.draw(new Canvas(b));
       try(FileOutputStream out=new FileOutputStream(name+"-bottom.png")){
           if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("compress");
       }finally{b.recycle();}
       target.scrollTo(0,0);
       ShadowLooper.idleMainLooper();
   }
    static void awaitPhotos() throws Exception {
       java.lang.reflect.Field pool=Class.forName("io.github.omegadestroyer.pairfree.island.IslandPhotos").getDeclaredField("IO");
       pool.setAccessible(true);
       ((java.util.concurrent.ExecutorService)pool.get(null)).submit(()->{}).get(12,java.util.concurrent.TimeUnit.SECONDS);
       ShadowLooper.idleMainLooper();
    }
    static void onePlusInsets(View base) throws Exception{
       ViewGroup content=(ViewGroup)base.findViewById(android.R.id.content);
       View page=content.getChildAt(0);
       System.out.println("Device dp 400x880 w="+base.getWidth()+" h="+base.getHeight()+" density="+base.getResources().getDisplayMetrics().densityDpi);
       Assert.assertEquals(1440,base.getWidth());
       Assert.assertEquals(3168,base.getHeight());
       Assert.assertEquals(576,base.getResources().getDisplayMetrics().densityDpi);
       page.dispatchApplyWindowInsets(new WindowInsets.Builder()
           .setInsets(WindowInsets.Type.statusBars(),android.graphics.Insets.of(0,120,0,0))
           .setInsets(WindowInsets.Type.displayCutout(),android.graphics.Insets.of(0,120,0,0))
           .setInsets(WindowInsets.Type.navigationBars(),android.graphics.Insets.of(0,0,0,80))
           .setVisible(WindowInsets.Type.systemBars(),true).build());
       ShadowLooper.idleMainLooper();
       Assert.assertEquals(120,page.getPaddingTop());
       Assert.assertEquals(80,page.getPaddingBottom());
       System.out.println("Insets top "+page.getPaddingTop()+" bottom "+page.getPaddingBottom());
    }
    @Test @Config(qualifiers="zh-rCN-w400dp-h880dp-576dpi") public void onePlus13()throws Exception{home("oneplus13");}
    @Test @Config(qualifiers="zh-rCN-w360dp-h800dp-night-xhdpi") public void dark()throws Exception{home("dark");}
    @Test @Config(qualifiers="zh-rCN-w320dp-h640dp-xhdpi",fontScale=1.3f) public void small()throws Exception{home("small");}
    static void home(String base) throws Exception {
       try(ActivityController<TestHome> ctl=Robolectric.buildActivity(TestHome.class).setup()){
           IslandActivity app=ctl.get();
           ShadowLooper.idleMainLooper();
           View root=app.getWindow().getDecorView();
           if(base.equals("oneplus13"))onePlusInsets(root);
           collect(root,base); checkEnd(root,base);
           Assert.assertEquals(8,find(root).stream().filter(t -> String.valueOf(t.getContentDescription()).endsWith(" 详情")).count());
           ctl.pause().stop().restart().start().resume();
           ShadowLooper.idleMainLooper();
       }
    }

    @Test @Config(qualifiers="zh-rCN-w400dp-h880dp-576dpi") public void allEightPaired()throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_SCAN);
        android.bluetooth.BluetoothAdapter bt=app.getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        Shadows.shadowOf(bt).setEnabled(true);
        Shadows.shadowOf(bt).setState(android.bluetooth.BluetoothAdapter.STATE_ON);
        String[] names={"Bose QC Earbuds Ⅱ","WH-1000XM3","WF-1000XM3","Marshall Acton Ⅲ","JBL GO 3","AirPods (2nd generation)","AirPods (第三代)","HUAWEI FreeClip 2","LE_WF-1000XM3","WH-1000XM5"};
        Set<android.bluetooth.BluetoothDevice> paired=new HashSet<>();
        for(int i=0;i<names.length;i++) {
            android.bluetooth.BluetoothDevice d=bt.getRemoteDevice("10:10:25:12:30:0"+i);
            Shadows.shadowOf(d).setName(names[i]);
            Shadows.shadowOf(d).setBondState(android.bluetooth.BluetoothDevice.BOND_BONDED);
            paired.add(d);
        }
        Shadows.shadowOf(bt).setBondedDevices(paired);
        try(ActivityController<TestHome> ctl=Robolectric.buildActivity(TestHome.class).setup()) {
           TestHome home=ctl.get(); ShadowLooper.idleMainLooper();
           View root=home.getWindow().getDecorView();
           onePlusInsets(root);
           List<TextView> keys=new ArrayList<>();
           for(TextView v:find(root))if("控制".equals(v.getText().toString()))keys.add(v);
           Assert.assertEquals(8, keys.size());
           collect(root,"paired");
           var audio=home.getSystemService(android.media.AudioManager.class);
           FeatureRoutes.output(audio,"10:10:25:12:30:02");
           home.onWindowFocusChanged(true);
           ShadowLooper.idleMainLooper();
           collect(root,"playing");
           Assert.assertTrue(find(root).stream().anyMatch(t->t.getText().toString().contains("左92%")));
           var now=find(root).stream().filter(t->"当前输出的媒体控制".equals(t.getContentDescription())).findFirst().orElseThrow();
           now.performClick();
           var open=Shadows.shadowOf(home).getNextStartedActivity();
           Assert.assertEquals("10:10:25:12:30:02",open.getStringExtra("address"));
           Assert.assertEquals(2,open.getIntExtra("slot",-1));
           FeatureRoutes.output(audio,"10:10:25:12:30:01");
           now.performClick();
           Assert.assertNull(Shadows.shadowOf(home).getNextStartedActivity());
           Assert.assertFalse(find(root).stream().anyMatch(t->t.getText().toString().contains("左92%")));
           for(int i=0;i<3;i++){
             keys.get(i).performClick();
             Assert.assertEquals(i,home.which); Assert.assertEquals("10:10:25:12:30:0"+i,home.addr);
           }
           keys.get(3).performClick();
           Intent opened=Shadows.shadowOf(home).getNextStartedActivity();
           Assert.assertEquals("10:10:25:12:30:03",opened.getStringExtra("address"));
           Assert.assertTrue(opened.getComponent().getClassName().endsWith(".ActonActivity"));
           keys.get(4).performClick();
           Intent media=Shadows.shadowOf(home).getNextStartedActivity();
           Assert.assertEquals("10:10:25:12:30:04",media.getStringExtra("address"));
           Assert.assertTrue(media.getComponent().getClassName().endsWith(".MediaActivity"));
           for (int i=5;i<8;i++) {
              keys.get(i).performClick();
              Assert.assertEquals(i,home.which);
              Assert.assertEquals("10:10:25:12:30:0"+i,home.addr);
           }
           Shadows.shadowOf(bt).setBondedDevices(Collections.emptySet());
           keys.get(2).performClick();
           AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
           Assert.assertTrue(dialog!=null && dialog.isShowing());
           dialog.dismiss();
        }
    }

}
