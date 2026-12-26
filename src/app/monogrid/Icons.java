package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.HashMap;
import java.util.Map;

/**
 * Line pictures for every sound and control, on a 24 by 24 grid. Besides M, L, Q, C and Z the strings know
 * O (oval: centre, radii) and R (rounded box: left, top, right, bottom, radius). What follows '|' is filled softly.
 */
final class Icons {
    private static final Map<String, String> ART = new HashMap<>();
    static {
        String[] a = {
            // sounds
            "KICK", "O 12 11 9 9 O 12 11 4 4 M 6 18 L 4 22 M 18 18 L 20 22|O 12 11 9 9",
            "SNARE", "O 12 11 8.5 3 M 3.5 11 L 3.5 17 C 3.5 21 20.5 21 20.5 17 L 20.5 11 M 3 2.5 L 10 9.5 M 21 2.5 L 14 9.5|M 3.5 11 L 3.5 17 C 3.5 21 20.5 21 20.5 17 L 20.5 11 Z",
            "CLAP", "M 18 11 L 18 6 Q 18 4 16 4 Q 14 4 14 6 M 14 10 L 14 4 Q 14 2 12 2 Q 10 2 10 4 L 10 6 M 10 10.5 L 10 6 Q 10 4 8 4 Q 6 4 6 6 L 6 14 M 18 8 Q 18 6 20 6 Q 22 6 22 8 L 22 14 C 22 18.5 18.5 22 14 22 L 12 22 C 9.2 22 7.5 21.1 6 19.6 L 2.4 16 C 1 14.5 3.5 11.5 5.2 13.2 L 7 15|M 6 12 L 22 12 C 22 18.5 18.5 22 14 22 L 12 22 C 9 22 7 20.5 6 19.6 Z",
            "HAT", "M 2.5 10 Q 12 5 21.5 10 Z M 2.5 12.5 L 21.5 12.5 Q 12 17.5 2.5 12.5 Z M 12 3 L 12 7 M 12 15.5 L 12 21.5 M 8 21.5 L 16 21.5|M 2.5 10 Q 12 5 21.5 10 Z M 2.5 12.5 L 21.5 12.5 Q 12 17.5 2.5 12.5 Z",
            "OPEN HAT", "M 2.5 8 Q 12 2 21.5 8 Z M 2.5 14.5 L 21.5 14.5 Q 12 20 2.5 14.5 Z M 12 1.5 L 12 4.5 M 12 8.5 L 12 14 M 12 18 L 12 22 M 8 22 L 16 22 M 2.5 11.2 L 5.5 11.2 M 21.5 11.2 L 18.5 11.2|M 2.5 8 Q 12 2 21.5 8 Z M 2.5 14.5 L 21.5 14.5 Q 12 20 2.5 14.5 Z",
            "RIDE", "M 2.5 12.5 Q 9 3 21.5 4.5 Q 16 14.5 2.5 12.5 Z M 12 10 L 12 21.5 M 12 17 L 7.5 21.5 M 12 17 L 16.5 21.5|M 2.5 12.5 Q 9 3 21.5 4.5 Q 16 14.5 2.5 12.5 Z",
            "TOM", "O 12 6.5 8.5 3.2 M 3.5 6.5 L 3.5 17 C 3.5 22 20.5 22 20.5 17 L 20.5 6.5 M 3.8 11 L 8 19.5 L 12 12 L 16 19.5 L 20.2 11|M 3.5 6.5 L 3.5 17 C 3.5 22 20.5 22 20.5 17 L 20.5 6.5 Z",
            "BASS", "M 12.5 9 C 10 7 7.5 9.5 7.5 11.5 C 5 11.5 2 13.5 2 17 C 2 20 4 22 7 22 C 10.5 22 12.5 19 12.5 16.5 C 14.5 16.5 17 14 15 11.5 M 8 16 L 20.5 3.5 M 18.5 2 L 22 5.5|M 12.5 9 C 10 7 7.5 9.5 7.5 11.5 C 5 11.5 2 13.5 2 17 C 2 20 4 22 7 22 C 10.5 22 12.5 19 12.5 16.5 C 14.5 16.5 17 14 15 11.5 Z",
            "KEYS", "R 2.5 5 21.5 19 2.5 M 8.8 13 L 8.8 19 M 15.2 13 L 15.2 19 R 7.2 5 10.4 13 0.6 R 13.6 5 16.8 13 0.6|R 7.2 5 10.4 13 0.6 R 13.6 5 16.8 13 0.6",
            "SPEAKER", "R 5 2 19 22 3 O 12 14.5 4.5 4.5 O 12 6.2 1.4 1.4|O 12 14.5 4.5 4.5",
            "RUMBLE", "M 2 8 Q 4.5 3 7 8 Q 9.5 13 12 8 Q 14.5 3 17 8 Q 19.5 13 22 8 M 2 16 Q 4.5 11 7 16 Q 9.5 21 12 16 Q 14.5 11 17 16 Q 19.5 21 22 16|",
            "WOBBLE", "M 1.5 12 Q 5 -4 8.5 12 Q 10.5 22 12.5 12 Q 14 4 15.5 12 Q 16.8 18 18 12 Q 19 8.5 20 12 L 22.5 12|",
            "GROWL", "M 3 7 C 6 3.5 18 3.5 21 7 C 22 13 18 20.5 12 20.5 C 6 20.5 2 13 3 7 Z M 3.2 8 L 7.5 12 L 9.8 8.5 L 12 12 L 14.2 8.5 L 16.5 12 L 20.8 8 M 8 18.5 L 10 15.5 L 12 18.5 L 14 15.5 L 16 18.5|M 3 7 C 6 3.5 18 3.5 21 7 C 22 13 18 20.5 12 20.5 C 6 20.5 2 13 3 7 Z",
            "ZAP", "M 13 2 L 4 14 L 11 14 L 10 22 L 20 9.5 L 13 9.5 Z|M 13 2 L 4 14 L 11 14 L 10 22 L 20 9.5 L 13 9.5 Z",
            "BLIP", "M 12 2 Q 13 11 22 12 Q 13 13 12 22 Q 11 13 2 12 Q 11 11 12 2 Z|M 12 2 Q 13 11 22 12 Q 13 13 12 22 Q 11 13 2 12 Q 11 11 12 2 Z",
            "HISS", "M 3 8 L 14 8 Q 18 8 18 5.5 Q 18 3.5 16 3.5 Q 14.4 3.5 14.2 5 M 3 12 L 19 12 Q 22 12 22 14.5 Q 22 17 19.5 17 Q 18 17 17.5 15.5 M 3 16 L 11 16 Q 14 16 14 18.5 Q 14 20.5 12 20.5 Q 10.8 20.5 10.4 19.3|",
            "STEAM", "M 6.5 3 Q 3 7.5 6.5 12 Q 10 16.5 6.5 21 M 12 3 Q 8.5 7.5 12 12 Q 15.5 16.5 12 21 M 17.5 3 Q 14 7.5 17.5 12 Q 21 16.5 17.5 21|",
            "ANVIL", "M 2.5 6 L 21.5 6 Q 20.5 11.5 14.5 12 L 14.5 15 L 18 19.5 L 6 19.5 L 9.5 15 L 9.5 11.5 Q 4 11 2.5 6 Z|M 2.5 6 L 21.5 6 Q 20.5 11.5 14.5 12 L 14.5 15 L 18 19.5 L 6 19.5 L 9.5 15 L 9.5 11.5 Q 4 11 2.5 6 Z",
            "PIPE", "M 3 7.5 L 13 7.5 Q 17 7.5 17 11.5 L 17 20 M 3 13.5 L 11 13.5 L 11 20 M 2.5 5.5 L 2.5 15.5 M 9 20.5 L 19 20.5|M 3 7.5 L 13 7.5 Q 17 7.5 17 11.5 L 17 20 L 11 20 L 11 13.5 L 3 13.5 Z",
            "GRIND", "O 12 12 6.5 6.5 O 12 12 2.2 2.2 M 12 2 L 12 5.5 M 12 18.5 L 12 22 M 2 12 L 5.5 12 M 18.5 12 L 22 12 M 5 5 L 7.4 7.4 M 16.6 16.6 L 19 19 M 5 19 L 7.4 16.6 M 16.6 7.4 L 19 5|O 12 12 6.5 6.5",
            "SLAM", "M 13.5 2.5 L 21.5 10.5 L 17 15 L 9 7 Z M 13 11 L 3.5 20.5|M 13.5 2.5 L 21.5 10.5 L 17 15 L 9 7 Z",
            "RIM", "O 12 12 8.5 3.2 M 3.5 12 L 3.5 17 C 3.5 21 20.5 21 20.5 17 L 20.5 12 M 2 5 L 18 9.8|M 3.5 12 L 3.5 17 C 3.5 21 20.5 21 20.5 17 L 20.5 12 Z",
            "BELL", "M 6 17 L 6 11 Q 6 5 12 5 Q 18 5 18 11 L 18 17 L 20 19 L 4 19 Z M 12 2.5 L 12 5 M 10 21.5 Q 12 23 14 21.5|M 6 17 L 6 11 Q 6 5 12 5 Q 18 5 18 11 L 18 17 L 20 19 L 4 19 Z",
            // live instruments
            "BREAK", "R 2.5 5 21.5 19 3 M 7.3 5 L 7.3 19 M 12 5 L 12 19 M 16.7 5 L 16.7 19|R 7.3 5 12 19 0 R 16.7 5 21.5 19 2",
            "ACID", "M 2 9 L 9 9 Q 12 9 13 5.5 Q 14 2.5 15.5 6.5 L 20.5 20 M 2 16.5 L 5 16.5 L 5 12.5 L 9 12.5 L 9 16.5 L 12 16.5|",
            "MONO", "M 2 17 L 9.5 6 L 9.5 17 L 17 6 L 17 17 L 22 9.8|M 2 17 L 9.5 6 L 9.5 17 Z M 9.5 17 L 17 6 L 17 17 Z",
            "POLY", "M 12 2.5 L 21.5 7.5 L 12 12.5 L 2.5 7.5 Z M 2.5 12 L 12 17 L 21.5 12 M 2.5 16.5 L 12 21.5 L 21.5 16.5|M 12 2.5 L 21.5 7.5 L 12 12.5 L 2.5 7.5 Z",
            "FM", "M 6.5 4 L 17.5 4 L 22 9.5 L 12 21 L 2 9.5 Z M 2 9.5 L 22 9.5 M 8.5 9.5 L 12 21 L 15.5 9.5|M 8.5 9.5 L 12 21 L 15.5 9.5 Z",
            "ORGAN", "M 5.5 2.5 L 5.5 13 M 12 2.5 L 12 16.5 M 18.5 2.5 L 18.5 9 R 3 13 8 18 1.2 R 9.5 16.5 14.5 21.5 1.2 R 16 9 21 14 1.2|R 3 13 8 18 1.2 R 9.5 16.5 14.5 21.5 1.2 R 16 9 21 14 1.2",
            "STRING", "M 5 2.5 C 1 10 4 19 12 21 C 20 19 23 10 19 2.5 M 5 5.5 L 19 5.5 M 9 5.5 L 9 19.6 M 12 5.5 L 12 20.8 M 15 5.5 L 15 19.6|M 5 5.5 C 1.5 11 4 19 12 21 C 20 19 22.5 11 19 5.5 Z",
            "VOICE", "R 8.5 2 15.5 13.5 3.5 M 5 11 Q 5 17.5 12 17.5 Q 19 17.5 19 11 M 12 17.5 L 12 21.5 M 8 21.5 L 16 21.5|R 8.5 2 15.5 13.5 3.5",
            "DRONE", "M 7 18.5 Q 2.5 18.5 2.5 14.3 Q 2.5 10.5 6.6 10 Q 7.5 5 12.5 5 Q 17 5.3 17.6 9.8 Q 21.5 10 21.5 14.2 Q 21.5 18.5 17 18.5 Z|M 7 18.5 Q 2.5 18.5 2.5 14.3 Q 2.5 10.5 6.6 10 Q 7.5 5 12.5 5 Q 17 5.3 17.6 9.8 Q 21.5 10 21.5 14.2 Q 21.5 18.5 17 18.5 Z",
            "CHIP", "R 6 6 18 18 2 R 10 10 14 14 0.6 M 9 2.5 L 9 6 M 15 2.5 L 15 6 M 9 18 L 9 21.5 M 15 18 L 15 21.5 M 2.5 9 L 6 9 M 2.5 15 L 6 15 M 18 9 L 21.5 9 M 18 15 L 21.5 15|R 6 6 18 18 2",
            // studio
            "redo", "M 15 5 L 20 10 L 15 15 M 20 10 L 10 10 Q 4 10 4 15.5 Q 4 20 9 20 L 13 20|",
            "more", "M 12 5 L 12 5.1 M 12 12 L 12 12.1 M 12 19 L 12 19.1|",
            "mic", "R 8.5 2.5 15.5 14 3.5 M 5 11.5 Q 5 18 12 18 Q 19 18 19 11.5 M 12 18 L 12 21.5|R 8.5 2.5 15.5 14 3.5",
            "roll", "M 4 6 L 11 6 M 13 11 L 20 11 M 6 16 L 12 16 M 15 16 L 19 16 M 13 6 L 16 6|",
            "metronome", "M 8.5 3 L 15.5 3 L 19 21 L 5 21 Z M 12 16 L 18.5 6 M 6 16 L 18 16|",
            "save", "M 5 4 L 16 4 L 20 8 L 20 20 L 4 20 L 4 4 Z M 8 20 L 8 14 L 16 14 L 16 20 M 8 4 L 8 8 L 14 8|",
            "search", "O 10.5 10.5 6.5 6.5 M 15.5 15.5 L 21 21|", "copy", "R 8.5 8.5 20.5 20.5 2.5 M 5.5 15.5 L 5 15.5 Q 3.5 15.5 3.5 14 L 3.5 5 Q 3.5 3.5 5 3.5 L 14 3.5 Q 15.5 3.5 15.5 5 L 15.5 5.5|",
            "edit", "M 4 20 L 4.8 16 L 16 4.8 Q 17.5 3.4 19 4.9 Q 20.6 6.5 19.2 8 L 8 19.2 Z M 14 7 L 17 10|",
            "chat", "M 4 4.5 L 20 4.5 Q 21.5 4.5 21.5 6 L 21.5 15.5 Q 21.5 17 20 17 L 11 17 L 6 21.5 L 6 17 L 4 17 Q 2.5 17 2.5 15.5 L 2.5 6 Q 2.5 4.5 4 4.5 Z M 7.5 9 L 16.5 9 M 7.5 12.5 L 13 12.5|",
            "bug", "R 7 8 17 20.5 5 M 9 8 Q 9 4.5 12 4.5 Q 15 4.5 15 8 M 12 12 L 12 20 M 7 11.5 L 3 9.5 M 7 14.5 L 2.5 14.5 M 7.5 17.5 L 4 20 M 17 11.5 L 21 9.5 M 17 14.5 L 21.5 14.5 M 16.5 17.5 L 20 20|",
            "idea", "M 9 17 L 9 15.5 Q 5.5 13 5.5 9.2 Q 5.5 2.8 12 2.8 Q 18.5 2.8 18.5 9.2 Q 18.5 13 15 15.5 L 15 17 Z M 9.5 20.8 L 14.5 20.8|",
            "download", "M 12 3.5 L 12 15 M 7 10.5 L 12 15.5 L 17 10.5 M 4 16 L 4 20 L 20 20 L 20 16|",
            "star", "M 12 3 L 14.8 8.8 L 21 9.6 L 16.4 14 L 17.6 20.4 L 12 17.3 L 6.4 20.4 L 7.6 14 L 3 9.6 L 9.2 8.8 Z|",
            "starred", "M 12 3 L 14.8 8.8 L 21 9.6 L 16.4 14 L 17.6 20.4 L 12 17.3 L 6.4 20.4 L 7.6 14 L 3 9.6 L 9.2 8.8 Z|M 12 3 L 14.8 8.8 L 21 9.6 L 16.4 14 L 17.6 20.4 L 12 17.3 L 6.4 20.4 L 7.6 14 L 3 9.6 L 9.2 8.8 Z",
            "wave", "M 2 12 Q 4.5 3 7 12 Q 9.5 21 12 12 Q 14.5 3 17 12 Q 19.5 21 22 12|", "filter", "M 2 8 L 11 8 Q 14 8 15 5.5 Q 16 3.5 17 6.5 L 21 19|",
            "envelope", "M 2.5 20 L 7 4 L 12 12 L 17 12 L 21.5 20|", "matrix", "O 5 6 2 2 O 5 18 2 2 O 19 12 2 2 M 7 7 L 17 11.3 M 7 17 L 17 12.7|",
            "effects", "R 3 6 21 18 3 O 8.5 12 2 2 O 15.5 12 2 2|", "library", "M 5 4 L 5 20 M 9.5 4 L 9.5 20 M 13.5 4.5 L 18.5 19.5|",
            "piano", "R 3 4 21 20 2 M 9 13 L 9 20 M 15 13 L 15 20 M 7.5 4 L 7.5 13 L 10.5 13 L 10.5 4 M 13.5 4 L 13.5 13 L 16.5 13 L 16.5 4|",
            "timeline", "R 3 5 12 9 1.5 R 8 10.5 18 14.5 1.5 R 13 16 21 20 1.5|", "settings", "O 12 12 3 3 M 12 3 L 12 6 M 12 18 L 12 21 M 3 12 L 6 12 M 18 12 L 21 12 M 5.6 5.6 L 7.8 7.8 M 16.2 16.2 L 18.4 18.4 M 5.6 18.4 L 7.8 16.2 M 16.2 7.8 L 18.4 5.6|",
            "bolt", "M 13 3 L 5 13.5 L 11.5 13.5 L 11 21 L 19 10.5 L 12.5 10.5 Z|", "chords", "O 12 6.5 3 3 O 6.5 16 3 3 O 17.5 16 3 3|",
            "pads", "R 4 4 11 11 2 R 13 4 20 11 2 R 4 13 11 20 2 R 13 13 20 20 2|", "school", "M 12 5 L 22 10 L 12 15 L 2 10 Z M 6.5 12.5 L 6.5 17 Q 12 20.5 17.5 17 L 17.5 12.5|",
            "image", "O 12 12 9 9 O 12 12 5 5 O 12 12 1 1|", "lock", "R 5 11 19 21 2.5 M 8 11 L 8 8 Q 8 4 12 4 Q 16 4 16 8 L 16 11|", "up", "M 6 14.5 L 12 8.5 L 18 14.5|", "record", "O 12 12 7 7|O 12 12 7 7",
            // controls
            "play", "|", "stop", "|",
            "undo", "M 9 5 L 4 10 L 9 15 M 4 10 L 14 10 Q 20 10 20 15.5 Q 20 20 15 20 L 11 20|",
            "help", "O 12 12 9.5 9.5 M 9 9.5 Q 9 6.8 12 6.8 Q 15 6.8 15 9.3 Q 15 11 13 12 Q 12 12.5 12 14 M 12 17.2 L 12 17.3|",
            "grid", "R 3 3 10.5 10.5 2 R 13.5 3 21 10.5 2 R 3 13.5 10.5 21 2 R 13.5 13.5 21 21 2|R 3 3 10.5 10.5 2 R 13.5 13.5 21 21 2",
            "tune", "M 3 7 L 10 7 M 15 7 L 21 7 M 3 17 L 6 17 M 11 17 L 21 17 O 12.5 7 2.5 2.5 O 8.5 17 2.5 2.5|",
            "mixer", "M 5 3 L 5 11 M 5 16 L 5 21 M 12 3 L 12 6 M 12 11 L 12 21 M 19 3 L 19 13 M 19 18 L 19 21 R 3 11 7 16 1 R 10 6 14 11 1 R 17 13 21 18 1|",
            "song", "M 3 6 L 14 6 M 3 11 L 14 11 M 3 16 L 9 16 M 18 17 L 18 6 L 21.5 8.5 O 15.8 17.5 2.3 2.3|O 15.8 17.5 2.3 2.3",
            "folder", "M 3 6.5 Q 3 4.5 5 4.5 L 9 4.5 L 11.5 7 L 19 7 Q 21 7 21 9 L 21 17.5 Q 21 19.5 19 19.5 L 5 19.5 Q 3 19.5 3 17.5 Z|",
            "expand", "M 14 4 L 20 4 L 20 10 M 20 4 L 13.5 10.5 M 10 20 L 4 20 L 4 14 M 4 20 L 10.5 13.5|",
            "plus", "M 12 5 L 12 19 M 5 12 L 19 12|", "minus", "M 5 12 L 19 12|", "close", "M 6 6 L 18 18 M 18 6 L 6 18|",
            "down", "M 6 9.5 L 12 15.5 L 18 9.5|", "left", "M 14.5 6 L 8.5 12 L 14.5 18|", "right", "M 9.5 6 L 15.5 12 L 9.5 18|",
            "check", "M 5 12.5 L 10 17.5 L 19.5 7|",
            "magic", "M 10 3 Q 11 10 18 11 Q 11 12 10 19 Q 9 12 2 11 Q 9 10 10 3 Z M 18.5 15 Q 19 18 22 18.5 Q 19 19 18.5 22 Q 18 19 15 18.5 Q 18 18 18.5 15 Z|M 10 3 Q 11 10 18 11 Q 11 12 10 19 Q 9 12 2 11 Q 9 10 10 3 Z",
            "mute", "M 11 5 L 6.5 9 L 3 9 L 3 15 L 6.5 15 L 11 19 Z M 15.5 9.5 L 20.5 14.5 M 20.5 9.5 L 15.5 14.5|",
            "solo", "M 4 14 L 4 12 Q 4 4 12 4 Q 20 4 20 12 L 20 14 R 3 13.5 7.5 20 1.8 R 16.5 13.5 21 20 1.8|",
            "trash", "M 4 7 L 20 7 M 9 7 L 9 4 L 15 4 L 15 7 M 6 7 L 7 20 L 17 20 L 18 7|",
            "dice", "R 3.5 3.5 20.5 20.5 4 M 8.5 8.5 L 8.5 8.6 M 15.5 15.5 L 15.5 15.6 M 15.5 8.5 L 15.5 8.6 M 8.5 15.5 L 8.5 15.6 M 12 12 L 12 12.1|",
            "share", "M 12 3 L 12 15 M 7.5 7.5 L 12 3 L 16.5 7.5 M 5 12 L 5 20 L 19 20 L 19 12|",
            "link", "M 9 15 L 15 9 M 11 6 L 13 4 Q 16.5 1.5 20 4 Q 22.5 7.5 20 11 L 18 13 M 13 18 L 11 20 Q 7.5 22.5 4 20 Q 1.5 16.5 4 13 L 6 11|",
            "loop", "M 17 2.5 L 20.5 6 L 17 9.5 M 3.5 11 L 3.5 10 Q 3.5 6 7.5 6 L 20.5 6 M 7 21.5 L 3.5 18 L 7 14.5 M 20.5 13 L 20.5 14 Q 20.5 18 16.5 18 L 3.5 18|"};
        for (int i = 0; i < a.length; i += 2) ART.put(a[i], a[i + 1]);
        String[] same = {"808", "SPEAKER", "SUB", "SPEAKER", "STAB", "KEYS"};
        for (int i = 0; i < same.length; i += 2) ART.put(same[i], ART.get(same[i + 1]));
        ART.put("HARD KICK", ART.get("KICK"));
    }

