package pl.paklo.orbit;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.Toast;
import java.util.List;

public final class Island extends Service implements Capsule.Host {
    static Island live;
    static final String STOP="pl.paklo.orbit.STOP";
    final Handler handler=new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    WindowManager wm;
    WindowManager.LayoutParams lp;
    Capsule view;
    AudioManager audio;
    boolean player,listening,registered,ready,stopping;
    final NowPlaying spotify=NowPlaying.instance;
    final NowPlaying.Observer metadata=()->{
        if(stopping||!listening)return;
        playback();
        handler.removeCallbacks(this.refresh);handler.postDelayed(this.refresh,450);
    };

    int event=-1;
    final Runnable collapse=()->view.expand(false,true);
    final Runnable reset=()->{event=-1;view.expand(false,true);render();};
    final Runnable refresh=this::playback;
    final Runnable forget=()->{if(!view.playing){player=false;render();}};
    final AudioManager.AudioPlaybackCallback callback=new AudioManager.AudioPlaybackCallback(){
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> ignored){
            if(!stopping&&listening){
                handler.removeCallbacks(refresh);
                handler.postDelayed(refresh,300);
            }
        }
    };
    boolean sleeping;
    int attempts;
    DisplayManager displays;
    int state=Display.STATE_UNKNOWN;
    final DisplayManager.DisplayListener screen=new DisplayManager.DisplayListener(){
        public void onDisplayAdded(int id){}
        public void onDisplayRemoved(int id){}
        public void onDisplayChanged(int id){
            if(stopping||id!=Display.DEFAULT_DISPLAY)return;
            Display d=displays.getDisplay(id);
            if(d==null||state==d.getState())return;
            state=d.getState();
            if(state==Display.STATE_ON)wake();
            else if(state==Display.STATE_OFF||state==Display.STATE_DOZE||state==Display.STATE_DOZE_SUSPEND)sleep();
        }
    };
    // Unlock and display broadcasts may arrive before KeyguardManager reports the new state.
    // Retry briefly, then rely on the next unlock event without keeping the CPU awake.
    static final int[] RECHECK={150,350,700,1400,2400};
    final Runnable recheck=this::restoreWindow;
    void sleep(){
        if(stopping||view==null)return;
        sleeping=true;
        handler.removeCallbacks(recheck);handler.removeCallbacks(reset);handler.removeCallbacks(collapse);
        event=-1;
        hide();
        view.expand(false,false);
    }
    void wake(){
        if(stopping||view==null)return;
        sleeping=false;attempts=0;
        handler.removeCallbacks(recheck);
        restoreWindow();
    }
    void restoreWindow(){
        if(sleeping||stopping||view==null)return;
        if(!Settings.canDrawOverlays(this)){stopSelf();return;}
        if(visible()){sync();return;}
        hide();
        if(attempts<RECHECK.length)handler.postDelayed(recheck,RECHECK[attempts++]);
    }
    boolean visible(){
        return !sleeping&&getSystemService(PowerManager.class).isInteractive()
            &&!getSystemService(KeyguardManager.class).isKeyguardLocked()
            &&getResources().getConfiguration().orientation!=Configuration.ORIENTATION_LANDSCAPE;
    }
    void flash(int mode){
        if(!visible())return;
        handler.removeCallbacks(reset);handler.removeCallbacks(collapse);
        event=mode;render();view.expand(true,true);handler.postDelayed(reset,3600);
    }
    final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){
            String a=intent.getAction();
            if(Intent.ACTION_BATTERY_CHANGED.equals(a)){
                boolean plugged=intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;
                view.level=Math.min(100,Math.max(0,100*intent.getIntExtra(BatteryManager.EXTRA_LEVEL,0)
                    /Math.max(1,intent.getIntExtra(BatteryManager.EXTRA_SCALE,100))));
                boolean changed=ready&&plugged!=view.plugged;
                view.plugged=plugged;ready=true;
                if(changed&&prefs.getBoolean("power",true))flash(Capsule.BATTERY);else render();
            }else if(Intent.ACTION_SCREEN_OFF.equals(a)){
                sleep();
            }else if(Intent.ACTION_SCREEN_ON.equals(a)||Intent.ACTION_USER_PRESENT.equals(a)
                     ||Intent.ACTION_USER_UNLOCKED.equals(a))wake();
        }
    };
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        prefs=getSharedPreferences("orbit",0);
        String action=intent==null?null:intent.getAction();
        boolean manualStop=STOP.equals(action);
        if(manualStop)prefs.edit().putBoolean(Restore.ENABLED,false).apply();
        boolean staleRestart=intent==null&&!prefs.getBoolean(Restore.ENABLED,false);
        if(manualStop||staleRestart||!Settings.canDrawOverlays(this)||
                (Restore.RESUME.equals(action)&&!Restore.wanted(this))){
            stopSelf();return START_NOT_STICKY;
        }
        if(live==this){wake();return START_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("orbit","Island status",NotificationManager.IMPORTANCE_LOW));
        PendingIntent settings=PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Island.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
        Notification info=new Notification.Builder(this,"orbit").setSmallIcon(R.drawable.status)
                .setContentTitle("Orbit is on").setContentText("Tap to open settings")
                .setContentIntent(settings).setOngoing(true)
                .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Turn off",stop).build()).build();
        try{startForeground(17,info);}
        catch(SecurityException|IllegalStateException denied){stopSelf();return START_NOT_STICKY;}
        prefs.edit().putBoolean(Restore.ENABLED,true).apply();
        audio=getSystemService(AudioManager.class);
        Context wc=createWindowContextForOverlay();
        wm=wc.getSystemService(WindowManager.class);
        view=new Capsule(wc,false);view.host=this;view.clock=spotify;
        lp=new WindowManager.LayoutParams(1,1,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
        lp.setFitInsetsTypes(0);
        lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setTitle("Orbit");
        live=this;
        IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_USER_UNLOCKED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver,filter);
        registered=true;
        displays=getSystemService(DisplayManager.class);
        Display current=displays.getDisplay(Display.DEFAULT_DISPLAY);
        if(current!=null)state=current.getState();
        displays.registerDisplayListener(screen,handler);
        sync();
        if(!visible()&&getSystemService(PowerManager.class).isInteractive())wake();
        return START_STICKY;
    }
    Context createWindowContextForOverlay(){
        android.view.Display display=getSystemService(android.hardware.display.DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        return createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
    }
    void hide(){
        if(view!=null&&view.getParent()!=null)try{wm.removeViewImmediate(view);}catch(IllegalArgumentException ignored){}
    }
    void render(){
        if(view==null||stopping)return;
        if(!Settings.canDrawOverlays(this)){stopSelf();return;}
        if(!visible()){hide();return;}
        view.theme(prefs.getBoolean("eyes",true)?Scenes.choice(prefs):Capsule.EYES);
        int idle=prefs.getBoolean("eyes",true)?view.chosen:Capsule.BATTERY;
        int next=event>=0?event:view.playing?Capsule.MUSIC:idle;
        view.canResume=player&&!view.playing;
        if(view.mode!=next){view.expand(false,false);view.mode=next;}
        if(event<0&&!view.playing&&prefs.getBoolean("quiet",false)){hide();return;}
        boolean titled=next==Capsule.MUSIC&&spotify.available()&&prefs.getBoolean("spotify",true)&&(!spotify.paused||!view.playing);
        view.track(titled?spotify.title:"",titled?spotify.artist:"");
        view.describe();resize();
        if(view.getParent()==null){
            try{wm.addView(view,lp);}
            catch(RuntimeException e){Toast.makeText(this,"Couldn’t show the island. Check the display over other apps permission.",Toast.LENGTH_LONG).show();stopSelf();}
        }
    }
    void position(){
        WindowMetrics metrics=wm.getCurrentWindowMetrics();
        float d=view.density;
        view.wide=Math.min(338,metrics.getBounds().width()/d-24);
        view.small=Math.min(view.wide,prefs.getInt("width",132));
        int safe=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout()).top;
        lp.y=prefs.getInt("top",-1)<0?safe+Math.round(d*4):Math.round(d*prefs.getInt("top",0));
        view.cutout=lp.y<safe;
    }
    @Override public void resize(){
        if(stopping)return;
        lp.width=Math.round(view.density*view.w());lp.height=Math.round(view.density*view.h());
        if(view.getParent()!=null)try{wm.updateViewLayout(view,lp);}catch(IllegalArgumentException|SecurityException e){stopSelf();}
    }
    @Override public void touched(){
        handler.removeCallbacks(collapse);
        if(event>=0&&!view.open){handler.removeCallbacks(reset);handler.postDelayed(reset,250);}
        else if(view.open)handler.postDelayed(collapse,9500);
    }
    @Override public void key(int which){
        if(!player||!visible()||!prefs.getBoolean("music",true))return;
        int code=which==1?KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                which==3?KeyEvent.KEYCODE_MEDIA_NEXT:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        try{
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
        }catch(SecurityException ex){
            Toast.makeText(this,"Your player doesn’t support this control.",Toast.LENGTH_SHORT).show();
        }
        handler.removeCallbacks(refresh);
        handler.postDelayed(refresh,550);
    }
    void disconnect(){
        spotify.unsubscribe(metadata);
        if(listening)audio.unregisterAudioPlaybackCallback(callback);
        listening=false;
        handler.removeCallbacks(refresh);handler.removeCallbacks(forget);
        player=false;
        if(view!=null)view.playing=false;
    }
    void sync(){
        if(stopping||view==null)return;
        position();
        view.eyeOptions(prefs.getBoolean("tilt",true),prefs.getBoolean("night",true));
        if(!prefs.getBoolean("music",true)){disconnect();render();return;}
        if(!listening){
            try{audio.registerAudioPlaybackCallback(callback,handler);listening=true;}
            catch(SecurityException ignored){disconnect();render();return;}
        }
        spotify.policy(prefs.getBoolean("online",false)&&prefs.getBoolean("spotify",true));
        if(prefs.getBoolean("spotify",true))spotify.subscribe(this,metadata);
        else spotify.unsubscribe(metadata);
        playback();
    }
    void playback(){
        if(stopping||!listening)return;
        boolean active=audio.isMusicActive();
        if(active){
            handler.removeCallbacks(forget);
            player=true;
        }else if(view.playing){
            handler.removeCallbacks(forget);
            handler.postDelayed(forget,60000);
        }
        view.playing=active;
        render();
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(view!=null)sync();}
    @Override public void onDestroy(){
        stopping=true;if(live==this)live=null;
        handler.removeCallbacksAndMessages(null);
        if(registered)unregisterReceiver(receiver);
        if(displays!=null)displays.unregisterDisplayListener(screen);
        if(view!=null)view.expand(false,false);
        hide();disconnect();
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}
