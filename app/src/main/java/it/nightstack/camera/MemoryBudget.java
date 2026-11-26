package it.nightstack.camera;

/** Conservative estimate, not a promise: native bitmap and vendor camera allocations vary. */
public final class MemoryBudget {
    public static int pixels(long maxHeap,long usedHeap,int requested,boolean sr){long available=Math.max(0,maxHeap-usedHeap-24L*1024*1024);int bytesPerPixel=sr?96:36;long cap=available/bytesPerPixel;return (int)Math.min(requested,Math.max(0,cap));}
}
