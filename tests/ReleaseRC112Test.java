package it.nightstack.camera;
public final class ReleaseRC112Test {
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        // Representative compact portrait: old half-panel caused side bars.
        int w=360,h=710,shutter=74,margins=14,natural=136;
        int cap=PreviewGeometry.controlScrollBudget(h,shutter,margins,240);
        int scroll=Math.min(cap,natural);
        int preview=h-shutter-margins-scroll;
        int[] fit=PreviewGeometry.fit(1440,1080,w,preview,90,0,false);
        require(fit[0]==w && fit[1]==480,"full-width portrait 4:3");
        require(scroll==natural,"no empty reserved panel");
        fit=PreviewGeometry.fit(1440,1080,w,476,90,0,false);
        require(fit[0]==357 && fit[1]==476,"insufficient height preserves aspect instead of cropping");
        require(PreviewGeometry.controlScrollBudget(320,74,14,240)==116,"small window keeps preview");
        require(PreviewGeometry.controlScrollBudget(60,74,14,240)==0,"very short window");
        for(int height=0;height<=1500;height++){
            int budget=PreviewGeometry.controlScrollBudget(height,74,14,240);
            int available=Math.max(0,height-88);
            require(budget>=0 && budget<=available,"bounded scroll");
            require(available-budget==Math.min(available/2,240),"preview reservation");
        }
        fit=PreviewGeometry.fit(1440,1080,640,420,90,90,false);
        require(fit[0]==560 && fit[1]==420,"landscape fit preserved");
        System.out.println("PASS RC11.2: portrait fit, measured controls budget, small windows, landscape");
    }
}
