package it.nightstack.camera;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Measure the real controls, never reserve an empty fixed fraction of the display. */
final class CameraLayout extends LinearLayout {
    private View finder, panel, bottom;
    private ControlScroll scroll;

    CameraLayout(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    void bind(View finder, View panel, ControlScroll scroll, View bottom) {
        this.finder=finder; this.panel=panel; this.scroll=scroll; this.bottom=bottom;
    }

    private int dp(float n) {
        return Math.round(n*getResources().getDisplayMetrics().density);
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        if(finder!=null && MeasureSpec.getMode(widthSpec)==MeasureSpec.EXACTLY
                && MeasureSpec.getMode(heightSpec)==MeasureSpec.EXACTLY) {
            int w=MeasureSpec.getSize(widthSpec), h=MeasureSpec.getSize(heightSpec);
            boolean wide=w>=dp(600) && w>h*.9;
            int orientation=wide?HORIZONTAL:VERTICAL;
            if(getOrientation()!=orientation) setOrientation(orientation);
            LayoutParams fp=(LayoutParams)finder.getLayoutParams();
            LayoutParams pp=(LayoutParams)panel.getLayoutParams();
            LayoutParams sp=(LayoutParams)scroll.getLayoutParams();
            fp.width=wide?0:LayoutParams.MATCH_PARENT;
            fp.height=wide?LayoutParams.MATCH_PARENT:0;
            fp.weight=1;
            pp.width=wide?Math.min(dp(380),w/2):LayoutParams.MATCH_PARENT;
            pp.height=wide?LayoutParams.MATCH_PARENT:LayoutParams.WRAP_CONTENT;
            sp.height=wide?0:LayoutParams.WRAP_CONTENT;
            sp.weight=wide?1:0;
            if(wide) {
                scroll.cap=Integer.MAX_VALUE;
            } else {
                bottom.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                scroll.cap=PreviewGeometry.controlScrollBudget(h,bottom.getMeasuredHeight(),
                        fp.topMargin+fp.bottomMargin,dp(240));
            }
        }
        super.onMeasure(widthSpec,heightSpec);
    }

    static final class ControlScroll extends ScrollView {
        int cap=Integer.MAX_VALUE;
        ControlScroll(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec,int heightSpec) {
            int mode=MeasureSpec.getMode(heightSpec);
            if(cap!=Integer.MAX_VALUE && mode!=MeasureSpec.EXACTLY) {
                int maximum=mode==MeasureSpec.UNSPECIFIED?cap:Math.min(cap,MeasureSpec.getSize(heightSpec));
                heightSpec=MeasureSpec.makeMeasureSpec(Math.max(0,maximum),MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }
}
