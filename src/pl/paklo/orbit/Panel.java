package pl.paklo.orbit;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Panel extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final boolean header;
    final float d=getResources().getDisplayMetrics().density;
    Panel(Context c,boolean h){super(c);header=h;}
    void screw(Canvas c,float x,float y,float a){
        c.save();c.translate(x,y);c.rotate(a);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff171819);c.drawCircle(0,0,9,p);
        p.setShader(new LinearGradient(-5,-6,5,6,0xff85868a,0xff444549,Shader.TileMode.CLAMP));
        c.drawCircle(0,0,7.6f,p);p.setShader(null);
        p.setStrokeWidth(2);p.setColor(0xff26272a);c.drawLine(-6,0,6,0,p);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        c.scale(d,d);float w=getWidth()/d,h=getHeight()/d;
        if(header){
            Capsule.matrix(c,p,"ORBIT",2,h/2-12,4,Capsule.WHITE);
            p.setColor(Capsule.ORANGE);c.drawCircle(127,h/2+10,4,p);
            p.setTextSize(11);p.setTypeface(Typeface.MONOSPACE);p.setColor(0xffb5b6b9);
            String s="GRAPHITE  /  01";c.drawText(s,w-p.measureText(s)-2,h/2+4,p);return;
        }
        Path clip=new Path();clip.addRoundRect(0,0,w,h,26,26,Path.Direction.CW);c.clipPath(clip);
        p.setShader(new LinearGradient(0,0,w,h,0xff48494d,0xff2b2c2f,Shader.TileMode.CLAMP));
        c.drawPaint(p);p.setShader(null);
        p.setColor(0x24cccccc);
        for(int x=6;x<w*.55;x+=7)for(int y=6;y<h;y+=7)c.drawCircle(x,y,.62f,p);
        p.setColor(0xff323337);c.drawCircle(w-7,h-8,h*.89f,p);
        p.setStyle(Paint.Style.STROKE);
        for(int i=0;i<36;i++){
            float r=h*.89f-i*3.1f;p.setStrokeWidth(1);
            p.setColor(0xff212225);c.drawCircle(w-7,h-8,r,p);
            p.setColor(0xff48494d);c.drawCircle(w-7,h-8,r-1,p);
        }
        p.setColor(0xff626367);c.drawRoundRect(.5f,.5f,w-.5f,h-.5f,26,26,p);
        screw(c,21,21,-40);screw(c,w-21,h-21,25);
        p.setStyle(Paint.Style.FILL);p.setColor(Capsule.ORANGE);
        c.drawRoundRect(w-35,19,w-17,23,2,2,p);
        p.setColor(0xffdadbdd);p.setTypeface(Typeface.MONOSPACE);p.setTextSize(10);
        c.drawText("P R E V I E W",16,h-16,p);
    }
}
