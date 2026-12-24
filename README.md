# Orbit Graphite

A tiny floating island for Android. Control your music, check your battery, or just watch a pixel cat dance to your Spotify playlist.

![A pixel cat explores a rooftop at night](docs/cat.gif)

**1.5.2** · Android 12+ · English interface · Java

## Try it

1. Download the signed APK from [Releases](https://github.com/MrP4k0/Orbit/releases). If you already have the signed 1.5.1 build, install the update over it.
2. Open Orbit and tap **Turn on island**. Allow **Display over other apps** for Orbit if you want to use it outside the preview. Keep Play Protect on. If Android blocks the install, stop there.
3. Pick an **Island theme**. Tap the island to expand it. If the camera or the status bar gets in the way, set **Top offset** to **AUTO**.

The island hides on the lock screen and in landscape. It comes back when you unlock in portrait. **Start after reboot** restores it after the first unlock if it was on before the restart. Android background restrictions can prevent this. Turning Orbit off manually keeps it off.

## Pick a little distraction

| Theme | What happens |
| --- | --- |
| Cat | A tiny rooftop explorer. Tap for a jump, wait for a nap, play a song for a dance. |
| Eyes | Tilt the phone to look around. The eyes get sleepy from 10 PM to 7 AM. |
| Monitor | Check device-wide transfer rates, estimated RAM use and battery temperature. A dash means no reading yet. |
| Valley | Watch the sky shift from morning to night with your local clock. Tap for a shooting star. |
| Core | Tap the spinning cube to send out a pulse. |
| Space | Tap the rocket or plug in your charger for a speed boost. |

Music takes over while you listen. Pause it and your theme returns, with a resume button for the first minute. Picking a theme switches off **Hide when idle**. A brief charging animation can take priority.

## Spotify

In Orbit, turn on **Playback controls** and **Track title and artists**. If your Spotify version offers **Device Broadcast Status**, enable it under **Settings and privacy → Playback**. This also lets other apps on your phone receive track information. Play a song on the phone and skip to the next track.

Orbit uses [Spotify’s local Android broadcasts](https://developer.spotify.com/personal/documentation/android/tutorials/android-media-notifications). The progress bar needs both the playback position and track length. Orbit estimates time between updates at normal speed, so delayed broadcasts or buffering can cause drift. Without broadcasts, standard media controls can still work. Song titles and artist names appear as supplied by the player.

## Privacy

Orbit uses an overlay and a foreground service. It doesn't read notifications, record audio or use the camera. It keeps track info in memory and saves your settings locally. The eyes use the accelerometer if you enable tilt.

**Full artist list** is off by default. It's the only feature that connects to the internet. It checks the public track page on open.spotify.com for extra artist credits, exposing the track ID and your IP address to Spotify. If the lookup fails, Orbit keeps the names from the player.

## Build your own

Use Linux with JDK 17 or 21, Python 3, Android SDK Platform 35 and Build Tools 35.0.0. Choose a password of at least six characters for your local signing key.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
read -rs -p "Signing key password " ORBIT_PASS
export ORBIT_PASS
bash build.sh
unset ORBIT_PASS
```

The script generates a local signing key at `out/orbit.jks` on the first run and writes the signed APK to `out/Orbit.apk`. Back up your key and password privately for future updates. The release key is excluded from this repository. A build signed with your own key cannot update the release build in place. Uninstalling the old build clears its settings.
