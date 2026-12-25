package app.monogrid;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/** Where sound from outside comes in: the phone's microphone, or something made up in tests. */
abstract class Mic {
    /** Used instead of the phone's microphone when set. */
    static Mic instead;

    abstract boolean open();

    /** Waits for up to n samples, 48000 a second, and returns how many came. Below 1 the microphone is gone. */
    abstract int read(float[] into, int n);

    abstract void close();

    static Mic find(Context c) { return instead != null ? instead : new Phone(c.getApplicationContext()); }

    /** The phone's microphone, as untouched as the phone allows. */
    private static final class Phone extends Mic {
        private static final int SR = Synth.SR;
        private final Context context;
        private AudioRecord r;

        Phone(Context c) { context = c; }

        @Override boolean open() {
            AudioManager m = context.getSystemService(AudioManager.class);
            boolean raw = "true".equals(m.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED));
            for (int i = raw ? 0 : 1; i < 3; i++) {
                int from = i == 0 ? MediaRecorder.AudioSource.UNPROCESSED : i == 1 ? MediaRecorder.AudioSource.VOICE_RECOGNITION : MediaRecorder.AudioSource.MIC;
                try {
                    int min = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT);
                    r = new AudioRecord(from, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, Math.max(min, SR / 5 * 4));
                    if (r.getState() == AudioRecord.STATE_INITIALIZED) {
                        r.startRecording();
                        if (r.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) return true;
                    }
                } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
                    // This source is not to be had. Try the next one.
                }
                close();
            }
            return false;
        }

        @Override int read(float[] into, int n) { return r.read(into, 0, n, AudioRecord.READ_BLOCKING); }

        @Override void close() {
            if (r == null) return;
            try { r.stop(); } catch (IllegalStateException ignored) { }
            r.release();
            r = null;
        }
    }
}
