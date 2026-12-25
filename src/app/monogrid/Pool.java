package app.monogrid;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/** A few helper threads that share the rendering of tracks with the audio thread. */
final class Pool {
    interface Job { void run(int i); }

    /** Lets the platform raise a helper's priority. */
    interface Setup { void ready(); }

    private final Thread[] helpers;
    private final AtomicInteger next = new AtomicInteger(Integer.MAX_VALUE / 2), left = new AtomicInteger();
    private volatile Job job;
    private volatile int count, round;
    private volatile boolean quit;

    Pool(int threads, final Setup setup) {
        helpers = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            helpers[i] = new Thread("audio helper " + i) {
                @Override public void run() {
                    if (setup != null) setup.ready();
                    help();
                }
            };
            helpers[i].setDaemon(true);
            helpers[i].start();
        }
    }

    private void help() {
        int seen = 0;
        while (!quit) {
            if (round == seen) {
                LockSupport.parkNanos(this, 50000000L);
                continue;
            }
            seen = round;
            work();
        }
    }

    private void work() {
        while (true) {
            int i = next.getAndIncrement();
            if (i >= count) return;
            job.run(i);
            left.decrementAndGet();
        }
    }

    /** Runs job for 0 to n - 1 and returns when all are done. */
    void run(int n, Job j) {
        if (n < 2) { for (int i = 0; i < n; i++) j.run(i); return; }
        job = j;
        count = n;
        left.set(n);
        next.set(0);
        round++;
        for (int i = 0; i < Math.min(helpers.length, n - 1); i++) LockSupport.unpark(helpers[i]);
        work();
        while (left.get() > 0) Thread.yield();
    }

    void quit() { quit = true; for (Thread t : helpers) LockSupport.unpark(t); }
}
