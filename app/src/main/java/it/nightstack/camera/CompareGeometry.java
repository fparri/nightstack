package it.nightstack.camera;

/** Normalized EXIF transforms and a shared, clamped viewport, independent of Android. */
public final class CompareGeometry {
    public static boolean swapped(int o){return o>=5&&o<=8;}
    // Upright normalized point -> raw normalized point.
    public static double[] toRaw(int o,double x,double y){switch(o){
        case 2:return new double[]{1-x,y};case 3:return new double[]{1-x,1-y};case 4:return new double[]{x,1-y};
        case 5:return new double[]{y,x};case 6:return new double[]{y,1-x};case 7:return new double[]{1-y,1-x};case 8:return new double[]{1-y,x};default:return new double[]{x,y};}}
    public static double[] rawBounds(int o,double l,double t,double r,double b){double[] a=toRaw(o,l,t),z=toRaw(o,r,b);return new double[]{Math.min(a[0],z[0]),Math.min(a[1],z[1]),Math.max(a[0],z[0]),Math.max(a[1],z[1])};}
    public static float clampOffset(float offset,float image,float viewport){if(image<=viewport)return (viewport-image)/2;return Math.max(viewport-image,Math.min(0,offset));}
    public static float zoomOffset(float offset,float focus,float ratio){return focus-(focus-offset)*ratio;}
}
