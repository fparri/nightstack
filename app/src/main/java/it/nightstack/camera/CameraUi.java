package it.nightstack.camera;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** Common native controls and visual tokens; no external Material libraries. */
final class CameraUi {
    static final int BG=0xff0c0e11,PANEL=0xff191c21,INK=0xffe7e9ef,MUTED=0xffaeb5c0,ACCENT=0xffb9dfff,ON_ACCENT=0xff123347;
    private final Context context;
    CameraUi(Context context){this.context=context;}
    int dp(float v){return Math.round(v*context.getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    GradientDrawable outline(int color,int border,float radius){GradientDrawable d=shape(color,radius);d.setStroke(dp(1),border);return d;}
    android.graphics.drawable.RippleDrawable ripple(int color,float radius){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3888b9d4),shape(color,radius),shape(Color.WHITE,radius));}
    TextView text(String label,int sp,int color,boolean bold){TextView t=new TextView(context);t.setText(label);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    TextView icon(int resource,String label,Runnable action){TextView v=button("",action);v.setContentDescription(label);v.setTooltipText(label);v.setPadding(0,0,0,0);v.setMinWidth(dp(48));v.setBackground(ripple(Color.TRANSPARENT,24));v.setForeground(context.getDrawable(resource));v.setForegroundGravity(Gravity.CENTER);return v;}
    TextView button(String label,Runnable action){android.widget.Button t=new android.widget.Button(context);t.setText(label);t.setAllCaps(false);t.setTextSize(14);t.setTextColor(INK);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setStateListAnimator(null);t.setMinimumWidth(0);t.setMinWidth(0);t.setMinHeight(dp(48));t.setMinimumHeight(dp(48));t.setPadding(dp(10),dp(6),dp(10),dp(6));t.setBackground(ripple(PANEL,24));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
}
