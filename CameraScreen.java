package it.nightstack.camera;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import static it.nightstack.camera.CameraUi.*;

/** Native, full-window secondary surface; no external design system. */
final class CameraScreen {
    final Dialog dialog; final LinearLayout body,footer; final CameraUi ui;
    CameraScreen(Activity activity,String title){
        ui=new CameraUi(activity);dialog=new Dialog(activity,R.style.AppTheme);
        LinearLayout root=new LinearLayout(activity);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);root.setPadding(ui.dp(16),0,ui.dp(16),0);
        LinearLayout top=new LinearLayout(activity);top.setGravity(Gravity.CENTER_VERTICAL);top.addView(ui.icon(R.drawable.ic_pro_close,"Chiudi",this::dismiss),new LinearLayout.LayoutParams(ui.dp(48),ui.dp(56)));
        TextView label=ui.text(title,20,INK,true);label.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);label.setAccessibilityHeading(true);top.addView(label,new LinearLayout.LayoutParams(0,-2,1));root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(0,ui.dp(8),0,ui.dp(16));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        footer=new LinearLayout(activity);footer.setGravity(Gravity.END);root.addView(footer,new LinearLayout.LayoutParams(-1,-2));dialog.setContentView(root);
        Window win=dialog.getWindow();if(win!=null){win.setStatusBarColor(BG);win.setNavigationBarColor(BG);win.getDecorView().setSystemUiVisibility(0);win.setDimAmount(0);if(android.os.Build.VERSION.SDK_INT>=30)win.setDecorFitsSystemWindows(false);}
        root.setOnApplyWindowInsetsListener((v,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ui.dp(16)+i.left,i.top,ui.dp(16)+i.right,i.bottom);}return insets;});
    }
    TextView option(LinearLayout parent,String title,String subtitle,boolean selected,Runnable action){TextView t=ui.button((selected?"✓  ":"")+title+(subtitle.isEmpty()?"":"\n"+subtitle),action);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setTextColor(selected?ACCENT:INK);t.setSelected(selected);t.setBackground(ui.ripple(selected?0xff243746:PANEL,10));t.setMinHeight(ui.dp(64));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,ui.dp(4),0,ui.dp(4));parent.addView(t,lp);return t;}
    void show(){dialog.show();Window w=dialog.getWindow();if(w!=null){w.setLayout(-1,-1);w.getDecorView().requestApplyInsets();}}
    void dismiss(){dialog.dismiss();}
}
