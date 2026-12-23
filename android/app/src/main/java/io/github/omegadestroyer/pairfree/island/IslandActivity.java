// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;
import static io.github.omegadestroyer.pairfree.island.IslandModels.*;

/** SoundHub's local device shelf. No polling, network, pairing or writes on launch. */
@SuppressLint({"MissingPermission","SetTextI18n"})
public abstract class IslandActivity extends IslandPage {
    protected abstract void openAudio(int slot, String address);
    protected abstract void releaseAudio();
    private final TextView[] state = new TextView[COUNT];
    private final TextView[] action = new TextView[COUNT];
    private final ArrayList<List<BluetoothDevice>> matches = new ArrayList<>();
    private final ArrayList<BluetoothDevice> selectable = new ArrayList<>();
    private final IslandArt[] photos = new IslandArt[COUNT];
    private final Set<BluetoothDevice> live = new HashSet<>();
    private BluetoothAdapter adapter;
    private BluetoothProfile a2dp;
    private TextView summary, subtitle, access, mediaKey, chooseKey;
    private LinearLayout outputRow;
    private MediaOutput.Watch outputWatch;
    private String activeAddress;
    private int activeSlot = -1;
    private boolean on, visible;
    private int pending = -1;
    private SharedPreferences prefs;
    private final BluetoothProfile.ServiceListener listener = new BluetoothProfile.ServiceListener() {
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (!visible || !allowed()) { adapter.closeProfileProxy(profile, proxy); return; }
            a2dp=proxy; refresh();
        }
        public void onServiceDisconnected(int profile) { a2dp=null; if (visible) refresh(); }
    };
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { if (visible) refresh(); }
    };
    private boolean allowed() { return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED; }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs=getSharedPreferences("island", MODE_PRIVATE);
        BluetoothManager m=getSystemService(BluetoothManager.class);
        adapter=m==null?null:m.getAdapter();
        for(int n=0;n<COUNT;n++) matches.add(new ArrayList<>());
        if (b!=null) pending=b.getInt("pending",-1);
        build();
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("pending",pending); }
    @Override protected void onStart() {
        super.onStart(); visible=true;
        IntentFilter f=new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
        // These protected broadcasts only invalidate the view. Never trust any extras.
        if(Build.VERSION.SDK_INT>=33) registerReceiver(changes,f,Context.RECEIVER_EXPORTED);
        else registerReceiver(changes,f);
        watchAudio();
        outputWatch = new MediaOutput.Watch(this, this::refreshOutput);
    }
    private void watchAudio() {
        if (adapter!=null && allowed() && a2dp==null) {
            try { adapter.getProfileProxy(this, listener, BluetoothProfile.A2DP); } catch(SecurityException ignored) { }
        }
    }
    @Override protected void onResume() {
        super.onResume();
        for (IslandArt photo : photos) photo.reload();
        refresh();
    }
    @Override protected void onStop() {
        visible=false;
        unregisterReceiver(changes);
        if (outputWatch != null) { outputWatch.close(); outputWatch = null; }
        if(a2dp!=null){ adapter.closeProfileProxy(BluetoothProfile.A2DP,a2dp); a2dp=null; }
        super.onStop();
    }
    private void refresh() {
        for(List<BluetoothDevice> list:matches) list.clear();
        selectable.clear();
        on=false;
        live.clear();
        try {
            on=allowed() && adapter!=null && adapter.isEnabled();
            if(on) {
                if(a2dp!=null)live.addAll(a2dp.getConnectedDevices());
                Map<String,?> associations=prefs.getAll();
                for(BluetoothDevice d:adapter.getBondedDevices()) {
                    if(d.getType()==BluetoothDevice.DEVICE_TYPE_LE)continue;
                    String name=d.getName(), alias=d.getAlias();
                    int n=resolve(name,alias,d.getAddress(),associations);
                    if(n>=0) {
                        matches.get(n).add(d);
                        continue;
                    }
                    BluetoothClass bc=d.getBluetoothClass();
                    boolean audio=bc!=null && bc.getMajorDeviceClass()==BluetoothClass.Device.Major.AUDIO_VIDEO;
                    boolean pods=name!=null && name.toLowerCase(Locale.ROOT).contains("airpods");
                    if((audio || pods || live.contains(d)) && canAssociate(name)) selectable.add(d);
                }
            }
        } catch(SecurityException | IllegalStateException lost) {
            on=false;
            for(List<BluetoothDevice> list:matches) list.clear();
            selectable.clear();
        }
        refreshOutput();
    }

    protected String recentPower(int slot, String address) { return null; }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus && visible) refreshOutput();
    }

    protected final void refreshOutput() {
        if (!visible || outputRow == null) return;
        String route = on ? MediaOutput.address(this) : null;
        int linked = 0;
        activeSlot = -1;
        activeAddress = null;
        for(int i=0;i<COUNT;i++) {
            List<BluetoothDevice> targets=matches.get(i);
            boolean output = route != null && targets.stream().anyMatch(d -> route.equals(d.getAddress()));
            if(output) { activeSlot = i; activeAddress = route; }
            boolean active=on && (output || !Collections.disjoint(live,targets));
            if(active)linked++;
            state[i].setText(!allowed()?"等待授权":!on?"蓝牙已关":output?"当前输出":active?"音频已连接":targets.isEmpty()?"尚未配对":targets.size()>1?"选择设备":"已配对");
            state[i].setTextColor(active?pine:secondary);
            action[i].setText(!allowed()?"授权":!on?"开启":targets.isEmpty()?"配对":"控制");
            action[i].setContentDescription(NAME[i]+" "+action[i].getText());
            state[i].setContentDescription(NAME[i]+" "+state[i].getText());
            action[i].setTextColor(active?paper:pine);
            action[i].setBackground(shape(active?pine:mint,18));
        }
        String power = activeSlot < 0 ? null : recentPower(activeSlot, activeAddress);
        String heading = activeSlot >= 0 ? NAME[activeSlot] :
                linked > 0 ? linked + " 台已连接" : "我的设备";
        String hint = activeSlot >= 0 ? (power == null ? "当前媒体输出" : power) :
                linked > 0 ? "尚未确认当前输出" : "点设备进入控制，点照片换图";
        summary.setText(!allowed() ? "授权附近设备后，可查看连接状态" : !on ? "请先开启蓝牙" : heading);
        summary.setTextColor(on && activeSlot >= 0 ? paper : ink);
        subtitle.setText(hint);
        subtitle.setTextColor(activeSlot >= 0 ? color(0xffd1ede2,0xff163e32) : secondary);
        subtitle.setVisibility(on ? View.VISIBLE : View.GONE);
        mediaKey.setVisibility(activeSlot >= 0 ? View.VISIBLE : View.GONE);
        chooseKey.setVisibility(on ? View.VISIBLE : View.GONE);
        chooseKey.setText(activeSlot < 0 ? "选择输出" : "切换");
        chooseKey.setContentDescription("切换媒体输出");
        outputRow.setBackground(shape(activeSlot >= 0 ? pine : tint, 18));
        access.setText(!allowed()?"授权蓝牙":"蓝牙设置");
        access.setContentDescription(access.getText());
    }
    private void nowPlaying() {
        int was = activeSlot;
        String target = activeAddress;
        refresh();
        if(was < 0 || was != activeSlot || !Objects.equals(target, activeAddress)) {
            message("媒体输出已变化，请重新选择");
            return;
        }
        openMedia(was, target);
    }

    private void request(int n) {
        pending=n;
        requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},72);
    }
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] grants) {
        super.onRequestPermissionsResult(req,perms,grants);
        if(req!=72)return;
        int n=pending;pending=-1;watchAudio();refresh();
        IslandLog.record(this,n,allowed()?IslandLog.Event.PERMISSION_GRANTED:IslandLog.Event.NO_PERMISSION);
        if(allowed()){ if(n>=0 && n<COUNT) open(n); }
        else new AlertDialog.Builder(this).setTitle("需要附近设备权限")
            .setMessage("在应用权限中允许「附近设备」，才能识别并控制本机已配对的设备。")
            .setPositiveButton("应用设置",(d,i)->settings(true)).setNegativeButton("取消",null).show();
    }
    private void open(int n) {
        if(!allowed()){request(n);return;}
        refresh();
        if(!on){IslandLog.record(this,n,IslandLog.Event.BLUETOOTH_OFF);settings(false);return;}
        List<BluetoothDevice> choices=new ArrayList<>(matches.get(n));
        if(choices.size()==1){go(n,choices.get(0));return;}
        if(!choices.isEmpty()){pick(n,choices,false);return;}
        IslandLog.record(this,n,IslandLog.Event.PAIR);
        String note = isAirPods(n) ? "如果只显示 AirPods，用「关联设备」手动选择。第二代耳机型号为 A2031、A2032，第三代为 A2564、A2565。"
                : n==ACTON ? "配对时选择音箱名，不要选带 LE 前缀的项目。"
                : n==GO ? "请在手机媒体输出中选中这台音箱。"
                : "设备已改名时，可手动关联。打开控制前请退出占用控制通道的原厂应用。";
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(NAME[n]+" 配对")
            .setMessage("先在系统蓝牙中连接 "+NAME[n]+"，再返回声屿。"+note)
            .setPositiveButton("蓝牙设置",(d,i)->settings(false)).setNegativeButton("取消",null);
        if(n!=ACTON && !selectable.isEmpty()) b.setNeutralButton("关联设备",(d,i)->pick(n,new ArrayList<>(selectable),true));
        b.show();
    }
    private void pick(int n,List<BluetoothDevice> devices,boolean save) {
        pick(n,devices,save,false);
    }
    private void pick(int n,List<BluetoothDevice> devices,boolean save,boolean media) {
        if(!allowed())return;
        String[] lines=new String[devices.size()];
        devices.sort(Comparator.<BluetoothDevice,Boolean>comparing(d->!live.contains(d))
                .thenComparing(BluetoothDevice::getAddress));
        try {
            for(int i=0;i<devices.size();i++) {
                BluetoothDevice d=devices.get(i);
                String name=d.getAlias()!=null?d.getAlias():d.getName();
                lines[i]=(name==null?"蓝牙设备":name)+"  ·  "+d.getAddress().substring(12)
                        +(live.contains(d)?"  ·  已连接":"");
            }
        } catch(SecurityException e) { refresh();return; }
        new AlertDialog.Builder(this).setTitle("请选择你的 "+NAME[n]).setItems(lines,(box,i)->{
            BluetoothDevice d=devices.get(i);
            if(media){media(n,d);return;}
            if(!save){go(n,d);return;}
            new AlertDialog.Builder(this).setTitle("确认设备型号").setMessage("确认 "+lines[i]+" 是 "+NAME[n]+" 后再继续。长按卡片可解除关联。")
                .setPositiveButton("关联",(a,j)->{
                    refresh();
                    if(!on || !selectable.contains(d)){message("配对信息已变化，请重新选择");return;}
                    SharedPreferences.Editor e=prefs.edit();
                    for(int s=0;s<COUNT;s++)if(d.getAddress().equals(prefs.getString("device"+s,""))) e.remove("device"+s);
                    e.putString("device"+n,d.getAddress()).apply();
                    IslandLog.record(this,n,IslandLog.Event.BIND);
                    go(n,d);
                }).setNegativeButton("取消",null).show();
        }).setNegativeButton("取消",null).show();
    }
    private void go(int slot,BluetoothDevice d) {
        refresh();
        if(!on || !matches.get(slot).contains(d)){
            message("配对信息已变化，请重新选择");
            return;
        }
        IslandLog.record(this,slot,IslandLog.Event.OPEN);
        if(slot==GO) openMedia(slot,d.getAddress());
        else if(slot==ACTON) startActivity(new Intent(this,ActonActivity.class).putExtra("address",d.getAddress()));
        else openAudio(slot,d.getAddress());
    }
    private void media(int slot, BluetoothDevice device) {
        refresh();
        if(!on || !matches.get(slot).contains(device)) { message("配对信息已变化，请重新选择"); return; }
        openMedia(slot, device.getAddress());
    }

    protected void openMedia(int slot, String address) {
        MediaActivity.open(this, slot, address);
    }
    private void settings(boolean app) {
        try {startActivity(app?new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())):new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}
        catch(ActivityNotFoundException e){Toast.makeText(this,"请在系统设置中打开蓝牙或权限管理",Toast.LENGTH_LONG).show();}
    }
    private void vendor(int n) {
        Intent intent=getPackageManager().getLaunchIntentForPackage(PACKAGE[n]);
        if(intent!=null){
            try {if(n!=ACTON)releaseAudio();startActivity(intent);return;}
            catch(ActivityNotFoundException|SecurityException ignored){ }
        }
        new AlertDialog.Builder(this).setTitle(APP[n]).setMessage("未能打开原厂应用。请从手机应用商店查找并安装 "+APP[n]+"。")
            .setPositiveButton("知道了",null).show();
    }
    private void photo(int n) {
        startActivity(new Intent(this,PhotoActivity.class).putExtra("slot",n));
    }
    private void detail(int n) {
        ArrayList<String> items=new ArrayList<>();
        ArrayList<Runnable> handlers=new ArrayList<>();
        if (APP[n]!=null) {
            items.add("打开 "+APP[n]); handlers.add(()->vendor(n));
        }
        if (allowed() && !matches.get(n).isEmpty()) {
            ArrayList<BluetoothDevice> targets = new ArrayList<>(matches.get(n));
            items.add(isAirPods(n) ? "媒体控制与开盖估算" : "使用手机媒体控制");
            handlers.add(() -> {
                if(targets.size()==1) media(n,targets.get(0));
                else pick(n,targets,false,true);
            });
        }
        items.add("功能说明"); handlers.add(()->new AlertDialog.Builder(this).setTitle(NAME[n])
                .setMessage(DETAIL[n]+(APP[n]==null?"":"\n\n控制项以实际读数为准。打开原厂耳机应用会释放声屿的控制通道。"))
                .setPositiveButton("知道了",null).show());
        items.add("更换或恢复照片"); handlers.add(()->photo(n));
        items.add("品牌资料"); handlers.add(()->browser(PRODUCT[n]));
        if(prefs.contains("device"+n)) {
            items.add("解除手动关联"); handlers.add(()->{
                prefs.edit().remove("device"+n).apply();
                IslandLog.record(this,n,IslandLog.Event.UNBIND);
                refresh();
            });
        }
        new AlertDialog.Builder(this).setTitle(BRAND[n]+"  "+NAME[n])
                .setItems(items.toArray(new String[0]),(d,i)->handlers.get(i).run())
                .setNegativeButton("关闭",null).show();
    }
    private void about(){
        new AlertDialog.Builder(this).setTitle("声屿  " + io.github.omegadestroyer.pairfree.BuildConfig.VERSION_NAME)
            .setMessage("先在系统蓝牙中完成配对。点控制进入设备页，点照片可换图，长按卡片可查看功能说明。找不到已改名设备时，点配对再选「关联设备」。\n\n首页可切换媒体输出。实际电量读数会在当前输出下保留最多 30 分钟，时间是本次首次读到电量或电量变化的时刻。长按设备可直接使用媒体控制。专用连接失败时，请先退出原厂应用。\n\n本应用无联网权限。打开网页和提交反馈需由你操作。应用内的本机日志可暂停、清空和导出。\n\n基于 PairFree "+FeedbackReport.BASE+"，遵循 GNU GPL v3。Acton III 参考 anpct/marshall-acton3-ble（MIT）。本应用与各品牌无隶属关系。")
            .setPositiveButton("完成",null).setNeutralButton("应用设置",(d,i)->settings(true))
            .setNegativeButton("开源许可",(d,i)->licenses()).show();
    }
    private void updates() {
        new AlertDialog.Builder(this).setTitle("版本与更新")
            .setItems(new String[]{"GitCode  ·  声屿项目", "GitHub  ·  声屿项目", "PairFree  ·  最新正式版",
                    "对比 "+FeedbackReport.BASE+" 之后的改动"},(d,which)->{
                if (which==0) browser(FeedbackReport.GITCODE_PROJECT);
                else if (which==1) browser(FeedbackReport.PROJECT);
                else if (which==2) browser(FeedbackReport.UPSTREAM+"/releases/latest");
                else browser(FeedbackReport.UPSTREAM+"/compare/"+FeedbackReport.BASE+"...main");
            }).setNegativeButton("关闭",null).show();
    }
    private void licenses(){
        try(java.io.InputStream stream=getAssets().open("soundhub-notices.txt");
            java.util.Scanner s=new java.util.Scanner(stream,"UTF-8").useDelimiter("\\A")){
            TextView t=label(s.hasNext()?s.next():"",13,ink,false);t.setPadding(dp(20),dp(12),dp(20),dp(16));t.setTextIsSelectable(true);
            ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(paper);scroll.addView(t);
            new AlertDialog.Builder(this).setTitle("开源许可").setView(scroll).setPositiveButton("关闭",null).show();
        }catch(java.io.IOException e){ Toast.makeText(this,"请查看随附源码中的 LICENSE",Toast.LENGTH_LONG).show(); }
    }
    private void build(){
        Configuration conf=getResources().getConfiguration();
        LinearLayout heading=row(false);add(body,heading,0);
        LinearLayout word=row(true);heading.addView(word,flex());
        TextView eyebrow=label("SOUNDHUB",11,pine,true);eyebrow.setLetterSpacing(.2f);add(word,eyebrow,0);
        add(word,label("声屿",34,ink,true),3);
        TextView feedback=button(compact?"反馈":"日志反馈",pine,mint,
                ()->startActivity(new Intent(this,FeedbackActivity.class)));
        heading.addView(feedback,lp(-2,-2,0));
        heading.addView(new Space(this),lp(8,1,0));
        access=button("蓝牙设置",paper,pine,()->{if(allowed())settings(false);else request(-1);});
        heading.addView(access,lp(-2,-2,0));
        outputRow=row(false);
        outputRow.setPadding(dp(12),dp(5),dp(6),dp(5));
        LinearLayout current=row(true);
        summary=label("",14,ink,true);
        subtitle=label("",compact?11:12,secondary,false);
        add(current,summary,0);add(current,subtitle,2);
        outputRow.addView(current,flex());
        mediaKey=button("媒体",pine,paper,this::nowPlaying);
        mediaKey.setContentDescription("当前输出的媒体控制");
        outputRow.addView(mediaKey,lp(-2,-2,0));
        outputRow.addView(new Space(this),lp(6,1,0));
        chooseKey=button("切换",pine,mint,()->MediaOutput.choose(this));
        outputRow.addView(chooseKey,lp(-2,-2,0));
        add(body,outputRow,10);
        LinearLayout pair=null;
        boolean grid=!compact && conf.screenWidthDp>=370;
        boolean shortCard=grid && conf.screenWidthDp>=390 && conf.fontScale<=1.05f;
        if(shortCard)body.setPadding(dp(Math.max(16,(conf.screenWidthDp-520)/2)),dp(14),
                dp(Math.max(16,(conf.screenWidthDp-520)/2)),dp(20));
        for(int i=0;i<COUNT;i++){
            final int n=i;
            LinearLayout card=row(grid);
            card.setBackground(shape(panel,22));
            int pad=dp(10);
            if(shortCard)card.setPadding(dp(9),dp(9),dp(9),dp(9));
            else card.setPadding(pad,grid?dp(5):pad,pad,grid?dp(7):pad);
            if(grid) {
                if(i%2==0){pair=row(false);pair.setBaselineAligned(false);add(body,pair,shortCard?8:i==0?14:10);}
                else pair.addView(new Space(this),lp(10,1,0));
                pair.addView(card,flex());
            } else add(body,card,i==0?16:10);
            TextView brand=label(BRAND[i],11,i==ACTON?warm:pine,true);
            brand.setLetterSpacing(.13f);
            TextView name=label(NAME[i],grid?16:compact?15:17,ink,true);
            state[i]=label("",12,secondary,false);
            action[i]=button("控制",pine,mint,()->open(n));
            action[i].setPadding(0,0,0,0);
            TextView more=button(grid?"•••":"详情",secondary,Color.TRANSPARENT,()->detail(n));
            more.setPadding(0,0,0,0);
            more.setContentDescription(NAME[n]+" 详情");
            photos[i]=new IslandArt(this,i);
            tap(photos[i],()->photo(n),NAME[n]+" 更换照片");
            photos[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            photos[i].setOnLongClickListener(v -> {detail(n); return true;});
            if(shortCard){
                FrameLayout frame=new FrameLayout(this);
                frame.addView(photos[i],new FrameLayout.LayoutParams(-1,-1));
                more.setTextColor(0xff455e54);
                more.setTextSize(12);
                more.setGravity(Gravity.TOP|Gravity.END);
                more.setPadding(0,dp(3),dp(6),0);
                if(i==ACTON)more.setTextColor(0xff9baba6);
                frame.addView(more,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.END|Gravity.TOP));
                card.addView(frame,lp(-1,81,0));
                LinearLayout contents=row(false);
                LinearLayout info=row(true);
                info.setPadding(dp(2),0,dp(2),0);
                brand.setTextSize(10);
                name.setTextSize(14);
                state[i].setTextSize(11);
                add(info,brand,0);add(info,name,2);add(info,state[i],1);
                contents.addView(info,flex());
                contents.addView(action[i],lp(48,48,0));
                add(card,contents,7);
            }else if(grid){
                LinearLayout top=row(false);
                brand.setPadding(dp(3),0,0,0);top.addView(brand,flex());
                top.addView(more,lp(48,48,0));add(card,top,0);
                card.addView(photos[i],lp(-1,92,-2));
                name.setPadding(dp(3),0,0,0);
                add(card,name,8);
                LinearLayout footer=row(false);
                state[i].setPadding(dp(3),0,0,0);footer.addView(state[i],flex());
                footer.addView(action[i],lp(54,-2,0));add(card,footer,4);
            }else{
                int size=compact?70:84;
                card.addView(photos[i],lp(size,size,0));
                LinearLayout info=row(true);
                info.setPadding(dp(compact?9:12),0,dp(3),0);
                card.addView(info,flex());
                add(info,brand,0);add(info,name,4);add(info,state[i],7);
                LinearLayout buttons=row(true);card.addView(buttons,lp(-2,-2,0));
                buttons.addView(action[i],lp(58,-2,0));buttons.addView(more,lp(58,-2,0));
            }
            tap(card,()->open(n),NAME[i]);
            card.setOnLongClickListener(v->{detail(n);return true;});
        }
        LinearLayout foot=row(false);add(body,foot,16);
        foot.addView(button("全部耳机",pine,tint,()->openAudio(-1,null)),flex());
        foot.addView(new Space(this),lp(10,1,0));
        foot.addView(button("使用帮助",pine,tint,this::about),flex());
        add(body,button("版本与更新  ·  PairFree "+FeedbackReport.BASE,pine,Color.TRANSPARENT,this::updates),8);
    }
}
