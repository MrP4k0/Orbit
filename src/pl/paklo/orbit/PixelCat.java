package pl.paklo.orbit;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Arrays;

/** Parts are drawn onto a single 32 x 24 grid before scaling, including the music icon. */
final class PixelCat {
    private static final String KEYS="#vsgmpbyawcoOr";
    private static final int[] COLORS={
        0xff0d091b,0xff9784bc,0xff52486e,0xff302a49,0xff201a33,
        0xffff99ab,0xffd6708d,0xffffe480,0xffffa13a,0xfffff7e5,0xffe6bed0,
        0xffff6826,0xffffb54c,0xffb83522
    };
    private static final String[] HEAD={
        "..##.........##..",
        ".#vv#.......#vv#.",
        ".#spg#######gps#.",
        ".#spbsvvvvvsbps#.",
        ".#sgsggsssggsgs#.",
        ".#ggggggggggggg#.",
        "#vggmmmmmmmmmmgs#",
        "#sgmmmmmmmmmmmgg#",
        "#gmmmmmmmmmmmmmm#",
        "#gmmmmmwwwmmmmmm#",
        "#mppmmwwwwwmmppm#",
        ".#mmmwwpwpwwmmm#.",
        "..##mcwwwwwcm##..",
        "....#########...."
    };
    private static final String[] EYE={"###","wy#","yy#","aa#"};
    private static final String[] SHUT={"....","....","yyy.","...."};
    private static final String[] HAPPY={"....",".y..","y.y.","...."};
    private static final String[] NOSE={"wwpww","#w#w#","w#w#w"};
    private static final String[] BACK={
        "....##########....",
        "..##vvssssssgg##..",
        ".#ssgggggggggggg#.",
        ".#sgggggggggggmm#.",
        "#vgggggggmmwwwwwm#",
        "#sggggmmmccwwwwwm#",
        ".#mmmmcccccwwwwm#.",
        "..##############.."
    };
    private static final String[] SCARF={"..##########.","##rOOooooooO#","#oorrrrroyor#","#Or#..###a##.","###......#..."};
    private static final String[] PAW={"#ggm#","#wwc#",".###."};
    private static final String[] HIND={"#mm#","#cc#",".##."};
    private static final String[] CURL={
        "..####..",
        ".#wwcc#.",
        ".#cc###.",
        ".#gg#...",
        ".#sg#...",
        ".#sg#...",
        ".#ggg#..",
        "..#ggg##",
        "...#mmmg",
        "....####"
    };
    private static final String[] WAVE={
        ".###....",
        "#wwc#...",
        "#ccm#...",
        ".#sg#...",
        ".#sg#...",
        "..#gg#..",
        "..#gg#..",
        "...#gg##",
        "....#mmg",
        ".....###"
    };
    private static final String[] SLEEP={
        "....##########.....",
        "..##vvssssgggg##...",
        ".#ssgggggggggggg#..",
        ".#sggggggggggggmm#.",
        "#vggggggggggmmmmm#.",
        "#sggggggggmmmmmmm#.",
        "#ggggggmmmmmmmmmm#.",
        ".#mmmmmwwwwwwwwww#.",
        "..###############.."
    };
    private static final String[] TUCKED={
        ".###...........",
        "#vsg#########..",
        "#sgggggggswwc#.",
        ".#mmmmmmmccwc#.",
        "..###########.."
    };
    private static final String[] MITTEN={".###.","#www#","#wpw#","#cwc#",".#g#."};
    private final Bitmap sprite=Bitmap.createBitmap(32,24,Bitmap.Config.ARGB_8888);
    private final int[] data=new int[32*24];
    private final Paint brush=new Paint(0);
    PixelCat(){brush.setAntiAlias(false);brush.setFilterBitmap(false);}
    private void part(int x,int y,String[] rows){
        for(int j=0;j<rows.length;j++){
            String line=rows[j];
            for(int i=0;i<line.length();i++){
                char ch=line.charAt(i);
                if(ch!='.')data[(y+j)*32+x+i]=COLORS[KEYS.indexOf(ch)];
            }
        }
    }
    private void face(int x,int y,long t,boolean sleep,boolean pleased){
        part(x,y,HEAD);
        String[] eyes=pleased?HAPPY:sleep||t%3650>=3470?SHUT:EYE;
        part(x+3,y+6,eyes);part(x+12,y+6,eyes);
        part(x+6,y+10,NOSE);
    }
    private static final int[] STRIDE={-1,0,1,0};
    void draw(Canvas canvas,float x,float floor,float scale,long time,boolean left,
              boolean nap,boolean dance,boolean jump){
        Arrays.fill(data,0);
        int step=(int)(time/145%4),swing=STRIDE[step],lift=step%2;
        if(nap){
            part(4,14,SLEEP);
            part(18,20,PAW);part(23,20,PAW);
            face(12,7+(int)(time/1100%2),time,true,false);
            part(3,18,TUCKED);
        }else if(dance){
            part(7,14-lift,BACK);
            part(9,20-lift,PAW);part(18,20-lift,PAW);
            part(9+swing,16-lift,SCARF);
            face(8+swing,3-lift,time,false,step==3);
            part(4,14+swing*3,MITTEN);part(24,14-swing*3,MITTEN);
        }else{
            int bounce=jump?0:lift;
            part(2,10,((time/420)%2==0||jump)?CURL:WAVE);
            part(11+swing,19,HIND);part(17-swing,19,HIND);
            part(7,14-bounce,BACK);
            part(8-swing,20-(step==1||jump?1:0),PAW);
            part(20+swing,20-(step==3||jump?1:0),PAW);
            part(13,16-bounce,SCARF);
            face(12,3-bounce,time,false,jump);
        }
        sprite.setPixels(data,0,32,0,0,32,24);
        canvas.save();
        canvas.translate(x,floor);canvas.scale(left?-scale:scale,scale);
        canvas.drawBitmap(sprite,null,BOUNDS,brush);
        canvas.restore();
    }
    private static final android.graphics.Rect BOUNDS=new android.graphics.Rect(-16,-23,16,1);
}
