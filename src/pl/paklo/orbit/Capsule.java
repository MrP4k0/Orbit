package pl.paklo.orbit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.os.SystemClock;
import java.util.Locale;

final class Capsule extends View {
    static final int BATTERY=0, MUSIC=1, EYES=2, CAT=3, MONITOR=4, WORLD=5, CORE=6, SHIP=7;
    static final int INK=0xff18191b, WHITE=0xfff6f5f2, DIM=0xffb3b4b6, ORANGE=0xffff642b;
    final float density=getResources().getDisplayMetrics().density;
    final TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final RectF rect=new RectF();
    static final Typeface MED=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    static final String[] glyphs={
        "0e11131519110e","040c040404040e","0e11010204081f","1e01010e01011e","02060a121f0202",
        "1f10101e01011e","0e10101e11110e","1f010204080808","0e11110e11110e","0e11110f01010e",
        "19190204081313","0e11111111110e","1e11111e141211","1e11111e11111e","0e04040404040e","1f040404040404"
    };
    static final int[][] dots=new int[glyphs.length][7];
    static {for(int i=0;i<dots.length;i++)for(int j=0;j<7;j++)dots[i][j]=Integer.parseInt(glyphs[i].substring(j*2,j*2+2),16);}
    static void matrix(Canvas c,Paint p,String s,float x,float y,float step,int color){
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        for(int i=0;i<s.length();i++){
            int k="0123456789%ORBIT".indexOf(s.charAt(i));
            if(k>=0)for(int j=0;j<7;j++)for(int l=0;l<5;l++)
                if((dots[k][j]&(16>>l))!=0)c.drawCircle(x+step*l,y+j*step,step*.39f,p);
            x+=6*step;
        }
    }
    interface Host { void resize(); void key(int which); void touched(); }
    Host host;
    int mode,level=72;
    boolean plugged,playing,open,preview;
    float progress;
    String title="",artist="";
    boolean cutout,canResume;
    final Eyes eyes;
    final Scenes scenes;
    int chosen=EYES;
    void theme(int id){
        chosen=(id>=EYES&&id<=SHIP)?id:EYES;
        invalidate();
    }
    NowPlaying clock;
    void eyeOptions(boolean movement,boolean night){
        eyes.tilt=movement;eyes.sleepy=night;eyes.update();invalidate();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();eyes.update();}
    @Override protected void onDetachedFromWindow(){eyes.stop();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int vis){super.onWindowVisibilityChanged(vis);if(eyes!=null)eyes.update();}
    @Override protected void onVisibilityChanged(View v,int vis){super.onVisibilityChanged(v,vis);if(eyes!=null)eyes.update();}