    private static final Map<String, Path[]> CACHE = new HashMap<>();
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final Path PLAY = new Path();

    private Icons() {}

    /** Picture for a track: its first drum or its role. */
    static String track(Project.Track t) {
        switch (t.role) {
            case Project.DRUMS: return "SNARE";
            case Project.BASS: return "BASS";
            case Project.CHORDS: return "KEYS";
            case Project.MELODY: return "MONO";
            case Project.ARP: return "POLY";
            default: return "DRONE";
        }
    }

    static void draw(Canvas c, String name, float cx, float cy, float size, int color) {
        Path[] p = CACHE.get(name);
        if (p == null) {
            String art = ART.get(name);
            if (art == null) throw new IllegalArgumentException("no picture for " + name);
            int bar = art.indexOf('|');
            p = new Path[]{parse(art.substring(0, bar)), parse(art.substring(bar + 1))};
            CACHE.put(name, p);
        }
        float k = size / 24;
        if (name.equals("play") || name.equals("stop")) {
            PAINT.setStyle(Paint.Style.FILL);
            PAINT.setColor(color);
            if (name.equals("stop")) { c.drawRoundRect(cx - 6.5f * k, cy - 6.5f * k, cx + 6.5f * k, cy + 6.5f * k, 2 * k, 2 * k, PAINT); return; }
            PLAY.rewind();
            PLAY.moveTo(cx - 5 * k, cy - 8 * k);
            PLAY.lineTo(cx + 8.5f * k, cy);
            PLAY.lineTo(cx - 5 * k, cy + 8 * k);
            PLAY.close();
            c.drawPath(PLAY, PAINT);
            return;
        }
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(k, k);
        PAINT.setStyle(Paint.Style.FILL);
        PAINT.setColor(color);
        PAINT.setAlpha(android.graphics.Color.alpha(color) / 5);
        c.drawPath(p[1], PAINT);
        PAINT.setColor(color);
        PAINT.setStyle(Paint.Style.STROKE);
        PAINT.setStrokeCap(Paint.Cap.ROUND);
        PAINT.setStrokeJoin(Paint.Join.ROUND);
        PAINT.setStrokeWidth(1.8f);
        c.drawPath(p[0], PAINT);
        c.restore();
    }

    private static Path parse(String s) {
        Path p = new Path();
        s = s.trim();
        if (s.isEmpty()) return p;
        String[] w = s.split(" +");
        for (int i = 0; i < w.length; ) {
            char op = w[i++].charAt(0);
            int n = op == 'Z' ? 0 : op == 'M' || op == 'L' ? 2 : op == 'Q' || op == 'O' ? 4 : op == 'R' ? 5 : 6;
            float[] v = new float[n];
            for (int k = 0; k < n; k++) v[k] = Float.parseFloat(w[i++]);
            switch (op) {
                case 'M': p.moveTo(v[0], v[1]); break;
                case 'L': p.lineTo(v[0], v[1]); break;
                case 'Q': p.quadTo(v[0], v[1], v[2], v[3]); break;
                case 'C': p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
                case 'O': p.addOval(new RectF(v[0] - v[2], v[1] - v[3], v[0] + v[2], v[1] + v[3]), Path.Direction.CW); break;
                case 'R': p.addRoundRect(new RectF(v[0], v[1], v[2], v[3]), v[4], v[4], Path.Direction.CW); break;
                default: p.close();
            }
        }
        return p;
    }
}
