package pl.paklo.orbit;

import android.app.ActivityManager;
import android.content.*;
import android.graphics.*;
import android.net.TrafficStats;
import android.os.*;
import java.util.Locale;
import static pl.paklo.orbit.Capsule.*;

final class Meter {
    final Capsule v;
    final ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
    final long[] history=new long[32];
    long previous=-1,rx=-1,tx=-1,download=-1,upload=-1,tempAt=-1,ramAt=-1;
    int ram=-1,temperature=Integer.MIN_VALUE;
    String down="—",up="—",temp="—",memory="—";
    Meter(Capsule source){v=source;}
    void reset(){previous=rx=tx=download=upload=-1;down=up="—";java.util.Arrays.fill(history,0);}
    static long rate(long now,long before,long dt){
        return before<0||now<before||dt<=0||dt>5000?-1:(now-before)*1000/dt;
    }
    static String speed(long value){
        if(value<0)return "—";
        if(value>=1000000)return String.format(Locale.US,"%.1f MB/s",value/1000000f);
        return (value/1000)+" kB/s";
    }
    void sample(long time){
        if(previous>=0&&time-previous<950)return;
        long in=-1,out=-1;
        try{in=TrafficStats.getTotalRxBytes();out=TrafficStats.getTotalTxBytes();}catch(RuntimeException ignored){}
        download=rate(in,rx,time-previous);upload=rate(out,tx,time-previous);
        if(previous>=0&&time-previous>5000)java.util.Arrays.fill(history,0);
        previous=time;rx=in;tx=out;down=speed(download);up=speed(upload);
        System.arraycopy(history,1,history,0,history.length-1);
        history[history.length-1]=Math.max(0,download);
        if(ramAt<0||time-ramAt>=5000){
            ramAt=time;
            try{
                v.getContext().getSystemService(ActivityManager.class).getMemoryInfo(info);
                ram=info.totalMem<=0?-1:Math.round(100f*(1-info.availMem/(float)info.totalMem));
                memory=ram<0?"—":ram+"%";
            }catch(RuntimeException ignored){memory="—";ram=-1;}
        }
        if(tempAt<0||time-tempAt>=10000){
            tempAt=time;
            try{
                Intent battery=v.getContext().registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                temperature=battery==null?Integer.MIN_VALUE:battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
                temp=temperature==Integer.MIN_VALUE?"—":String.format(Locale.US,"%.1f°C",temperature/10f);
            }catch(RuntimeException ignored){temp="—";}
        }
    }
    void draw(Canvas c,float w,float h,long t){
        sample(SystemClock.elapsedRealtime());
        c.drawColor(0xff18191c);
        if(v.progress<.68f){
            int k=(int)(t/3000%4);
            String key=k==0?"↓":k==1?"↑":k==2?"RAM":"BAT";
            String val=k==0?down:k==1?up:k==2?memory:temp;
            float room=w/2-(v.cutout?20:7);
            v.label(c,key,13,h*.5f+5,k<=1?18:12,room-11,ORANGE);
            float x=v.cutout?w/2+12:Math.max(48,w*.42f);
            v.label(c,val,x,h*.5f+4,12,w-x-9,WHITE);
            return;
        }
        float half=w*.5f;
        v.label(c,"↓  "+down,18,24,14,half-22,WHITE);
        v.label(c,"↑  "+up,half+8,24,14,half-24,0xffa6c2dd);
        long max=1000;
        for(long point:history)max=Math.max(max,point);
        float step=(w-38)/(history.length-1);
        for(int i=0;i<history.length;i++){
            float x=19+i*step;
            v.line(c,x,h-38,x,h-38-Math.max(1,(h-74)*history[i]/(float)max),step*.55f,history[i]>0?ORANGE:0xff52545b);
        }
        v.label(c,"RAM  "+memory,18,h-12,13,half-20,DIM);
        v.label(c,"BAT  "+temp,half+8,h-12,13,half-20,DIM);
    }
}
