package pl.paklo.orbit;

import android.content.*;
import android.provider.Settings;

/** Restore a previously enabled overlay only after Android unlocks the user's storage. */
public final class Restore extends BroadcastReceiver {
    static final String ENABLED="islandEnabled", BOOT="restoreOnBoot";
    static final String RESUME="pl.paklo.orbit.RESUME";

    static boolean wanted(Context c){
        SharedPreferences p=c.getSharedPreferences("orbit",0);
        return p.getBoolean(ENABLED,false)&&p.getBoolean(BOOT,true)&&Settings.canDrawOverlays(c);
    }

    @Override public void onReceive(Context c,Intent intent){
        if(intent==null||!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())||!wanted(c))return;
        try{
            c.startForegroundService(new Intent(c,Island.class).setAction(RESUME));
        }catch(IllegalStateException|SecurityException denied){
            // Respect system restrictions. The user can start Orbit normally later.
        }
    }
}
