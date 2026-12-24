package pl.paklo.orbit;

import android.content.*;
import android.os.*;
import java.util.ArrayList;

/** Only accepts small text fields for display. No external actions or links. */
final class NowPlaying extends BroadcastReceiver {
    static final String META="com.spotify.music.metadatachanged";
    static final String STATE="com.spotify.music.playbackstatechanged";
    static final NowPlaying instance=new NowPlaying();
    interface Observer { void changed(); }
    private final ArrayList<Observer> observers=new ArrayList<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private Context app;
    String title="",artist="";
    long metaTime,stateTime,expires;
    boolean paused;
    String trackId="",localArtist="",requested="";
    boolean online;
    volatile int generation;
    static final java.util.concurrent.ExecutorService LOOKUPS=java.util.concurrent.Executors.newSingleThreadExecutor();
    void policy(boolean allowed){
        if(online==allowed)return;
        online=allowed;requested="";generation++;artist=localArtist;
        if(allowed)lookup();
        notifyViews();
    }
    void lookup(){
        if(!online||app==null||!available())return;
        String key=Credits.id(trackId);
        if(key.isEmpty()||requested.equals(key))return;
        requested=key;
        int token=++generation;
        LOOKUPS.execute(()->{
            if(token!=generation)return;
            String result=Credits.fetch(key);
            ui.post(()->{
                if(online&&token==generation&&key.equals(Credits.id(trackId))&&available()
                    &&!result.isEmpty()&&!result.equals(artist)){
                    artist=result;notifyViews();
                }
            });
        });
    }
    long duration,anchor,position=-1;
    // Use elapsed time between position events, even through screen sleep.
    long positionMs(){
        if(position<0||duration<=0||position>duration+1500)return -1;
        return Math.min(duration,position+(paused?0:Math.max(0,SystemClock.elapsedRealtime()-anchor)));
    }
    void expireAfter(long ms){
        expires=SystemClock.elapsedRealtime()+ms;
        ui.removeCallbacks(timeout);ui.postDelayed(timeout,ms);
    }
    static long number(Bundle b,String key){
        Object o=b.get(key);return o instanceof Number?((Number)o).longValue():-1;
    }
    final Runnable timeout=()->{clear();notifyViews();};

    void subscribe(Context c,Observer observer){
        if(observers.contains(observer))return;
        observers.add(observer);
        if(app!=null)return;
        Context a=c.getApplicationContext();
        IntentFilter filter=new IntentFilter(META);filter.addAction(STATE);
        // Android 13+ requires EXPORTED for Spotify's cross-app broadcasts.
        try{
            if(Build.VERSION.SDK_INT>=33)a.registerReceiver(this,filter,Context.RECEIVER_EXPORTED);
            else a.registerReceiver(this,filter);
            app=a;
        }catch(SecurityException ignored){}
    }
    void unsubscribe(Observer observer){
        observers.remove(observer);
        if(!observers.isEmpty())return;
        if(app!=null)app.unregisterReceiver(this);
        app=null;clear();
    }
    void clear(){
        ui.removeCallbacks(timeout);title=artist="";metaTime=stateTime=expires=0;paused=false;duration=anchor=0;position=-1;trackId=localArtist=requested="";generation++;
    }
    void notifyViews(){
        for(Observer observer:new ArrayList<>(observers))observer.changed();
    }
    static String clean(String s){
        if(s==null)return "";
        String text=s.substring(0,Math.min(s.length(),240));
        if(!text.isEmpty()&&Character.isHighSurrogate(text.charAt(text.length()-1)))text=text.substring(0,text.length()-1);
        return text.replaceAll("[\\p{Cntrl}\\u2028-\\u202E\\u2066-\\u2069]"," ").trim();
    }
    boolean available(){
        return !title.isEmpty()&&SystemClock.elapsedRealtime()<expires;
    }
    boolean update(Intent intent,boolean sticky){
        return updateAt(intent,sticky,System.currentTimeMillis());
    }
    boolean updateAt(Intent intent,boolean sticky,long now){
        if(intent==null)return false;
        String action=intent.getAction();
        if(!META.equals(action)&&!STATE.equals(action))return false;
        Bundle b=intent.getExtras();if(b==null)return false;

        Object stamp=b.get("timeSent");
        long sent=stamp instanceof Number?((Number)stamp).longValue():0;
        if(sent<=0){if(sticky)return false;sent=now;}
        if(sent>now+30000||sent<now-7200000)return false;
        long age=Math.max(0,now-sent);
        long mono=SystemClock.elapsedRealtime();
        long reported=number(b,"playbackPosition");
        if(reported>86400000L)reported=-1;
        if(META.equals(action)){
            if(sent<metaTime)return false;
            String name=clean(b.getString("track")),by=Credits.local(b),id=clean(b.getString("id"));
            long len=number(b,"length");
            // Spotify documents seconds, but Android versions also publish milliseconds.
            long total=len<=0||len>86400000L?0:len>14400?len:len*1000L;
            boolean different=!name.equals(title)||!by.equals(localArtist)||(!id.isEmpty()&&!id.equals(trackId));
            boolean recentState=stateTime>0&&((stateTime>=sent&&title.isEmpty())||
                (Math.abs(sent-stateTime)<=1200&&position>=0&&position<2200&&!paused));
            if(sticky&&age>Math.max(1200000L,total+30000L)&&!recentState)return false;
            if(different&&!recentState){
                position=-1;anchor=0;paused=false;
            }
            if(different||!trackId.equals(id)){requested="";artist=by;generation++;}
            metaTime=sent;title=name;localArtist=by;trackId=id;duration=total;
            if(reported>=0&&sent>=stateTime){
                position=reported;anchor=mono-age;
                if(b.get("playing") instanceof Boolean)paused=!b.getBoolean("playing");
                stateTime=sent;
            }
        }else{
            if(sent<stateTime||sent+1200<metaTime||!(b.get("playing") instanceof Boolean))return false;
            if(sent<metaTime&&reported>2200)return false;
            String id=clean(b.getString("id"));
            if(!id.isEmpty()&&!trackId.isEmpty()&&!id.equals(trackId)){
                if(sent<metaTime)return false;
                title=artist=localArtist=requested="";trackId=id;generation++;duration=0;position=-1;
            }
            long prev=positionMs();
            boolean stopped=!b.getBoolean("playing");
            if(reported>=0){
                position=reported;anchor=mono-age;
            }else if(stopped!=paused&&prev>=0){
                position=stopped?Math.max(0,prev-age):prev;anchor=mono-age;
            }
            paused=stopped;stateTime=sent;
        }
        long current=positionMs();
        long left=paused?7200000L:duration<=0?1200000L:
                Math.max(1000L,duration-(current>=0?current:age)+30000L);
        expireAfter(left);
        return true;
    }
    @Override public void onReceive(Context context,Intent intent){
        boolean changed;
        try{changed=update(intent,isInitialStickyBroadcast());}
        catch(RuntimeException invalid){return;}
        if(changed){notifyViews();lookup();}
    }
}
