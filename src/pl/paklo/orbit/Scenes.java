package pl.paklo.orbit;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import java.util.Calendar;
import static pl.paklo.orbit.Capsule.*;

final class Scenes {
    static final String[] NAMES={"Eyes","Cat","Monitor","Valley","Core","Space"};
    static final String[] TIPS={
        "Tilt your phone or tap the eyes.",
        "Tap the cat to make it jump. Play a song and it dances.",
        "Network traffic, RAM use and battery temperature.",
        "The valley changes throughout the day. Tap the sky.",
        "Tap the cube to send out a pulse.",
        "Tap the rocket or plug in your charger for a speed boost."
    };
    static int choice(SharedPreferences prefs){
        int n=prefs.getInt("scene",EYES);
        return n>=EYES&&n<=SHIP?n:EYES;
    }
    final Capsule v;
    final Paint ink=new Paint(),glow=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path mask=new Path();
    final RectF dst=new RectF();
    final Meter meter;
    static final int W=160,H=54;
    final Bitmap buffer=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
    final Canvas pixel=new Canvas(buffer);
    final float[] x3=new float[8],y3=new float[8],z3=new float[8];
    long press=-9000,clockAt,origin=SystemClock.uptimeMillis();
    int day;
    int lastMode=-1;
    Scenes(Capsule parent){v=parent;meter=new Meter(v);ink.setFilterBitmap(false);}
    void touch(){press=SystemClock.uptimeMillis();v.invalidate();}
    void changed(){
        if(lastMode==v.mode)return;
        lastMode=v.mode;
        meter.reset();press=-9000;origin=SystemClock.uptimeMillis();
    }
    void tick(int delay){
        if(v.getWindowVisibility()==android.view.View.VISIBLE&&v.isShown()&&v.isAttachedToWindow())
            v.postInvalidateDelayed(delay);
    }
    static int band(int hour){return hour<5||hour>=21?3:hour<9?0:hour<17?1:2;}
    void draw(Canvas c,float w,float h,float r){
        long now=SystemClock.uptimeMillis();
        if(now>=clockAt){day=band(Calendar.getInstance().get(Calendar.HOUR_OF_DAY));clockAt=now+30000;}
        boolean animated=ValueAnimator.areAnimatorsEnabled();
        long t=animated?Math.max(0,now-origin):0;
        long age=animated?now-press:9000;
        float panel=h-40*v.progress;
        mask.reset();mask.addRoundRect(1,1,w-1,h-1,r,r,Path.Direction.CW);
        c.save();c.clipPath(mask);c.clipRect(0,0,w,panel);
        int period;
        switch(v.mode){
            case MONITOR:
                meter.draw(c,w,panel,t);period=1000;break;
            case CORE:
                core(c,w,panel,t,age);period=age<1000?45:75;break;
            default:
                if(v.mode==CAT){
                    rooftop(t,age);period=age<1100?70:115;
                }else if(v.mode==WORLD){
                    valley(t,age);period=age<1250?65:300;
                }else{
                    space(t,age);period=v.plugged||age<1800?55:85;
                }
                dst.set(0,0,w,panel);
                c.drawBitmap(buffer,null,dst,ink);
        }
        c.restore();
        if(animated||v.mode==MONITOR)tick(period);
        else if(v.mode==WORLD)tick(30000);
    }

