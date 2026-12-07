package it.nightstack.camera;
import android.content.Context;
import android.graphics.*;
import android.view.View;
/** Display-space aids from a small TextureView sample; not calibrated sensor data. */
final class PreviewTools extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private int[] pixels,luma;private boolean validSample;private int w,h;private final int[] bins=new int[32];private boolean grid,hist,zebra,peaking;private float level=Float.NaN;
    void level(float angle){level=angle;invalidate();}
    PreviewTools(Context c){super(c);setClickable(false);setFocusable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void update(Bitmap bitmap,boolean grid,boolean hist,boolean zebra,boolean peaking){this.grid=grid;this.hist=hist;this.zebra=zebra;this.peaking=peaking;validSample=false;if(bitmap==null||!hist&&!zebra&&!peaking){invalidate();return;}w=bitmap.getWidth();h=bitmap.getHeight();if(pixels==null||pixels.length!=w*h){pixels=new int[w*h];luma=new int[w*h];}bitmap.getPixels(pixels,0,w,0,0,w,h);if(hist)java.util.Arrays.fill(bins,0);for(int i=0;i<pixels.length;i++){int y=NoiseMap.luma(pixels[i]);luma[i]=y;if(hist)bins[y>>3]++;}validSample=true;invalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float W=getWidth(),H=getHeight(),d=getResources().getDisplayMetrics().density;if(grid){paint.setColor(0x99ffffff);paint.setStrokeWidth(d);for(int i=1;i<3;i++){c.drawLine(W*i/3,0,W*i/3,H,paint);c.drawLine(0,H*i/3,W,H*i/3,paint);}}
        if(Float.isFinite(level)){float a=((level+45)%90+90)%90-45;float cx=W/2,cy=H/2;paint.setStrokeWidth(2*d);paint.setColor(0x99ffffff);c.drawLine(cx-46*d,cy,cx+46*d,cy,paint);c.save();c.rotate(a,cx,cy);paint.setColor(Math.abs(a)<1?0xff6fe5b1:0xffeed077);c.drawLine(cx-32*d,cy,cx+32*d,cy,paint);c.restore();}
        if(!validSample)return;float sx=W/w,sy=H/h;if(zebra||peaking)for(int y=1;y<h-1;y+=2)for(int x=1;x<w-1;x+=2){int i=y*w+x,l=luma[i];if(zebra&&l>=245&&((x+y)/4)%2==0){paint.setColor(0xbbeed077);c.drawRect(x*sx,y*sy,(x+2)*sx,(y+2)*sy,paint);}else if(peaking&&Math.abs(luma[i+1]-luma[i-1])+Math.abs(luma[i+w]-luma[i-w])>65){paint.setColor(0xdd6fe5b1);c.drawRect(x*sx,y*sy,(x+1)*sx,(y+1)*sy,paint);}}
        if(hist){float width=Math.min(W*.43f,120*d),height=56*d,left=W-width-8*d,top=8*d;paint.setColor(0xc00c0e11);c.drawRoundRect(left,top,left+width,top+height,5*d,5*d,paint);int max=1;for(int n:bins)max=Math.max(max,n);paint.setColor(0xffb9dfff);float step=(width-8*d)/bins.length;for(int i=0;i<bins.length;i++){float x=left+4*d+i*step,b=top+height-4*d;c.drawRect(x,b-(height-8*d)*bins[i]/max,x+step-.3f,b,paint);}}
    }
}
