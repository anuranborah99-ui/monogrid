package app.monogrid;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Keeps the sound alive while another app is in front, with a notification that can end it. Runs only when switched on in Connections. */
public final class Background extends Service {
    static final String FLAG = "background";
    private static final String STOP = "stop", CHANNEL = "playing";

    /** What ends the sound: the open activity. */
    static volatile Runnable stop;

    /** Started and shown. Stopping it any earlier would count as a crash. */
    static boolean up;
    private static boolean wanted;

    static boolean begin(Context c) {
        wanted = true;
        try { return c.startForegroundService(new Intent(c, Background.class)) != null; } catch (RuntimeException e) { return false; } // the phone does not allow it now
    }

    static void end(Context c) { wanted = false; if (up) c.stopService(new Intent(c, Background.class)); }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Runnable s = stop;
        if (i != null && STOP.equals(i.getAction())) { if (s != null) s.run(); stopSelf(); return START_NOT_STICKY; }
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel(CHANNEL, "Sound in the background", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent quiet = PendingIntent.getService(this, 1, new Intent(this, Background.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL).setSmallIcon(getResources().getIdentifier("icon_mono", "drawable", getPackageName())).setContentTitle("Monogrid is sounding").setContentText("Tap to go back to your song")
                .setContentIntent(open).setOngoing(true).setCategory(Notification.CATEGORY_TRANSPORT).addAction(new Notification.Action.Builder(null, "Stop", quiet).build()).build();
        try { startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); up = true; } catch (RuntimeException e) { if (s != null) s.run(); stopSelf(); }
        if (s == null || !wanted) stopSelf(); // the app itself is gone, or in front again
        return START_NOT_STICKY;
    }

    /** Swiped away from the list of recent apps. */
    @Override public void onTaskRemoved(Intent i) { Runnable s = stop; if (s != null) s.run(); stopSelf(); }

    @Override public void onDestroy() { up = false; super.onDestroy(); }

    @Override public IBinder onBind(Intent i) { return null; }
}