    // Pixel drawing helpers. Use a small native grid, scaled with nearest-neighbour sampling.
    static int mix(int a,int b,float f){
        return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),
           (int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    static int hash(int i){int z=i*1597334677;return (z^(z>>>13))&0x7fffffff;}
    void block(int x,int y,int w,int h,int color){
        ink.setColor(color);pixel.drawRect(x,y,x+w,y+h,ink);
    }
    void star(int x,int y,int n,int col){
        block(x-n,y,n*2+1,1,col);block(x,y-n,1,n*2+1,col);
    }
    void circle(int x,int y,int radius,int col){
        ink.setColor(col);pixel.drawCircle(x,y,radius,ink);
    }
    void sky(int a,int b,int height){
        for(int y=0;y<height;y++)block(0,y,W,1,mix(a,b,y/(float)height));
    }
    void stars(long t,int count){
        for(int i=1;i<=count;i++){
            int u=hash(i+70),x=u%160,y=(u/401)%31;
            boolean bright=(t/520+i)%9==0;
            star(x,y,bright&&i%3==0?1:0,bright?0xfffefbe2:0xff9f9ecc);
        }
    }
    static final int[][] PALETTES={
        {0xff7458a4,0xffffbf91,0xffffeeaf,0xffac769d,0xff785784,0xff3d385d,0xff261f41,0xffec98a0,0xff544477},
        {0xff3079c7,0xffbdeefa,0xfffff1b3,0xff87aada,0xff517eac,0xff235e78,0xff123747,0xff65c3d6,0xff1a7796},
        {0xff61388c,0xffff8a52,0xffffdf93,0xffc05467,0xff873960,0xff492b55,0xff231d3b,0xfffe9059,0xff663561},
        {0xff0f1033,0xff695799,0xfffff7dd,0xff454478,0xff30365c,0xff1a244b,0xff0c122a,0xff6153a5,0xff1c2450}
    };
    void tree(int x,int y,int n,int col){
        block(x-1,y-n,2,n+1,col);
        for(int j=0;j<3;j++){
            int peak=y-n+j*n/5;
            for(int k=0;k<n*2/5;k++){
                int width=(int)((.28+.09*j)*k);
                block(x-width,peak+k,2*width+1,1,col);
            }
        }
    }
    void cloud(int x,int y,int col){
        block(x,y,27,1,col);block(x+4,y-2,17,2,col);
        block(x+8,y-4,9,2,col);block(x+29,y,5,1,col);
    }
    void valley(long t,long age){
        int[] p=PALETTES[day];
        sky(p[0],p[1],36);
        if(day==3)stars(t,45);
        int sun=day==0?45:day==1?111:day==2?96:48;
        int sy=day==3?12:day==1?10:21;
        circle(sun,sy,8,p[2]);
        if(day==3)circle(sun+4,sy-3,7,mix(p[0],p[1],.26f));
        int cloudColor=mix(p[1],0xffffffff,day==3?.08f:.5f);
        for(int i=0;i<4;i++)cloud((int)((t/185+i*59+45)%226)-36,5+i*4,cloudColor);
        for(int i=0;i<3;i++)for(int x=0;x<W;x++){
            int d=Math.abs(77-x);
            int y=(int)(29+i*5-d*(.17+.028*i)+Math.sin(.122*x+i)*3.8+Math.sin(.28*x+i*2)*1.8);
            y=Math.max(9,Math.min(35,y));
            block(x,y,1,36-y,p[i+3]);
            if(i==0&&y<17)block(x,y,1,(18-y)/2,mix(p[3],p[2],.70f));
        }
        for(int y=36;y<H;y++){
            block(0,y,W,1,mix(p[7],p[8],(y-36)/18f));
            block(sun-4+(int)(4*Math.sin(y*5+t*.003)),y,hash(y)%10+1,1,mix(p[2],p[7],.14f));
        }
        for(int i=1;i<45;i++){
            int a=hash(i);block((int)((a+t/290)%160),37+a%17,1+a%6,1,p[7]);
        }
        for(int x=0;x<W;x++){
            int d=Math.abs(x-79);
            int y=55-(int)(d*.21+2*Math.sin(x*.11));
            block(x,y,1,19,p[6]);
        }
        for(int i=0;i<14;i++){
            int x=i<7?i*6:160-(i-7)*7;
            tree(x,43,9+hash(i+1)%15,p[6]);
        }
        tree(9,54,46,p[6]);tree(149,54,35,p[6]);tree(132,54,23,p[6]);
        block(31,35,14,9,p[6]);block(42,29,2,6,p[6]);
        for(int i=0;i<8;i++)block(38-i,29+i,i*2+1,1,p[6]);
        block(34,37,3,3,0xffffce77);block(40,37,2,4,0xffffac58);
        if(age<1100){
            int x=133-(int)(age*.095),y=4+(int)(age*.027);
            for(int i=0;i<17;i++)block(x+i,y-i/4,2,1,mix(0xfffffcd7,p[0],i/17f));
            star(x,y,2,0xffffffff);
        }
    }
    static final int OR=0xffff6c30;
    final PixelCat cat=new PixelCat();
    void rooftop(long t,long age){
        sky(0xff302354,0xffee8da0,H);stars(t,33);
        circle(132,12,8,0xffffdf93);circle(135,9,7,0xff503569);
        for(int j=0;j<2;j++)for(int i=0;i<20;i++){
            int n=hash(i+1+j*23),y=27+n%11+j*8,x=i*9-4;
            int color=j==0?0xff784c80:0xff46355f;
            block(x,y,10,44,color);block(x+1,y-2,6,3,color);
            if(i%3==1)block(x+3,y-9,1,10,color);
            for(int b=1;b<8;b+=3)for(int r=y+2;r<45;r+=4)
                if(hash(r+x+b)%4==0)block(x+b,r,2,2,j==0?0xffdb94a3:0xffffbe80);
        }
        block(0,47,W,7,0xff241934);block(0,47,W,2,0xffffaf8c);
        for(int i=0;i<18;i++)block(i*10,49,1,4,0xff77405c);
        long phase=t%20400;
        boolean nap=phase>=14500&&age>=1200;
        boolean left=phase>=7100&&phase<14500;
        int offset=phase<7100?(int)(phase*80/7100):left?80-(int)((phase-7100)*80/7400):0;
        int x=v.cutout&&!v.open?39:40+offset;
        boolean jump=age<650;
        int height=jump?(int)Math.round(Math.sin(age*Math.PI/650)*5):0;
        block(x-17+height,47,34-2*height,2,0xff9f5574);
        cat.draw(pixel,x,47-height,2,t,left,nap,false,jump);
        if(nap){
            for(int n=0;n<2;n++){
                int xx=x+24+n*7,yy=16-6*n-(int)(t/300%3);
                block(xx,yy,5,1,0xffffefcf);block(xx,yy+4,5,1,0xffffefcf);
                for(int k=1;k<4;k++)block(xx+4-k,yy+k,1,1,0xffffefcf);
            }
        }else if(age<1150){
            int xx=x+(left?24:-32),yy=15-(int)(age/100);
            block(xx,yy,3,2,0xffff7097);block(xx+4,yy,3,2,0xffff7097);
            for(int j=0;j<4;j++)block(xx+j,yy+2+j,7-j*2,1,0xffff7097);
            block(xx+1,yy+1,1,1,0xffffe8d0);
        }
    }
    void space(long t,long age){
        boolean warp=v.plugged||age<1800;
        sky(0xff0a1028,0xff303164,H);
        int planet=32+(int)(8*Math.sin(.00035*t));
        circle(planet,19,12,0xff8278dc);circle(planet-3,16,10,0xffab8ceb);
        for(int i=-20;i<=20;i++){
            int y=19-i/4;
            if(i<-11||i>11||y>=17)block(planet+i,y,1,2,0xffffb89c);
        }
        for(int i=1;i<=53;i++){
            int n=hash(i+34),y=(n/109)%54;
            int x=179-(int)((n+t*(warp?7:1)/(11+n%39))%205);
            int color=i%4==0?0xffffe6af:i%2==0?0xff94d9ff:0xff9088da;
            if(warp)block(x,y,4+n%20,1,color);
            else star(x,y,i%11==0?1:0,color);
        }
        int cx=v.cutout&&!v.open?110:96;
        int cy=26+(int)(Math.sin(t*.0028)*4);
        pixel.save();pixel.translate(cx,cy);
        int trail=(warp?44:12)+(int)((t/85)%6);
        for(int i=-4;i<=4;i++){
            int len=trail*(6-Math.abs(i))/6+hash(i+12)%4;
            block(-16-len,i,len,1,warp?0xff5daaff:0xffff5b28);
            if(Math.abs(i)<3)block(-16-len*2/3,i,len*2/3,1,warp?0xffc7feff:0xffffd673);
        }
        for(int i=0;i<10;i++){
            block(-16+i/3,-14+i,5+i,1,0xffff6943);
            block(-16+i/3,14-i,5+i,1,0xffa43a4b);
        }
        block(-19,-6,9,13,0xff596480);block(-18,-5,2,11,0xffb3bcda);
        for(int i=-7;i<=7;i++){
            int len=38-(int)(Math.pow(Math.abs(i),1.45));
            block(-13,i,len,1,i<-3?0xfff9f8fe:i>3?0xff8994bb:0xffd5daf3);
            if(len>32)block(len-18,i,5,1,i>2?0xffc64531:OR);
        }
        circle(5,-1,6,0xff344063);circle(5,-1,4,0xff50b6eb);
        block(3,-4,4,2,0xffd6faff);block(2,-3,2,2,0xffd6faff);
        block(-10,-5,2,10,0xfff66034);block(-6,0,3,2,0xff7585b0);
        pixel.restore();
    }

    void core(Canvas c,float w,float h,long t,long age){
        c.drawColor(0xff121419);
        float pulse=age<1000?1-age/1000f:0;
        float mid=w*.5f+(v.cutout?(1-v.progress)*w*.22f:0),cy=h*.50f;
        float radius=h*(.198f+pulse*.044f);
        double a=t*.0011+.55+Math.PI*2*(1-pulse)*(1-pulse);
        double b=.36+.23*Math.sin(t*.00095);
        float ca=(float)Math.cos(a),sa=(float)Math.sin(a),cb=(float)Math.cos(b),sb=(float)Math.sin(b);
        glow.setStyle(Paint.Style.FILL);
        for(int i=0;i<6;i++){
            glow.setColor(0x0aff5c1f);c.drawCircle(mid,cy,radius*(2.2f-.26f*i),glow);
        }
        for(int i=0;i<42;i++){
            int n=hash(37+i);
            float px=(float)(w*.5+Math.cos(i*3.2+t*.00024)*w*(.15+(n%40)*.01));
            float py=(float)(cy+Math.sin(i*21.2+t*.00045)*h*(.1+(n%37)*.01));
            glow.setColor(i%4==0?0xfffac19d:i%2==1?0xff823c25:0xfff76524);
            c.drawCircle(px,py,h*(i%4==0?.015f:.009f),glow);
        }
        for(int side=-1;side<=1;side+=2)for(int j=0;j<20;j++){
            float xx=w*.5f+side*(.21f+j*.013f)*w;
            float size=h*(.02f+.13f*(float)Math.pow(Math.sin(j*.24+t*.002),4));
            v.line(c,xx,cy-size,xx,cy+size,Math.max(.7f,w*.004f),j%3==0?0xffa34a24:0xff522d22);
        }
        for(int i=0;i<8;i++){
            int x=(i&1)*2-1,y=(i&2)-1,z=(i&4)/2-1;
            float u=x*ca+z*sa,k=z*ca-x*sa;
            float depth=y*sb+k*cb;
            float scale=radius*6/(6-depth);
            x3[i]=mid+scale*u;y3[i]=cy+scale*(y*cb-k*sb);z3[i]=depth;
        }
        for(int draw=0;draw<2;draw++)for(int i=0;i<8;i++)for(int bit=1;bit<8;bit*=2){
            if((i&bit)!=0)continue;
            int j=i|bit;
            boolean bright=z3[i]+z3[j]>0;
            if(bright!=(draw==1))continue;
            float sw=Math.max(1,h*.018f);
            v.line(c,x3[i],y3[i],x3[j],y3[j],sw*3,0x33ff5920);
            v.line(c,x3[i],y3[i],x3[j],y3[j],sw,bright?0xffffad6c:0xffbd4922);
        }
        glow.setColor(0xffffebd0);c.drawCircle(mid,cy,h*.032f,glow);
        for(int i=0;i<8;i++)if(z3[i]>0)c.drawCircle(x3[i],y3[i],h*.024f,glow);
        if(pulse>0){
            glow.setStyle(Paint.Style.STROKE);glow.setStrokeWidth(1.5f);
            glow.setColor(Color.argb((int)(220*pulse),255,124,56));
            c.drawCircle(mid,cy,(1-pulse)*w*.66f,glow);
        }
    }
}
