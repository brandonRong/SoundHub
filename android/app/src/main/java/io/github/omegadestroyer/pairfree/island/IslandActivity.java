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
public abstract class IslandActivity extends Activity {
    protected abstract void openAudio(int slot, String address);
    protected abstract void releaseAudio();
    private final TextView[] state = new TextView[4];
    private final TextView[] action = new TextView[4];
    private final ArrayList<List<BluetoothDevice>> matches = new ArrayList<>();
    private final ArrayList<BluetoothDevice> selectable = new ArrayList<>();
    private BluetoothAdapter adapter;
    private BluetoothProfile a2dp;
    private TextView summary, access;
    private boolean on, visible, dark;
    private int paper, ink, secondary, panel, mint, pine, tint, warm, pending = -1;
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
        for(int n=0;n<4;n++) matches.add(new ArrayList<>());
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
    }
    private void watchAudio() {
        if (adapter!=null && allowed() && a2dp==null) {
            try { adapter.getProfileProxy(this, listener, BluetoothProfile.A2DP); } catch(SecurityException ignored) { }
        }
    }
    @Override protected void onResume(){ super.onResume(); refresh(); }
    @Override protected void onStop() {
        visible=false;
        unregisterReceiver(changes);
        if(a2dp!=null){ adapter.closeProfileProxy(BluetoothProfile.A2DP,a2dp); a2dp=null; }
        super.onStop();
    }
    private void refresh() {
        for(List<BluetoothDevice> list:matches) list.clear();
        selectable.clear();
        on=false;
        int linked=0;
        Set<BluetoothDevice> live=new HashSet<>();
        try {
            on=allowed() && adapter!=null && adapter.isEnabled();
            if(on) {
                if(a2dp!=null)live.addAll(a2dp.getConnectedDevices());
                for(BluetoothDevice d:adapter.getBondedDevices()) {
                    if(d.getType()==BluetoothDevice.DEVICE_TYPE_LE)continue;
                    int n=identify(d.getName());
                    if(n<0)n=identify(d.getAlias());
                    if(n<0 && ActonProtocol.matches(d.getName()))n=3;
                    if(n<0) {
                        BluetoothClass bc=d.getBluetoothClass();
                        if(bc!=null && bc.getMajorDeviceClass()==BluetoothClass.Device.Major.AUDIO_VIDEO) selectable.add(d);
                        continue;
                    }
                    if(n!=3 || ActonProtocol.matches(d.getName()))matches.get(n).add(d);
                }
                for(int n=0;n<3;n++) {
                    if(!matches.get(n).isEmpty())continue;
                    String key=prefs.getString("device"+n,"");
                    for(BluetoothDevice d:selectable) if(d.getAddress().equals(key))matches.get(n).add(d);
                }
            }
        } catch(SecurityException lost) { on=false; }
        for(int i=0;i<4;i++) {
            List<BluetoothDevice> targets=matches.get(i);
            boolean active=on && !Collections.disjoint(live,targets);
            if(active)linked++;
            state[i].setText(!allowed()?"等待授权":!on?"蓝牙已关":active?"音频已连接":targets.isEmpty()?"尚未配对":targets.size()>1?"选择设备":"已配对");
            state[i].setTextColor(active?pine:secondary);
            action[i].setText(!allowed()?"授权":!on?"开启":targets.isEmpty()?"配对":"控制");
            action[i].setTextColor(active?paper:pine);
            action[i].setBackground(shape(active?pine:mint,18));
        }
        summary.setText(!allowed()?"允许附近设备权限，读取已配对的耳机与音箱":!on?"打开蓝牙后，点按设备进入控制页":
            linked>0?linked+" 台音频已连接  ·  点按设备调整声音":"点按设备进入控制页，长按查看原厂功能");
        access.setText(!allowed()?"授权蓝牙":"蓝牙设置");
    }
    private void request(int n) {
        pending=n;
        requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},72);
    }
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] grants) {
        super.onRequestPermissionsResult(req,perms,grants);
        if(req!=72)return;
        int n=pending;pending=-1;watchAudio();refresh();
        if(allowed()){ if(n>=0 && n<=3) open(n); }
        else new AlertDialog.Builder(this).setTitle("需要附近设备权限")
            .setMessage("在应用权限中允许「附近设备」，才能识别并控制本机已配对的设备。")
            .setPositiveButton("应用设置",(d,i)->settings(true)).setNegativeButton("取消",null).show();
    }
    private void open(int n) {
        if(!allowed()){request(n);return;}
        refresh();
        if(!on){settings(false);return;}
        List<BluetoothDevice> choices=new ArrayList<>(matches.get(n));
        if(choices.size()==1){go(n,choices.get(0));return;}
        if(!choices.isEmpty()){pick(n,choices,false);return;}
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(NAME[n]+" 配对")
            .setMessage("先在系统蓝牙中连接"+NAME[n]+"，再返回声屿。"+(n==3?"配对时选择音箱名，不要选带 LE 前缀的项目。":"请选择普通音频设备，关闭占用控制通道的原厂应用。"))
            .setPositiveButton("蓝牙设置",(d,i)->settings(false)).setNegativeButton("取消",null);
        if(n!=3 && !selectable.isEmpty()) b.setNeutralButton("已改名",(d,i)->pick(n,new ArrayList<>(selectable),true));
        b.show();
    }
    private void pick(int n,List<BluetoothDevice> devices,boolean save) {
        if(!allowed())return;
        String[] lines=new String[devices.size()];
        for(int i=0;i<devices.size();i++){
            BluetoothDevice d=devices.get(i);
            lines[i]=(d.getAlias()!=null?d.getAlias():d.getName())+"  ·  "+d.getAddress().substring(12);
        }
        new AlertDialog.Builder(this).setTitle("请选择你的 "+NAME[n]).setItems(lines,(box,i)->{
            BluetoothDevice d=devices.get(i);
            if(!save){go(n,d);return;}
            new AlertDialog.Builder(this).setTitle("确认设备型号").setMessage("确认 "+lines[i]+" 是 "+NAME[n]+" 后再继续。长按卡片可解除关联。")
                .setPositiveButton("关联",(a,j)->{
                    SharedPreferences.Editor e=prefs.edit();
                    for(int s=0;s<3;s++)if(d.getAddress().equals(prefs.getString("device"+s,""))) e.remove("device"+s);
                    e.putString("device"+n,d.getAddress()).apply(); go(n,d);
                }).setNegativeButton("取消",null).show();
        }).setNegativeButton("取消",null).show();
    }
    private void go(int slot,BluetoothDevice d) {
        if(!allowed()){refresh();return;}
        if(slot==3) startActivity(new Intent(this,ActonActivity.class).putExtra("address",d.getAddress()));
        else openAudio(slot,d.getAddress());
    }
    private void settings(boolean app) {
        try {startActivity(app?new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())):new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}
        catch(ActivityNotFoundException e){Toast.makeText(this,"请在系统设置中打开蓝牙或权限管理",Toast.LENGTH_LONG).show();}
    }
    private void vendor(int n) {
        Intent intent=getPackageManager().getLaunchIntentForPackage(PACKAGE[n]);
        if(intent!=null){
            try {if(n<3)releaseAudio();startActivity(intent);return;}
            catch(ActivityNotFoundException|SecurityException ignored){ }
        }
        new AlertDialog.Builder(this).setTitle(APP[n]).setMessage("未能打开原厂应用。请从手机应用商店查找并安装 "+APP[n]+"。")
            .setPositiveButton("知道了",null).show();
    }
    private void detail(int n) {
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(NAME[n]).setMessage(DETAIL[n]+"\n\n控制项按设备实际反馈显示。打开原厂耳机应用时，声屿会释放耳机控制连接，音乐仍由系统播放。")
            .setPositiveButton("打开原厂应用",(d,i)->vendor(n)).setNegativeButton("关闭",null);
        if(prefs.contains("device"+n))b.setNeutralButton("解除关联",(d,i)->{prefs.edit().remove("device"+n).apply();refresh();});
        b.show();
    }

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private int color(int light,int night){return dark?night:light;}
    private GradientDrawable shape(int c,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;
    }
    private TextView label(String s,int sp,int c,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);
        t.setTextColor(c);t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER_VERTICAL);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        return t;
    }
    private LinearLayout row(boolean vertical) {
        LinearLayout v=new LinearLayout(this);v.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(vertical?Gravity.START:Gravity.CENTER_VERTICAL);return v;
    }
    private LinearLayout.LayoutParams lp(int w,int h,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h);p.topMargin=dp(top);return p;
    }
    private LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
    private void add(LinearLayout v,View child,int gap){v.addView(child,lp(-1,-2,gap));}
    private void tap(View v,Runnable fn,String text){
        v.setOnClickListener(x->fn.run());v.setFocusable(true);v.setContentDescription(text);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x25158975),null,shape(Color.WHITE,18)));
    }
    private TextView button(String text,int fg,int bg,Runnable fn){
        TextView b=label(text,14,fg,true);b.setMinHeight(dp(48));b.setMinWidth(dp(48));
        b.setGravity(Gravity.CENTER);b.setPadding(dp(8),0,dp(8),0);b.setBackground(shape(bg,18));tap(b,fn,text);return b;
    }
    private void about(){
        new AlertDialog.Builder(this).setTitle("声屿  1.0")
            .setMessage("针对一加 13 的四台设备控制台\n\n首次使用请先在系统蓝牙中完成配对。长按设备卡片可查看功能说明。控制连接失败时，请退出占用设备的原厂应用。\n\n如需在锁屏后切换耳机降噪，可在耳机的设备页开启状态通知。若系统限制后台运行，可到应用设置检查电池用量和通知权限。\n\n本应用无需联网。设备信息保存在本机，诊断报告由你主动分享。\n\n基于 PairFree 0.24.2 修改，遵循 GNU GPL v3。Acton III 协议参考 anpct/marshall-acton3-ble（MIT）。本应用与各品牌无隶属关系。")
            .setPositiveButton("完成",null).setNeutralButton("应用设置",(d,i)->settings(true))
            .setNegativeButton("开源许可",(d,i)->licenses()).show();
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
        dark=(conf.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean compact=conf.screenWidthDp<360 || conf.fontScale>1.18f;
        paper=color(0xfff5f4ed,0xff101916); ink=color(0xff162d29,0xffecf4ed); panel=color(0xfffffef9,0xff1e2b27);
        secondary=color(0xff52645f,0xffb9ccc3);mint=color(0xffe0f0e9,0xff29493f);pine=color(0xff115443,0xff92e3c0);
        tint=color(0xffe7eae0,0xff20362d);warm=color(0xffac4918,0xffffb47d);
        getWindow().setDecorFitsSystemWindows(false);
        ScrollView page=new ScrollView(this);page.setBackgroundColor(paper);page.setFillViewport(true);
        page.setOnApplyWindowInsetsListener((v,in)->{
            Insets a=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left,a.top,a.right,a.bottom);return WindowInsets.CONSUMED;
        });
        LinearLayout body=row(true);int side=dp(Math.max(compact?12:20,(conf.screenWidthDp-520)/2));
        body.setPadding(side,dp(20),side,dp(22));page.addView(body,new ScrollView.LayoutParams(-1,-2));
        LinearLayout heading=row(false);add(body,heading,0);
        LinearLayout word=row(true);heading.addView(word,flex());
        TextView eyebrow=label("SOUNDHUB",11,pine,true);eyebrow.setLetterSpacing(.2f);add(word,eyebrow,0);
        add(word,label("声屿",34,ink,true),3);
        access=button("蓝牙设置",paper,pine,()->{if(allowed())settings(false);else request(-1);});
        heading.addView(access,lp(-2,-2,0));
        summary=label("",13,secondary,false);add(body,summary,11);
        int[] backs={color(0xffe5eee9,0xffc3d8cf),color(0xfff4e7d7,0xffdfc6ab),color(0xffece9e0,0xffdad4c2),color(0xffe5ebee,0xffbfced0)};
        for(int i=0;i<4;i++){
            final int n=i;
            LinearLayout card=row(false);card.setBackground(shape(panel,24));int pad=dp(compact?10:12);
            card.setPadding(pad,pad,pad,pad);add(body,card,i==0?20:12);
            int size=compact?65:conf.screenWidthDp>=394?96:80;
            IslandArt art=new IslandArt(this,i);art.setBackground(shape(backs[i],17));
            card.addView(art,lp(size,size,0));
            LinearLayout description=row(true);description.setPadding(dp(compact?9:15),0,dp(2),0);
            card.addView(description,flex());
            TextView brand=label(BRAND[i],11,i==3?warm:pine,true);brand.setLetterSpacing(.14f);add(description,brand,0);
            add(description,label(NAME[i],compact?15:18,ink,true),4);
            state[i]=label("",12,secondary,false);add(description,state[i],7);
            LinearLayout buttons=row(true);card.addView(buttons,lp(-2,-2,0));
            action[i]=button("控制",pine,mint,()->open(n));action[i].setContentDescription(NAME[n]+" 控制");
            action[i].setPadding(0,0,0,0);buttons.addView(action[i],lp(compact?56:64,-2,0));
            TextView official=button("原厂",secondary,Color.TRANSPARENT,()->detail(n));
            official.setContentDescription(NAME[n]+" 原厂功能");official.setPadding(0,0,0,0);buttons.addView(official,lp(compact?56:64,-2,0));
            tap(card,()->open(n),NAME[i]);
            card.setOnLongClickListener(v->{detail(n);return true;});
        }
        LinearLayout foot=row(false);add(body,foot,18);
        foot.addView(button("全部耳机",pine,tint,()->openAudio(-1,null)),flex());
        foot.addView(new Space(this),lp(12,1,0));
        foot.addView(button("使用帮助",pine,tint,this::about),flex());
        TextView note=label("基于 PairFree  ·  本机蓝牙控制",12,secondary,false);note.setGravity(Gravity.CENTER);add(body,note,18);
        setContentView(page);
        WindowInsetsController bar=getWindow().getInsetsController();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(bar!=null)bar.setSystemBarsAppearance(dark?0:mask,mask);
    }
}
