package pl.paklo.orbit;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.os.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import static pl.paklo.orbit.Capsule.*;

public final class Main extends Activity implements Capsule.Host {
    static final int PANEL=0xff232427,SOFT=0xff353639;
    SharedPreferences prefs;
    LinearLayout root;
    TextView action,info,status;
    final NowPlaying spotify=NowPlaying.instance;
    final NowPlaying.Observer metadata=this::showTrack;
    void showTrack(){
        boolean enabled=prefs.getBoolean("spotify",true)&&prefs.getBoolean("music",true);
        boolean has=enabled&&spotify.available();
        if(demo.mode>=EYES)status.setText(Scenes.TIPS[demo.mode-EYES]);
        else if(demo.mode==BATTERY)status.setText(demo.plugged?"Charging preview":"Battery preview");
        else if(!enabled)status.setText("Track info is off.");
        else if(!has)status.setText("Waiting for a Spotify track…");
        else status.setText((spotify.paused?"Paused  ·  ":"")+spotify.title+(spotify.artist.isEmpty()?"":"  ·  "+spotify.artist));
        if(demo.mode==MUSIC){
            demo.track(has?spotify.title:"",has?spotify.artist:"");
            if(has)demo.playing=!spotify.paused;
            demo.describe();
        }
    }
    void watchTrack(){
        spotify.policy(prefs.getBoolean("online",false)&&prefs.getBoolean("spotify",true)&&prefs.getBoolean("music",true));
        if(prefs.getBoolean("spotify",true)&&prefs.getBoolean("music",true))spotify.subscribe(this,metadata);
        else spotify.unsubscribe(metadata);
        showTrack();
    }
    @Override protected void onDestroy(){
        spotify.unsubscribe(metadata);super.onDestroy();
    }
    TextView[] tabs=new TextView[4];
    Capsule demo;
    final TextView[] picks=new TextView[6];
    Switch enabled,quiet;
    boolean syncing;
    void choose(int id){
        if(id<EYES||id>SHIP)return;
        prefs.edit().putInt("scene",id).putBoolean("eyes",true).putBoolean("quiet",false).apply();
        syncing=true;
        if(enabled!=null)enabled.setChecked(true);
        if(quiet!=null)quiet.setChecked(false);
        syncing=false;
        sample(0);highlight();refresh();updateIsland();
    }
    void highlight(){
        for(int i=0;i<6;i++){
            boolean active=Scenes.choice(prefs)==i+EYES&&prefs.getBoolean("eyes",true)&&!prefs.getBoolean("quiet",false);
            TextView t=picks[i];if(t==null)continue;
            button(t,active?0xff443024:PANEL,active?0xffff9464:WHITE);
            t.setSelected(active);
            if(active){
                GradientDrawable g=bg(0xff3d281f,50);g.setStroke(dp(1),ORANGE);
                t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),g,null));
            }
        }
        tabs[0].setText(Scenes.NAMES[Scenes.choice(prefs)-EYES]);
    }
    void picker(){
        section("ISLAND THEME");
        for(int row=0;row<2;row++){
            LinearLayout strip=layout(LinearLayout.HORIZONTAL);
            for(int col=0;col<3;col++){
                int k=row*3+col;
                TextView b=text(Scenes.NAMES[k],14,WHITE);
                b.setTypeface(MED);b.setSingleLine(true);picks[k]=b;
                b.setOnClickListener(v->choose(k+EYES));
                LinearLayout.LayoutParams spec=new LinearLayout.LayoutParams(0,-1,1);
                if(col>0)spec.leftMargin=dp(7);
                strip.addView(b,spec);
            }
            put(root,strip,46,8);
        }
        highlight();
    }

    boolean awaiting;
    int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    GradientDrawable bg(int col,int radius){
        GradientDrawable a=new GradientDrawable();a.setColor(col);a.setCornerRadius(dp(radius));return a;
    }
    void button(TextView t,int col,int text){
        t.setTextColor(text);t.setGravity(Gravity.CENTER);
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),bg(col,50),null));
    }
    TextView text(String s,int size,int col){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(col);t.setTextSize(size);t.setIncludeFontPadding(false);return t;
    }
    LinearLayout layout(int direction){
        LinearLayout l=new LinearLayout(this);l.setOrientation(direction);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void put(LinearLayout parent,View v,int h,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));lp.topMargin=dp(top);parent.addView(v,lp);
    }
    void section(String s){
        TextView t=text(s,11,DIM);t.setTypeface(Typeface.MONOSPACE);t.setLetterSpacing(.13f);t.setPadding(dp(6),0,0,0);
        put(root,t,-2,22);
    }
    LinearLayout card(){
        LinearLayout l=layout(LinearLayout.VERTICAL);l.setBackground(bg(PANEL,24));l.setPadding(dp(16),dp(10),dp(16),dp(10));
        put(root,l,-2,10);return l;
    }
    void note(LinearLayout l,String s){
        TextView t=text(s,13,DIM);t.setLineSpacing(dp(2),1);t.setPadding(0,0,0,dp(6));put(l,t,-2,4);
    }
    void option(LinearLayout l,String key,String name,boolean def){
        Switch sw=new Switch(this);sw.setText(name);sw.setTextColor(WHITE);sw.setTextSize(15);
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{ORANGE,0xffb5b6b9}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{0xff824328,0xff494a4d}));
        sw.setChecked(prefs.getBoolean(key,def));sw.setMinimumHeight(dp(48));sw.setSwitchPadding(dp(10));
        if(key.equals("eyes"))enabled=sw;
        if(key.equals("quiet"))quiet=sw;
        sw.setOnCheckedChangeListener((b,on)->{if(syncing)return;prefs.edit().putBoolean(key,on).apply();updateIsland();refresh();});
        put(l,sw,-2,0);
    }
    void slider(LinearLayout l,String name,String key,int from,int to,int def){
        LinearLayout row=layout(LinearLayout.HORIZONTAL);
        TextView value=text("",13,ORANGE);value.setTypeface(Typeface.MONOSPACE);
        row.addView(text(name,15,WHITE),new LinearLayout.LayoutParams(0,-2,1));row.addView(value);
        put(l,row,-2,8);
        SeekBar seek=new SeekBar(this);seek.setMax(to-from);seek.setContentDescription(name);
        seek.setProgressTintList(ColorStateList.valueOf(ORANGE));
        seek.setThumbTintList(ColorStateList.valueOf(WHITE));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){
                int n=v+from;value.setText(n<0?"AUTO":n+" dp");
                if(user){
                    prefs.edit().putInt(key,n).apply();
                    if(key.equals("width")){demo.small=n;demo.invalidate();}
                    updateIsland();
                }
            }
        });
        int initial=prefs.getInt(key,def);
        value.setText(initial<0?"AUTO":initial+" dp");seek.setProgress(initial-from);put(l,seek,42,0);
    }
    void updateIsland(){if(Island.live!=null)Island.live.sync();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);prefs=getSharedPreferences("orbit",0);
        awaiting=state!=null&&state.getBoolean("awaiting");
        getWindow().setDecorFitsSystemWindows(false);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
        root=layout(LinearLayout.VERTICAL);root.setGravity(Gravity.TOP);root.setPadding(dp(18),dp(6),dp(18),dp(32));scroll.addView(root);
        setContentView(scroll);
        put(root,new Panel(this,true),66,0);
        FrameLayout stage=new FrameLayout(this);
        stage.addView(new Panel(this,false),-1,-1);
        demo=new Capsule(this,true);demo.host=this;demo.clock=spotify;demo.small=prefs.getInt("width",132);
        demo.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{demo.wide=Math.min(338,(r-l)/demo.density-24);demo.invalidate();});
        stage.addView(demo,-1,-1);put(root,stage,202,2);
        LinearLayout modes=layout(LinearLayout.HORIZONTAL);modes.setBackground(bg(PANEL,50));modes.setPadding(dp(4),dp(4),dp(4),dp(4));
        String[] names={"Eyes","Music","Power","Battery"};
        for(int i=0;i<4;i++){
            int index=i;
            TextView t=text(names[i],12,WHITE);tabs[i]=t;t.setTypeface(MED);
            modes.addView(t,new LinearLayout.LayoutParams(0,-1,1));t.setOnClickListener(v->sample(index));
        }
        put(root,modes,50,10);
        status=text("",14,WHITE);status.setTypeface(MED);status.setGravity(Gravity.CENTER);
        put(root,status,-2,14);sample(0);

        picker();
        action=text("",17,INK);action.setTypeface(MED);action.setOnClickListener(v->power());
        put(root,action,58,18);info=text("",13,DIM);info.setGravity(Gravity.CENTER);put(root,info,-2,10);
        section("AFTER UNLOCKING");
        LinearLayout restart=card();
        option(restart,Restore.BOOT,"Start after reboot",true);
        note(restart,"The island comes back when you unlock your phone. Turn it off in Orbit and it stays off, even after a reboot.");
        section("WHEN MUSIC STOPS");
        LinearLayout idle=card();
        option(idle,"eyes","Show theme instead of battery",true);
        option(idle,"tilt","Eyes follow phone tilt",true);
        option(idle,"night","Sleepy eyes from 10 PM to 7 AM",true);
        option(idle,"quiet","Hide when idle",false);
        note(idle,"Tap the theme to check your battery. You can resume music here for a minute after pausing. Picking a theme turns off Hide when idle.");
        section("SPOTIFY");
        LinearLayout spot=card();
        option(spot,"spotify","Track title and artists",true);
        note(spot,"In Spotify, go to Settings and privacy → Playback and turn on Device Broadcast Status. Turn on the island and skip to the next track on your phone.");
        note(spot,"This Spotify setting also shares track info with other apps on your phone.");
        option(spot,"online","Full artist list",false);
        note(spot,"Look up artist credits on the public Spotify track page. Spotify receives the track ID and your IP address. Leave this off to use only the names your player sends.");
        section("POSITION");
        LinearLayout pos=card();
        slider(pos,"Top offset","top",-1,132,-1);
        slider(pos,"Island width","width",116,264,132);
        note(pos,"The island widens to fit song titles. AUTO places it below the status bar. Move the first slider just past AUTO to bring it closer to the camera.");
        section("ACTIVITY");
        LinearLayout flags=card();
        option(flags,"power","Charging animation",true);
        note(flags,"Monitor shows download (↓) and upload (↑) rates across your phone. RAM estimates memory use. BAT shows battery temperature. A dash means the reading is unavailable.");

        section("MUSIC");
        LinearLayout media=card();
        option(media,"music","Playback controls",true);
        note(media,"Play a song and tap the island. The buttons work like headphone controls. The progress bar appears when Spotify shares the playback position and track length.");
        section("PRIVACY");
        note(root,"Orbit 1.5.2 never reads your notifications. Only the optional artist lookup uses the internet. Spotify titles stay in memory. Orbit needs permission to display the island over other apps.");
        section("HOW TO USE");
        note(root,"Tap the island to expand or collapse it. If taps miss, try AUTO. The island hides on the lock screen and in landscape. Unlock your phone in portrait to see it again, unless Hide when idle is on.");
    }
    void sample(int index){
        for(int i=0;i<4;i++)button(tabs[i],i==index?WHITE:PANEL,i==index?INK:DIM);
        demo.theme(Scenes.choice(prefs));
        demo.mode=index==0?demo.chosen:index==1?MUSIC:BATTERY;
        demo.plugged=index==2;demo.playing=index==1;
        showTrack();demo.expand(true,false);
    }
    @Override public void key(int which){
        if(demo.named()){
            if(Island.live!=null&&Island.live.player)Island.live.key(which);
            else message("This is a preview. Use the live island to control playback.");
            return;
        }
        if(which==2)demo.playing=!demo.playing;
        else{
            demo.playing=true;
            message(which==1?"Preview · Previous track":"Preview · Next track");
        }
        demo.describe();
    }
    @Override public void touched(){}
    @Override public void resize(){}
    void refresh(){
        highlight();
        demo.eyeOptions(prefs.getBoolean("tilt",true),prefs.getBoolean("night",true));
        watchTrack();
        boolean on=Island.live!=null;
        action.setText(on?"Turn off island":"Turn on island");button(action,on?SOFT:ORANGE,on?WHITE:0xff131415);
        info.setText(on?(prefs.getBoolean("quiet",false)?"Waiting for activity.":"Island active in portrait."):Settings.canDrawOverlays(this)?"Ready to turn on.":"Allow Orbit to display over other apps.");
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void power(){
        if(Island.live!=null){
            prefs.edit().putBoolean(Restore.ENABLED,false).apply();
            stopService(new Intent(this,Island.class));
            root.postDelayed(this::refresh,350);return;
        }
        if(!Settings.canDrawOverlays(this)){
            awaiting=true;
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException e){awaiting=false;message("Search Settings for “Display over other apps” and select Orbit.");}
        }else start();
    }
    void start(){
        try{startForegroundService(new Intent(this,Island.class));}
        catch(RuntimeException e){message("Couldn’t start the island. Check Orbit’s permissions.");}
        root.postDelayed(this::refresh,400);root.postDelayed(this::refresh,1500);
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("awaiting",awaiting);}
    @Override protected void onResume(){
        super.onResume();refresh();
        if(awaiting&&Settings.canDrawOverlays(this))start();
        awaiting=false;updateIsland();
    }
}
