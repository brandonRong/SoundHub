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

/** Shared edge-to-edge layout for the shelf, audio controls and support pages. */
@SuppressLint("SetTextI18n")
abstract class IslandPage extends Activity {
    protected int paper, ink, secondary, panel, mint, pine, tint, warm;
    protected boolean dark, compact;
    protected LinearLayout body;
    protected ScrollView page;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Configuration conf=getResources().getConfiguration();
        dark=(conf.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        compact=conf.screenWidthDp<360 || conf.fontScale>1.18f;
        paper=color(0xfff5f4ed,0xff101916); ink=color(0xff162d29,0xffecf4ed); panel=color(0xfffffef9,0xff1e2b27);
        secondary=color(0xff52645f,0xffb9ccc3);mint=color(0xffe0f0e9,0xff29493f);pine=color(0xff115443,0xff92e3c0);
        tint=color(0xffe7eae0,0xff20362d);warm=color(0xffac4918,0xffffb47d);
        getWindow().setDecorFitsSystemWindows(false);
        page=new ScrollView(this);page.setBackgroundColor(paper);page.setFillViewport(true);
        page.setOnApplyWindowInsetsListener((v,in)->{
            Insets a=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(a.left,a.top,a.right,a.bottom);return WindowInsets.CONSUMED;
        });
        body=row(true);int side=dp(Math.max(compact?12:20,(conf.screenWidthDp-520)/2));
        body.setPadding(side,dp(20),side,dp(22));page.addView(body,new ScrollView.LayoutParams(-1,-2));
        setContentView(page);
        WindowInsetsController bar=getWindow().getInsetsController();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(bar!=null)bar.setSystemBarsAppearance(dark?0:mask,mask);
    }
    protected void title(String title) {
        LinearLayout head = row(false);
        head.addView(button("返回", pine, mint, this::finish), lp(-2,-2,0));
        TextView name = label(title, 24, ink, true);
        name.setPadding(dp(16), 0, 0, 0);
        head.addView(name, flex());
        add(body, head, 0);
    }
    protected LinearLayout group(int top) {
        LinearLayout g = row(true);
        int pad=dp(compact ? 14 : 18);
        g.setPadding(pad, pad, pad, pad);
        g.setBackground(shape(panel, 23));
        add(body,g,top);
        return g;
    }
    protected void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
    protected void browser(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); }
        catch (ActivityNotFoundException | SecurityException e) { message("无法打开链接，请检查浏览器设置"); }
    }
    protected void bluetoothSettings() {
        try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
        catch (ActivityNotFoundException | SecurityException e) { message("请到系统设置中打开蓝牙"); }
    }
    protected int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    protected int color(int light,int night){return dark?night:light;}
    protected GradientDrawable shape(int c,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;
    }
    protected TextView label(String s,int sp,int c,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);
        t.setTextColor(c);t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER_VERTICAL);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        return t;
    }
    protected LinearLayout row(boolean vertical) {
        LinearLayout v=new LinearLayout(this);v.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(vertical?Gravity.START:Gravity.CENTER_VERTICAL);return v;
    }
    protected LinearLayout.LayoutParams lp(int w,int h,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h);p.topMargin=dp(top);return p;
    }
    protected LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
    protected void add(LinearLayout v,View child,int gap){v.addView(child,lp(-1,-2,gap));}
    protected void tap(View v,Runnable fn,String text){
        v.setOnClickListener(x->fn.run());v.setFocusable(true);v.setContentDescription(text);
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x25158975),null,shape(Color.WHITE,18)));
    }
    protected TextView button(String text,int fg,int bg,Runnable fn){
        TextView b=label(text,14,fg,true);b.setMinHeight(dp(48));b.setMinWidth(dp(48));
        b.setGravity(Gravity.CENTER);b.setPadding(dp(8),0,dp(8),0);b.setBackground(shape(bg,18));tap(b,fn,text);return b;
    }
}
