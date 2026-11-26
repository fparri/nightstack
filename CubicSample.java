package it.nightstack.camera;
/** Catmull-Rom interpolation, with local extrema clamp to avoid ringing. */
public final class CubicSample {
    private static final int[][] W=new int[256][4];
    static {for(int i=0;i<256;i++){double t=i/256.,t2=t*t,t3=t2*t;int[] a=W[i];a[0]=(int)Math.round(256*(-.5*t+t2-.5*t3));a[1]=(int)Math.round(256*(1-2.5*t2+1.5*t3));a[2]=(int)Math.round(256*(.5*t+2*t2-1.5*t3));a[3]=256-a[0]-a[1]-a[2];}}
    public static int sample(int[] p,int w,int h,double x,double y){if(x<0||y<0||x>w-1||y>h-1)return -1;int a=(int)x,b=(int)y,fx=Math.min(255,(int)((x-a)*256)),fy=Math.min(255,(int)((y-b)*256));if(fx==0&&fy==0)return p[b*w+a]&0xffffff;int[] wx=W[fx],wy=W[fy];int rgb=0;
        // Clamp to the four central samples, independently per channel.
        int x1=Math.min(w-1,a+1),y1=Math.min(h-1,b+1),p0=p[b*w+a],p1=p[b*w+x1],p2=p[y1*w+a],p3=p[y1*w+x1];
        int xa=Math.max(0,a-1),xb=a,xc=x1,xd=Math.min(w-1,a+2);
        int ra=Math.max(0,b-1)*w,rb=b*w,rc=y1*w,rd=Math.min(h-1,b+2)*w;
        for(int s=0;s<24;s+=8){int total=wy[0]*row(p,ra,xa,xb,xc,xd,wx,s)+wy[1]*row(p,rb,xa,xb,xc,xd,wx,s)+wy[2]*row(p,rc,xa,xb,xc,xd,wx,s)+wy[3]*row(p,rd,xa,xb,xc,xd,wx,s);int lo=Math.min(Math.min((p0>>s)&255,(p1>>s)&255),Math.min((p2>>s)&255,(p3>>s)&255)),hi=Math.max(Math.max((p0>>s)&255,(p1>>s)&255),Math.max((p2>>s)&255,(p3>>s)&255));rgb|=Math.max(lo,Math.min(hi,(total+32768)>>16))<<s;}return rgb;
    }
    private static int row(int[] p,int r,int a,int b,int c,int d,int[] w,int s){return w[0]*((p[r+a]>>s)&255)+w[1]*((p[r+b]>>s)&255)+w[2]*((p[r+c]>>s)&255)+w[3]*((p[r+d]>>s)&255);}
}
