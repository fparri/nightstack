package it.nightstack.camera;
import java.util.ArrayList;
import java.util.concurrent.*;
/** Row bands use disjoint accumulators, with independent halo rows. Bounded CPU pool. */
public final class ParallelBands {
    public interface Job {int run(int start,int end);}
    private static final int THREADS=Math.max(1,Math.min(4,Runtime.getRuntime().availableProcessors()-1));
    private static final ExecutorService POOL=Executors.newFixedThreadPool(THREADS,r->{Thread t=new Thread(r,"NightStack-Fusion");t.setDaemon(true);return t;});
    public static int sum(int w,int h,Job job){int n=(long)w*h>=500000?Math.min(THREADS,h):1;if(n<=1)return job.run(0,h);ArrayList<Future<Integer>> jobs=new ArrayList<>();for(int i=0;i<n;i++){int a=i*h/n,b=(i+1)*h/n;jobs.add(POOL.submit(()->job.run(a,b)));}int total=0;Throwable failure=null;boolean interrupted=false;
        // Always join all workers before permitting the calling session to clean up.
        for(Future<Integer> f:jobs){for(;;){try{total+=f.get();break;}catch(InterruptedException e){interrupted=true;}catch(ExecutionException e){if(failure==null)failure=e.getCause();break;}}}
        if(interrupted)Thread.currentThread().interrupt();if(failure instanceof Error)throw (Error)failure;if(failure instanceof RuntimeException)throw (RuntimeException)failure;if(failure!=null)throw new IllegalStateException(failure);if(interrupted)throw new CancellationException();return total;
    }
}
