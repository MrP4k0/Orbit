package pl.paklo.orbit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.hardware.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Arrays;
import java.util.Calendar;

/** Original paired eye sprites. Each eye is computed on a 38 by 24 pixel grid. */
final class Eyes implements SensorEventListener {
    static final int W=38,H=24;
    static final int[] BLINKS={2040,5530,9500,9820,13700},GLANCES={2600,4250,6750,8600,11900,13100,14800};
    static final int[] UPPER={11,15,20},LOWER={11,15,19};
    static final int BLACK=0xff07050c, EDGE=0xff796889, LILAC=0xffcfb3ff, LIGHT=0xfffffaff;
    final int[] cell=new int[W*H],outline=new int[W*H];
    final Bitmap[] frames={Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888),Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888)};
    final int[] previous={-1,-1};
    final Paint paint=new Paint();
    final RectF dest=new RectF();
    final Capsule parent;
    final SensorManager sensors;
    final Sensor gravity;
    boolean active,sensing,tilt=true,sleepy=true,night;
    int direction;
    float filtered;
    long wink=-5000,nextClock,epoch=SystemClock.uptimeMillis();
    final Runnable tick=()->redraw();
    void redraw(){if(active)parent.invalidate();}
    Eyes(Capsule owner){
        parent=owner;
        sensors=owner.getContext().getSystemService(SensorManager.class);
        gravity=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        paint.setFilterBitmap(false);
    }
    void update(){
        boolean show=parent.mode==Capsule.EYES&&parent.isAttachedToWindow()
            &&parent.isShown()&&parent.getWindowVisibility()==View.VISIBLE;
        if(!show||!active)parent.removeCallbacks(tick);
        active=show;
        boolean want=active&&tilt&&gravity!=null&&ValueAnimator.areAnimatorsEnabled();
        if(want&&!sensing)try{sensing=sensors.registerListener(this,gravity,SensorManager.SENSOR_DELAY_NORMAL);}
        catch(SecurityException ignored){}
        if(!want&&sensing){sensors.unregisterListener(this);sensing=false;filtered=0;direction=0;}
    }
    void stop(){
        if(sensing)sensors.unregisterListener(this);
        sensing=false;active=false;parent.removeCallbacks(tick);filtered=0;direction=0;
    }
    @Override public void onAccuracyChanged(Sensor s,int value){}
    @Override public void onSensorChanged(SensorEvent event){
        if(!active||!sensing)return;
        filtered=filtered*.55f-event.values[0]*.45f;
        int n=(int)Math.min(4,Math.max(-4,Math.round(filtered*.65f)));
        if(n!=direction&&Math.abs(filtered*.65f-direction)>.72f){direction=n;redraw();}
    }
    void wink(){
        wink=SystemClock.uptimeMillis();
        parent.invalidate();
    }
    void dot(int x,int y,int c){if(x>=0&&x<W&&y>=0&&y<H)cell[y*W+x]=c;}
    void bar(int x,int end,int y,int c){for(;x<=end;x++)dot(x,y,c);}
    int top(int x){return x<11?9:x<14?8:x<24?7:x<28?8:x<31?9:x<33?10:11;}
    int low(int x){return x<10?10:x<12?12:x<14?14:x<17?15:x<25?16:x<28?15:x<31?14:x<33?13:12;}
    int tint(int x,int y,int cx,int cy,int ceiling){
        int dx=x-cx,dy=y-cy,rad=dx*dx+dy*dy;
        if(rad>42)return y==ceiling?0xff9890aa:y==ceiling+1?0xffc7bed7:0xfff8f2ff;
        if(rad>=33)return BLACK;
        if(Math.abs(dx+2)+Math.abs(dy+1)<=1)return LIGHT;
        if(dx==3&&dy==2)return LIGHT;
        if(dx*dx+dy*dy<10)return BLACK;
        if(dy<=-1)return 0xff433258;
        if(dy>=4||dy>=3&&Math.abs(dx)>=3)return 0xffefcaff;
        if(dy>=2)return 0xffbf89fa;
        return 0xff8664ae;
    }
    void paintEye(int side,int gaze,int close,boolean spark){
        int key=1000*(gaze+5)+close*10+(spark?1:0);
        if(previous[side]==key)return;
        previous[side]=key;
        Arrays.fill(cell,0);Arrays.fill(outline,0);
        int shift=(side==0?1:-1)*gaze;
        for(int x=8;x<=34;x++){
            int lower=low(x);
            int ceiling=top(x)+Math.round((lower-top(x)+1)*close/10f);
            int pen=x<14?4:x<25?3:x<31?2:1;
            if(close>=8)pen=Math.max(2,pen-1);
            bar(x,x,lower+1,BLACK);
            for(int y=ceiling-pen;y<ceiling;y++)dot(x,y,BLACK);
            for(int y=ceiling;y<=lower;y++)dot(x,y,tint(x,y,21+shift,10,ceiling));
        }
        // Sharp liner wing, curved lash spikes and lower lash clusters.
        int f=close/4;
        for(int i=1;i<=9;i++){
            int yy=1+f+i;
            bar(i,Math.min(14,i+i/2),yy,BLACK);
            if(i>2)bar(i,i+3,yy-1,BLACK);
        }
        for(int x=3;x<=12;x++){
            int yy=9+f+(x-3)/3;
            bar(x,x+1,yy,BLACK);if(x>6)bar(x,x+1,yy-1,BLACK);
        }
        for(int x:UPPER){
            int yy=top(x)+Math.round((low(x)-top(x)+1)*close/10f)-2;
            for(int j=0;j<5;j++){
                int xx=x-(j*(22-x))/11;
                bar(xx,xx+(j<3?1:0),yy-j,BLACK);
            }
        }
        for(int x:LOWER){
            int yy=low(x)+2;
            dot(x-1,yy,BLACK);dot(x-2,yy+1,BLACK);
            if(x==11)dot(x-3,yy+1,BLACK);
        }
        dot(35,12,BLACK);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            int i=y*W+x;
            if(cell[i]!=BLACK)continue;
            if(y>0)outline[i-W]=EDGE;
            if(x>0)outline[i-1]=0xff60546e;
            if(x<W-1)outline[i+1]=0xff60546e;
            if(y<H-1)outline[i+W]=0xff564963;
        }
        for(int i=0;i<cell.length;i++)if(cell[i]==0)cell[i]=outline[i];
        // Mismatched under-eye detail: a silver glint and a tiny heart.
        if(side==0){
            int c=spark?LIGHT:LILAC;
            bar(3,7,18,c);for(int y=16;y<=20;y++)dot(5,y,c);
            dot(5,18,LIGHT);dot(9,21,0xff867497);
        }else{
            int c=spark?0xffff79b7:0xffce9bf2;
            dot(4,17,c);dot(6,17,c);bar(3,7,18,c);bar(4,6,19,c);dot(5,20,c);
            dot(9,21,0xff867497);
        }
        frames[side].setPixels(cell,0,W,0,0,W,H);
    }
    void draw(Canvas c,float w,float h,float progress){
        long now=SystemClock.uptimeMillis();
        if(now>=nextClock){
            int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            night=hour>=22||hour<7;nextClock=now+60000;
        }
        boolean motion=ValueAnimator.areAnimatorsEnabled();
        int idle=sleepy&&night?4:0;
        long phase=motion?(now-epoch)%14800:0;
        int gaze=phase<2600?0:phase<4250?-3:phase<6750?0:phase<8600?3:phase<11900?0:phase<13100?-2:0;
        if(Math.abs(direction)>0&&tilt&&motion)gaze=direction;
        int close=idle;
        long delay=1500;
        for(int at:BLINKS){
            long diff=phase-at;
            if(diff>=0&&diff<240){
                close=Math.max(idle,(int)Math.min(10,Math.min(diff/8,(240-diff)/12)));delay=32;
            }else if(diff<0)delay=Math.min(delay,-diff);
        }
        for(int at:GLANCES)
            if(at>phase)delay=Math.min(delay,at-phase);
        long dt=now-wink;
        boolean special=motion&&dt>=0&&dt<690;
        int right=close;
        if(special){
            close=0;right=(int)Math.max(0,Math.min(10,Math.min(dt/10,(520-dt)/13)));
            gaze=0;delay=36;
        }
        float gap=Math.min(36,Math.max(parent.cutout?23:14,w*.125f));
        float unit=Math.min((h-8-30*progress)/H,(w-gap-20)/2/W);
        float cy=h/2-13*progress;
        for(int side=0;side<2;side++){
            paintEye(side,gaze,side==0?close:right,special);
            c.save();c.translate(w/2,cy);if(side==1)c.scale(-1,1);
            dest.set(-gap/2-W*unit,-H*unit/2,-gap/2,H*unit/2);
            c.drawBitmap(frames[side],null,dest,paint);c.restore();
        }
        parent.removeCallbacks(tick);
        if(active&&motion)parent.postDelayed(tick,Math.max(20,delay));
    }
}
