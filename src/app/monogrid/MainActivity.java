package app.monogrid;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

public final class MainActivity extends Activity implements StudioView.Host {
    private Session session;
    private AudioOut audio;
    private StudioView view;
    private AudioManager manager;
    private AudioFocusRequest focus;
    private Object backCallback;
    private Runnable afterPermission;
    private MidiKeys keys;

    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { setPlaying(false); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        session = new Session(this);
        session.engine.pool = new Pool(2, new Pool.Setup() {
            @Override public void ready() {
                try { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO); } catch (RuntimeException ignored) { }
            }
        });
        manager = getSystemService(AudioManager.class);
        int burst = 192;
        String s = manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER);
        if (s != null) try { burst = Integer.parseInt(s); } catch (NumberFormatException ignored) { }
        audio = new AudioOut(session.engine, burst);
        audio.start();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() {
                    @Override public void onAudioFocusChange(int change) {
                        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) setPlaying(false);
                    }
                }, session.main).build();
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        view = new StudioView(this, session, this);
        setContentView(view);
        keys = new MidiKeys(this, view);
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(unplugged, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplugged, f);
        audio.setForeground(true);
    }

    @Override protected void onStop() {
        setPlaying(false);
        audio.setForeground(false);
        unregisterReceiver(unplugged);
        session.save();
        super.onStop();
    }

    @Override protected void onDestroy() {
        audio.quit();
        session.engine.pool.quit();
        keys.close();
        session.listener = null;
        super.onDestroy();
    }

    // ---- StudioView.Host ----

    @Override public void setPlaying(boolean on) {
        if (on) {
            if (session.engine.isPlaying() || manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            session.engine.start();
            audio.wake();
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            if (session.engine.isPlaying()) session.engine.stop();
            view.recorder.on = false;
            manager.abandonAudioFocusRequest(focus);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        view.invalidate();
    }

    @Override public void wake() { audio.wake(); }

    @Override public long heardFrame() { return audio.heardFrame(); }

    @Override public void share() {
        if (session.exported.isEmpty()) return;
        boolean many = session.exported.size() > 1;
        Intent i = new Intent(many ? Intent.ACTION_SEND_MULTIPLE : Intent.ACTION_SEND).setType("audio/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (many) i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, session.exported);
        else i.putExtra(Intent.EXTRA_STREAM, session.exported.get(0));
        ClipData clip = ClipData.newRawUri(null, session.exported.get(0));
        for (int k = 1; k < session.exported.size(); k++) clip.addItem(new ClipData.Item(session.exported.get(k)));
        i.setClipData(clip);
        startActivity(Intent.createChooser(i, null));
    }

    @Override public void ask(String title, String start, final StudioView.Answer a) {
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(start);
        e.setSelectAllOnFocus(true);
        FrameLayout box = new FrameLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(e);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        String s = e.getText().toString().trim();
                        if (!s.isEmpty()) a.text(s.length() > 40 ? s.substring(0, 40) : s);
                    }
                }).setNegativeButton("Cancel", null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }

    @Override public void withMicrophone(Runnable then) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { then.run(); return; }
        afterPermission = then;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        Runnable then = afterPermission;
        afterPermission = null;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) { if (then != null) then.run(); }
        else view.say("Humming needs the microphone. You can allow it in the phone's app settings.");
    }

    /** The back gesture closes an open sheet first. */
    @Override public void sheetOpen(boolean open) {
        if (Build.VERSION.SDK_INT < 33) return;
        OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (open && backCallback == null) {
            OnBackInvokedCallback c = new OnBackInvokedCallback() { @Override public void onBackInvoked() { view.closeSheet(); } };
            d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, c);
            backCallback = c;
        } else if (!open && backCallback != null) {
            d.unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (!view.closeSheet()) super.onBackPressed(); }
}
