package app.monogrid;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity implements StudioView.Host {
    private static final int MICROPHONE = 1, NOTICE = 2, FILE = 10;
    private Session session;
    private AudioOut audio;
    private StudioView view;
    private AudioManager manager;
    private AudioFocusRequest focus;
    private Object backCallback;
    private Runnable afterPermission;
    private MidiLink midi;

    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { setPlaying(false); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Feedback.watch(this);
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
        midi = new MidiLink(this, view, audio);
        view.midi = midi;
        Background.stop = quiet;
        if (state == null) receive(getIntent());
    }

    /** Ends the sound once the app is out of sight. */
    private final Runnable quiet = new Runnable() { @Override public void run() { if (!visible) rest(); } };
    private boolean visible, listening;

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); receive(i); }

    /** A file another app hands over. */
    @SuppressWarnings("deprecation")
    private void receive(Intent i) {
        if (i == null || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return; // seen already
        Uri u = null;
        final List<Uri> all = new ArrayList<>();
        try {
            if (Intent.ACTION_VIEW.equals(i.getAction())) u = i.getData();
            else if (Intent.ACTION_SEND.equals(i.getAction())) { Object o = i.getExtras() == null ? null : i.getExtras().get(Intent.EXTRA_STREAM); if (o instanceof Uri) u = (Uri) o; }
            else if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) { List<?> l = i.getExtras() == null ? null : (List<?>) i.getExtras().get(Intent.EXTRA_STREAM); if (l != null) for (Object o : l) if (o instanceof Uri) all.add((Uri) o); }
            else return;
        } catch (RuntimeException e) { /* The other app packed something unknown. */ }
        final Uri from = u;
        if (!all.isEmpty()) { session.main.post(new Runnable() { @Override public void run() { Imports.open(view, all, null); } }); return; }
        final String type = i.getType();
        session.main.post(new Runnable() { @Override public void run() { Imports.open(view, from, type != null ? type : from == null ? null : getContentResolver().getType(from)); } });
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        view.away = false;
        session.main.removeCallbacks(watch);
        midi.sleep(false);
        Background.end(this);
        if (listening) return;
        listening = true;
        IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(unplugged, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplugged, f);
        audio.setForeground(true);
    }

    @Override protected void onStop() {
        visible = false;
        view.leave();
        session.save();
        boolean on = session.flag(Background.FLAG, false) && !isFinishing() && !isChangingConfigurations() && (session.engine.isPlaying() || midi.connected());
        if (!on || !Background.begin(this)) rest();
        else session.main.postDelayed(watch, 2000);
        super.onStop();
    }

    /** Ends the notification in the background when there is nothing left to hear. */
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (visible || !listening) return;
            if (session.engine.isPlaying() || midi.connected()) { session.main.postDelayed(this, 2000); return; }
            rest();
            Background.end(MainActivity.this);
        }
    };

    /** Silence, until the app is opened again. */
    private void rest() {
        setPlaying(false);
        midi.sleep(true);
        audio.setForeground(false);
        if (listening) unregisterReceiver(unplugged);
        listening = false;
    }

    @Override protected void onDestroy() {
        visible = false;
        rest();
        if (Background.stop == quiet) { Background.stop = null; Background.end(this); }
        audio.quit();
        session.engine.pool.quit();
        midi.close();
        session.listener = null;
        super.onDestroy();
    }

    // ---- StudioView.Host ----

    @Override public void setPlaying(boolean on) {
        if (on) {
            if (!visible && !listening) return; // out of sight and silent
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
        Intent i = new Intent(many ? Intent.ACTION_SEND_MULTIPLE : Intent.ACTION_SEND).setType(session.exportedSong ? "application/octet-stream" : "audio/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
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
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MICROPHONE);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code != MICROPHONE) return;
        Runnable then = afterPermission;
        afterPermission = null;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) { if (then != null) then.run(); }
        else view.say("This needs the microphone. You can allow it in the phone's app settings.");
    }

    @Override public void allowNotice() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTICE);
        }
    }

    @Override public void browse(String page) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page))); } catch (ActivityNotFoundException e) { view.say("This phone has no browser to open the page with"); }
    }

    @Override public void copy(String text) { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Monogrid", text)); }

    @Override public void pick(int what) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(what == StudioView.PICK_SOUND ? "audio/*" : "*/*");
        if (what == StudioView.PICK_FILES) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(i, FILE + what); } catch (ActivityNotFoundException e) { view.say("This phone has no app to choose files with"); }
    }

    @Override protected void onActivityResult(int code, int result, Intent i) {
        if (result != RESULT_OK || i == null || code < FILE) return;
        List<Uri> all = new ArrayList<>();
        ClipData many = i.getClipData();
        for (int k = 0; many != null && k < many.getItemCount(); k++) all.add(many.getItemAt(k).getUri());
        if (all.isEmpty() && i.getData() != null) all.add(i.getData());
        if (all.isEmpty()) return;
        String type = all.get(0) == null ? null : getContentResolver().getType(all.get(0));
        Imports.open(view, all, code == FILE + StudioView.PICK_SOUND && type == null ? "audio/*" : type);
    }

    /** The back gesture closes an open sheet first. */
    @Override public void sheetOpen(boolean open) {
        if (Build.VERSION.SDK_INT < 33) return;
        OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (open && backCallback == null) {
            OnBackInvokedCallback c = new OnBackInvokedCallback() { @Override public void onBackInvoked() { view.back(); } };
            d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, c);
            backCallback = c;
        } else if (!open && backCallback != null) {
            d.unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { if (!view.back()) super.onBackPressed(); }
}
