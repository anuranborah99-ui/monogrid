package app.monogrid;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Arrays;

/** Sound files that need the phone's own decoders and encoders: MP3, M4A, FLAC, OGG and whatever else it knows. */
final class AudioFile {
    private static final long WAIT = 10000;

    private AudioFile() {}

    /** Reads up to a minute of any sound file. Not on the screen thread. */
    static Samples.Take read(Context c, Uri uri) throws IOException {
        try (InputStream raw = c.getContentResolver().openInputStream(uri)) {
            if (raw == null) throw new IOException("no stream");
            BufferedInputStream in = new BufferedInputStream(raw, 1 << 16);
            in.mark(16);
            byte[] h = new byte[12];
            int n = 0;
            while (n < 12) { int k = in.read(h, n, 12 - n); if (k < 0) break; n += k; }
            in.reset();
            if (n == 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F' && h[8] == 'W') try { return Wav.read(in); } catch (IOException e) { /* A rare kind of WAV: the phone may know it. */ }
        }
        MediaExtractor x = new MediaExtractor();
        try { x.setDataSource(c, uri, null); } catch (IOException | RuntimeException e) { x.release(); throw new IOException("cannot decode", e); }
        return decode(x);
    }

    /** Reads a file of our own with the phone's decoders. */
    static Samples.Take decode(File f) throws IOException {
        MediaExtractor x = new MediaExtractor();
        try { x.setDataSource(f.getPath()); } catch (IOException | RuntimeException e) { x.release(); throw new IOException("cannot decode", e); }
        return decode(x);
    }

    private static Samples.Take decode(MediaExtractor x) throws IOException {
        MediaCodec codec = null;
        try {
            MediaFormat f = null;
            for (int i = 0; i < x.getTrackCount() && f == null; i++) {
                String mime = x.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { f = x.getTrackFormat(i); x.selectTrack(i); }
            }
            if (f == null) throw new IOException("no sound inside");
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            return drain(x, codec, f);
        } catch (RuntimeException e) { // codecs report broken files this way
            throw new IOException("cannot decode", e);
        } finally {
            if (codec != null) codec.release();
            x.release();
        }
    }

    private static Samples.Take drain(MediaExtractor x, MediaCodec codec, MediaFormat f) throws IOException {
        int rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT), n = 0, idle = 0;
        boolean floats = false, fed = false;
        float[] l = new float[1 << 16], r = channels > 1 ? new float[1 << 16] : null;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        while (true) {
            if (!fed) {
                int i = codec.dequeueInputBuffer(WAIT);
                if (i >= 0) {
                    int size = x.readSampleData(codec.getInputBuffer(i), 0);
                    fed = size < 0;
                    codec.queueInputBuffer(i, 0, Math.max(0, size), fed ? 0 : x.getSampleTime(), fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!fed) x.advance();
                }
            }
            int o = codec.dequeueOutputBuffer(info, WAIT);
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat now = codec.getOutputFormat();
                rate = now.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                channels = now.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                floats = now.containsKey(MediaFormat.KEY_PCM_ENCODING) && now.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                if (channels < 1 || channels > 32 || rate < 4000 || rate > 768000) throw new IOException("strange format");
                if (channels > 1 && r == null) r = Arrays.copyOf(l, l.length);
            } else if (o >= 0) {
                idle = 0;
                ByteBuffer b = codec.getOutputBuffer(o).order(ByteOrder.nativeOrder());
                b.position(info.offset).limit(info.offset + info.size);
                int frames = info.size / (floats ? 4 : 2) / channels;
                while (n + frames > l.length) { l = Arrays.copyOf(l, l.length * 2); if (r != null) r = Arrays.copyOf(r, r.length * 2); }
                FloatBuffer a = floats ? b.asFloatBuffer() : null;
                ShortBuffer s = floats ? null : b.asShortBuffer();
                for (int i = 0; i < frames; i++) {
                    l[n + i] = floats ? a.get(i * channels) : s.get(i * channels) / 32768f;
                    if (r != null && channels > 1) r[n + i] = floats ? a.get(i * channels + 1) : s.get(i * channels + 1) / 32768f;
                }
                n += frames;
                codec.releaseOutputBuffer(o, false);
                if (n >= rate * (long) Samples.MOST || (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            } else if (++idle > 500) throw new IOException("the decoder is stuck");
        }
        n = (int) Math.min(n, rate * (long) Samples.MOST);
        if (n < 64) throw new IOException("no sound inside");
        l = Samples.resample(Arrays.copyOf(l, n), rate);
        r = r == null || channels < 2 ? null : Samples.resample(Arrays.copyOf(r, n), rate);
        return new Samples.Take("Recording", l, r);
    }

    /** Writes stereo sound as AAC in an MP4 file, the format every phone and messenger plays. */
    static final class Encoder implements Wav.Sink {
        private final MediaCodec codec;
        private final MediaMuxer muxer;
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        private int track = -1;
        private long frames;

        Encoder(File to) throws IOException {
            MediaFormat f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Synth.SR, 2);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            f.setInteger(MediaFormat.KEY_BIT_RATE, 256000);
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1 << 15);
            MediaCodec c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            MediaMuxer m = null;
            try {
                c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                m = new MediaMuxer(to.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                c.start();
            } catch (RuntimeException e) { c.release(); if (m != null) m.release(); throw new IOException("no encoder", e); }
            codec = c;
            muxer = m;
        }

        @Override public void write(float[] x, int n) throws IOException {
            try {
                for (int at = 0; at < n; ) {
                    int i = codec.dequeueInputBuffer(WAIT);
                    if (i >= 0) {
                        ByteBuffer b = codec.getInputBuffer(i);
                        b.clear();
                        ShortBuffer s = b.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int m = Math.min(n - at, s.remaining() / 2);
                        for (int k = 0; k < m * 2; k++) s.put((short) Math.round(Math.max(-1, Math.min(1, x[at * 2 + k])) * 32767));
                        codec.queueInputBuffer(i, 0, m * 4, time(), 0);
                        frames += m;
                        at += m;
                    }
                    drain(false);
                }
            } catch (RuntimeException e) { throw new IOException("encoder", e); }
        }

        private long time() { return frames * 1000000 / Synth.SR; }

        void finish() throws IOException {
            try {
                int i = -1;
                for (int tries = 0; i < 0; tries++) { i = codec.dequeueInputBuffer(WAIT); drain(false); if (tries > 500) throw new IOException("the encoder is stuck"); }
                codec.queueInputBuffer(i, 0, 0, time(), MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                drain(true);
                muxer.stop();
            } catch (RuntimeException e) { throw new IOException("encoder", e); }
        }

        private void drain(boolean end) throws IOException {
            for (int idle = 0; ; ) {
                int o = codec.dequeueOutputBuffer(info, end ? WAIT : 0);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = muxer.addTrack(codec.getOutputFormat()); muxer.start(); continue; }
                if (o < 0) { if (!end) return; if (++idle > 500) throw new IOException("the encoder is stuck"); continue; }
                if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && track >= 0) muxer.writeSampleData(track, codec.getOutputBuffer(o), info);
                codec.releaseOutputBuffer(o, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
            }
        }

        void close() {
            codec.release();
            try { muxer.release(); } catch (RuntimeException ignored) { }
        }
    }
}
