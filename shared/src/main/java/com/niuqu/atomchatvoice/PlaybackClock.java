package com.niuqu.atomchatvoice;

/** Interpolate coarse mixer positions, with bounded drift if the line stalls. */
final class PlaybackClock {
    private long tick;
    private double shown;
    void rebase(long now){tick=now;}
    float read(long actual,int length,long now,boolean paused){
        double advance=Math.max(0,now-tick)*1e-9*Recording.RATE;
        tick=now;
        if(!paused && actual>0){
            if(shown==0 || actual-shown>Recording.RATE*.15)shown=actual;
            else {
                double predicted=shown+advance;
                double correction=Math.max(-advance*.1,Math.min(advance*.1,(actual-predicted)*.12));
                shown=Math.max(shown,Math.min(actual+Recording.RATE*.04,predicted+correction));
            }
        }
        return (float)Math.min(1,shown/length);
    }
}