    long trackSince;
    void track(String name,String by){
        if(!title.equals(name)||!artist.equals(by)){
            title=name;artist=by;trackSince=SystemClock.uptimeMillis();describe();
        }
    }
    boolean named(){return mode==MUSIC&&!title.isEmpty();}
    float compact(){
        if(mode==MONITOR)return Math.min(wide,Math.max(small,cutout?174:138));
        return named()?Math.min(wide,Math.max(small,cutout?196:214)):small;
    }
    float wide=314,small=132,high=40;
    ValueAnimator animator;
    Capsule(Context context,boolean demo){
        super(context);preview=demo;eyes=new Eyes(this);scenes=new Scenes(this);
        setClickable(true);
        setOnClickListener(v->toggle());
        describe();
    }
    void describe(){
        eyes.update();scenes.changed();
        setContentDescription((mode>=EYES?Scenes.NAMES[mode-EYES]+", battery "+level+"%":named()?title+" · "+artist:mode==MUSIC?(playing?"Playing":"Paused"):
                (plugged?"Charging ":"Battery ")+level+"%")+(open?". Collapse":". Expand"));
        invalidate();
    }
    float w(){return compact()+(wide-compact())*progress;}
    float h(){return high+((mode==MUSIC?142:mode==EYES?130:mode>EYES?146:88)-high)*progress;}
    void toggle(){if(mode==EYES)eyes.wink();else if(mode>EYES)scenes.touch();trackSince=SystemClock.uptimeMillis();expand(!open,true); if(host!=null)host.touched();}
    void expand(boolean yes,boolean animate){
        if(animator!=null)animator.cancel();
        open=yes; describe();
        if(!animate||!ValueAnimator.areAnimatorsEnabled()){
            progress=yes?1:0; if(host!=null)host.resize();invalidate();return;
        }
        animator=ValueAnimator.ofFloat(progress,yes?1:0);
        animator.setDuration(yes?320:240);
        animator.setInterpolator(new PathInterpolator(.2f,.82f,.24f,1f));
        animator.addUpdateListener(a->{progress=(float)a.getAnimatedValue();if(host!=null)host.resize();invalidate();});
        animator.start();
    }
    int hit=-1;
    int hitAt(MotionEvent e){
        float x=(e.getX()-getWidth()/2f)/density,y=(e.getY()-getHeight()/2f)/density;
        if(Math.abs(x)>w()/2||Math.abs(y)>h()/2)return -1;
        if(mode>=EYES&&canResume&&open&&progress>.94f&&y>h()/2-46&&Math.abs(x-42)<30)return 2;
        if(mode==MUSIC&&open&&progress>.94f&&y>=10&&Math.abs(x)<92)
            return x<-30?1:x>30?3:2;
        return 0;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int key=hitAt(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: hit=key;return hit>=0;
            case MotionEvent.ACTION_CANCEL: hit=-1;break;
            case MotionEvent.ACTION_UP:
                if(hit==key&&hit>=0){
                    if(key==0)performClick();
                    else if(host!=null){performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);host.key(key);host.touched();}
                }
                hit=-1;break;
        }
        return true;
    }
    void color(int col){p.setColor(col);p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.ROUND);}
    void line(Canvas c,float x,float y,float xx,float yy,float thickness,int col){
        color(col);p.setStrokeWidth(thickness);c.drawLine(x,y,xx,yy,p);
    }
    void label(Canvas c,String s,float x,float y,float size,float max,int col){
        color(col);p.setTypeface(MED);p.setTextSize(size);
        c.drawText(TextUtils.ellipsize(s,p,Math.max(1,max),TextUtils.TruncateAt.END).toString(),x,y,p);
    }
    void rolling(Canvas c,String text,float x,float y,float size,float max,int col){
        color(col);p.setTypeface(MED);p.setTextSize(size);
        float overflow=p.measureText(text)-max;
        if(overflow<=0||!ValueAnimator.areAnimatorsEnabled()||progress<.99f){
            label(c,text,x,y,size,max,col);return;
        }
        float travel=overflow*30;
        float phase=(SystemClock.uptimeMillis()-trackSince)%(2*travel+2600);
        float dx=Math.min(overflow,Math.max(0,Math.min((phase-1300)/30,(2*travel+2600-phase)/30)));
        c.save();c.clipRect(x,y-size-2,x+max,y+size*.35f);
        c.drawText(text,x-dx,y,p);c.restore();
        if(isShown())postInvalidateDelayed(40);
    }
    void disk(Canvas c,float x,float y,float r){
        if(chosen==CAT){
            boolean moving=playing&&ValueAnimator.areAnimatorsEnabled();
            long t=moving?SystemClock.uptimeMillis():0;
            scenes.cat.draw(c,x,y+r*.91f,r*.093f,t,false,false,true,false);
            if(moving&&isShown())postInvalidateDelayed(115);
            return;
        }
        color(0xff070809);c.drawCircle(x,y,r,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);
        for(float i=r-1;i>r*.38f;i-=2.2f){p.setColor(0xff4a4b4d);c.drawCircle(x,y,i,p);}
        color(ORANGE);c.drawCircle(x,y,r*.39f,p);color(INK);c.drawCircle(x,y,r*.105f,p);
    }
    void bolt(Canvas c,float x,float y,float size){
        c.save();c.translate(x,y);c.scale(size,size);
        path.reset();path.moveTo(2,-10);path.lineTo(-7,1);path.lineTo(-1,1);path.lineTo(-3,10);
        path.lineTo(7,-2);path.lineTo(1,-2);path.close();color(ORANGE);c.drawPath(path,p);c.restore();
    }
    void triangle(Canvas c,float x,float y,float scale,int col){
        color(col);path.reset();path.moveTo(x-5*scale,y-7);path.lineTo(x+6*scale,y);path.lineTo(x-5*scale,y+7);path.close();c.drawPath(path,p);
    }
    static String time(long ms){
        long seconds=ms/1000;return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
    void timeline(Canvas c,float w){
        if(!named()||clock==null||!clock.available())return;
        long pos=clock.positionMs(),total=clock.duration;
        if(pos<0||total<=0)return;
        float start=total>=6000000?71:57,end=w-start;
        if(end<=start)return;
        label(c,time(pos),18,75,11,start-20,DIM);
        label(c,time(total),end+10,75,11,start-14,DIM);
        line(c,start,71,end,71,3,0xff48494c);
        float x=start+(end-start)*(pos/(float)total);
        if(x>start)line(c,start,71,x,71,3,ORANGE);
        color(ORANGE);c.drawCircle(x,71,3,p);
        if(!clock.paused&&playing&&pos<total&&isShown())postInvalidateDelayed(250);
    }
    void face(Canvas c,float w,float h){
        if(mode==EYES)eyes.draw(c,w,h,progress);else scenes.draw(c,w,h,Math.min(h/2,30));
        if(progress<.82f)return;
        int a=c.saveLayerAlpha(0,0,w,h,Math.min(255,(int)(255*(progress-.82f)/.18f)));
        float center=w*.5f-(canResume?34:0);
        String s=level+"%";
        if(plugged)bolt(c,center-30,h-21,.75f);
        else{color(ORANGE);c.drawCircle(center-29,h-21,3.8f,p);}
        matrix(c,p,s,center-17,h-27,2,WHITE);
        if(canResume){
            float x=w*.5f+42;
            color(ORANGE);c.drawRoundRect(x-25,h-36,x+25,h-6,16,16,p);
            triangle(c,x+1,h-21,1,INK);
        }
        c.restoreToCount(a);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=w(),h=h();
        c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(density,density);c.translate(-w/2,-h/2);
        float r=Math.min(h/2,30);
        rect.set(.6f,.6f,w-.6f,h-.6f);
        color(mode==EYES?0xff302d37:INK);c.drawRoundRect(rect,r,r,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.15f);p.setColor(0xff555659);c.drawRoundRect(rect,r,r,p);
        if(mode>=EYES){
            face(c,w,h);c.restore();return;
        }
        if(progress<.52f){
            int a=c.saveLayerAlpha(0,0,w,h,(int)(255*(1-progress/.52f)));
            float y=h/2;
            if(mode==MUSIC){
                if(named()&&cutout){
                    label(c,title,13,y+4,12,w/2-30,WHITE);
                    label(c,artist.isEmpty()?"Spotify":artist,w/2+17,y+4,12,w/2-30,ORANGE);
                }else{
                disk(c,22,y,12);
                if(named()){
                    label(c,title,42,y-1,12.4f,w-84,WHITE);
                    label(c,artist.isEmpty()?"Spotify":artist,42,y+12,10.5f,w-84,DIM);
                }
                for(int i=0;i<7;i++){
                    float b=playing?2f+7f*(float)Math.pow(Math.sin(SystemClock.uptimeMillis()*.006+i*.83),2):2;
                    line(c,w-35+i*3.5f,y-b,w-35+i*3.5f,y+b,2.1f,ORANGE);
                }}
            }else{
                if(plugged)bolt(c,22,y,1);
                else {color(0xff515255);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);
                    c.drawCircle(22,y,8,p);p.setColor(ORANGE);c.drawArc(14,y-8,30,y+8,-90,level*3.6f,false,p);}
                String percent=level+"%";float step=level>=100?1.64f:2;
                matrix(c,p,percent,w-14-(6*percent.length()-2)*step,y-3*step,step,WHITE);
            }
            c.restoreToCount(a);
        }
        if(progress>.52f){
            int a=c.saveLayerAlpha(0,0,w,h,(int)(255*(progress-.52f)/.48f));
            float m=w/2;
            if(mode==MUSIC){
                disk(c,38,37,21);
                if(named()){
                    rolling(c,title,70,34,16,w-92,WHITE);
                    label(c,artist.isEmpty()?"Spotify":artist,70,54,13,w-92,DIM);
                }else{
                    label(c,playing?"Playing":"Paused",70,34,16,w-92,WHITE);
                    label(c,(plugged?"Charging":"Battery")+"  ·  "+level+"%",70,53,13,w-92,DIM);
                }
                timeline(c,w);
                color(ORANGE);c.drawCircle(m,105,22,p);
                if(playing){line(c,m-3.5f,99,m-3.5f,111,4,INK);line(c,m+3.5f,99,m+3.5f,111,4,INK);}
                else triangle(c,m+1,105,1.15f,INK);
                for(int k:new int[]{-1,1}){
                    triangle(c,m+60*k,105,k,WHITE);line(c,m+67*k,99,m+67*k,111,2.4f,WHITE);
                }
            }else{
                if(plugged)bolt(c,30,35,1.2f);else {color(ORANGE);c.drawCircle(30,34,5,p);}
                label(c,plugged?"Charging":"Battery",48,41,17,w-143,WHITE);
                String s=level+"%";matrix(c,p,s,w-20-(s.length()*6-2)*2.65f,26,2.65f,WHITE);
                for(int i=0;i<40;i++){float x=24+(w-48)*i/39;line(c,x,58,x,65,2.6f,i*2.5f<level?ORANGE:0xff48494d);}
            }
            c.restoreToCount(a);
        }
        c.restore();
        if(mode==MUSIC&&!open&&playing&&isShown()&&ValueAnimator.areAnimatorsEnabled())postInvalidateDelayed(65);
    }
}
