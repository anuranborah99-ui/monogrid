package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Whole starting projects by genre: tempo, key, sounds, mix, four scenes and a finished song. */
final class Styles {
    static final String[] NAMES = {"Techno", "Dubstep", "Industrial", "Synthwave", "Trap", "Acid", "House", "Deep house", "Trance", "Drum and bass",
        "Jungle", "Braindance", "Ambient", "Hardcore", "Garage", "Electro", "Lo-fi", "Chiptune", "Cinematic", "Phonk", "Amapiano", "Psytrance"};
    static final String[] ABOUT = {"Driving, dark and hypnotic", "Half-time weight and wobbling bass", "Metal, steam and pounding machines", "Neon nights and gated snares",
        "Deep 808 bass and rolling hats", "Squelching lines that never sit still", "Piano, organ and four on the floor", "Warm chords for late hours",
        "Big melodies and rising chords", "Fast beats over a growling bass", "Chopped breaks and deep sub", "Broken beats, bent and wistful", "Slow clouds that drift by themselves",
        "Very fast and very loud", "Shuffled beats and skipping bass", "Robots, zaps and tight funk", "Dusty beats for quiet evenings", "Tiny tunes from old consoles",
        "Strings, drums and wide horizons", "Cowbells, night drives and dirt", "Log drums and easy swing", "Rolling bass under twisting lights"};
    static final String[] PICTURES = {"RUMBLE", "WOBBLE", "ANVIL", "ZAP", "SPEAKER", "ACID", "KEYS", "ORGAN", "POLY", "BASS", "BREAK", "FM", "DRONE", "SLAM", "CLAP",
        "MONO", "HISS", "CHIP", "STRING", "BELL", "TOM", "BLIP"};
    static final int[] COLOURS = {0xFF4F6D8F, 0xFF5E7F4E, 0xFF8C6A56, 0xFFA8548C, 0xFF7A6A9E, 0xFF8A8A2E, 0xFFC0703A, 0xFF9A6B45, 0xFF3F7FB5, 0xFF3E8073,
        0xFF4B8A4F, 0xFF6C63B0, 0xFF6F93A8, 0xFFB5493F, 0xFF2F8F9D, 0xFF4C62B8, 0xFFA9845A, 0xFF5B9A3C, 0xFF7D5A5A, 0xFF8E4A6E, 0xFFBF8A2B, 0xFF8A4FB0};

    private static final int[][] BPM = {{128, 138}, {138, 142}, {112, 130}, {84, 112}, {136, 152}, {126, 138}, {122, 127}, {118, 123}, {134, 140}, {172, 176},
        {160, 168}, {138, 168}, {60, 82}, {174, 190}, {130, 135}, {118, 132}, {72, 88}, {118, 150}, {78, 110}, {128, 156}, {110, 114}, {140, 146}};
    private static final int[][] KEY = {{9, 5, 7, 4}, {5, 4, 7, 2}, {9, 4, 2, 7}, {9, 4, 2, 6, 0}, {5, 6, 1, 8, 3}, {9, 5, 0, 7}, {9, 0, 5, 7, 2}, {9, 5, 0, 7, 2}, {9, 6, 4, 11, 2},
        {5, 7, 4, 2}, {5, 9, 7, 0}, {1, 6, 3, 8, 10}, {5, 0, 2, 7, 3}, {5, 4, 7, 6}, {5, 0, 7, 10}, {4, 9, 5, 7}, {0, 5, 3, 10, 2, 7}, {0, 9, 4, 7, 2}, {2, 0, 7, 4},
        {1, 6, 3, 8}, {5, 0, 7, 10}, {4, 5, 6, 2}};
    private static final int[][] SCALE = {{1, 1, 2, 3}, {1, 2, 6, 1}, {1, 2, 12, 1}, {1, 1, 3, 4}, {1, 6, 1, 2}, {1, 2, 10, 3}, {1, 3, 3, 4, 7}, {3, 1, 3}, {1, 1, 1, 4}, {1, 1, 3},
        {1, 3, 1}, {1, 3, 8, 4, 14}, {4, 8, 3, 9, 1}, {1, 2, 1, 4}, {1, 3, 1}, {1, 2, 3, 5}, {3, 1, 4, 3}, {4, 1, 4, 3}, {1, 1, 6, 3}, {1, 2, 6}, {3, 1, 3}, {2, 2, 15, 1}};
    /** Wilder scales a surprise may use. */
    private static final int[] RARE = {6, 7, 8, 12, 14, 15, 16, 17, 18, 5, 10, 3};
    private static final float[] ADVENTURE = {.3f, .35f, .3f, .3f, .35f, .4f, .35f, .4f, .25f, .35f, .45f, .8f, .4f, .3f, .4f, .35f, .45f, .35f, .4f, .3f, .45f, .35f};
    private static final float[] SWING = {.04f, 0, 0, 0, .05f, .05f, .12f, .16f, 0, .03f, .06f, .05f, 0, 0, .24f, .04f, .26f, 0, 0, .03f, .14f, 0};
    private static final int[] FORM = {1, 0, 2, 2, 2, 1, 1, 3, 1, 1, 1, 2, 0, 1, 2, 2, 2, 0, 3, 2, 3, 1};
    private static final String[] WORDS = {"Concrete", "Glass", "Night", "Slow", "Silver", "Paper", "Velvet", "Hollow", "Amber", "Electric", "Distant", "Quiet", "Copper", "Winter",
        "Neon", "Salt", "Broken", "Golden", "Static", "Violet"}, THINGS = {"signal", "harbour", "tunnel", "garden", "motion", "window", "engine", "weather", "mirror", "avenue",
        "circuit", "horizon", "letter", "lantern", "current", "satellite", "stairs", "orbit", "echo", "river"};

    private Styles() {}

    /** Collects a project while it is being put together. */
    private static final class Desk {
        final Project p = new Project();
        final Random r;
        final int style;
        final float adventure;
        /** Style the tunes borrow their idioms from. */
        int tune;
        final List<String> plans = new ArrayList<>();
        final List<Long> seeds = new ArrayList<>();
        Desk(Random r, int style, float adventure) { this.r = r; this.style = tune = style; this.adventure = adventure; }

        String any(String... s) { return s[r.nextInt(s.length)]; }

        /**
         * Adds a part. plan holds one letter per scene: '.' rests, 1 to 9 plays with that energy, a to i the same but as a variation.
         * mix: volume, pan, echo, reverb, pump, in percent.
         */
        Project.Track add(int role, String name, String patch, String plan, int volume, int pan, int echo, int room, int pump) {
            Project.Track t = p.addTrack(role);
            if (role == Project.DRUMS) Drums.load(t, kit(patch)); else Patches.load(t, Patches.find(patch));
            t.role = role;
            t.name = name;
            t.patch = patch;
            // all sounds are equally strong, but the ear needs more from low notes
            float low = role != Project.BASS ? 1 : patch.endsWith(" Sub") ? 1.3f : 1.15f;
            t.p[Params.VOLUME] = Math.min(1, volume / 100f * low);
            t.p[Params.PAN] = pan / 100f;
            t.p[Params.SEND_DELAY] = echo / 100f;
            t.p[Params.SEND_REVERB] = room / 100f;
            t.p[Params.DUCK] = pump / 100f;
            plans.add(plan);
            seeds.add(r.nextLong());
            return t;
        }

        void drums(String kit, String plan, int volume) { add(Project.DRUMS, "Drums", kit, plan, volume, 50, 0, 6, 0); }

        void master(double glue, double warmth, double low, double high, double width, int echo, double repeats, double size, double pump, double loud) {
            float[] m = p.master;
            m[Params.M_GLUE] = (float) glue;
            m[Params.M_DRIVE] = (float) warmth;
            m[Params.M_LOW] = (float) low;
            m[Params.M_HIGH] = (float) high;
            m[Params.M_WIDTH] = (float) width;
            m[Params.M_ECHO_TIME] = echo;
            m[Params.M_ECHO_REPEAT] = (float) repeats;
            m[Params.M_ROOM_SIZE] = (float) size;
            m[Params.M_PUMP] = (float) pump;
            m[Params.M_LOUD] = (float) loud;
        }

        void scenes(String... names) { for (int s = 0; s < 4; s++) p.scenes[s].name = names[s]; }
    }

    static int kit(String name) {
        for (int i = 0; i < Drums.KITS.length; i++) if (Drums.KITS[i].equals(name)) return i;
        return 0;
    }

    static Project make(int style, long seed) { return build(Project.range(style, 0, NAMES.length - 1), seed, false); }

    /** Any style, with a stranger scale, a tempo off its usual path and ideas borrowed from another genre. */
    static Project surprise(long seed) { return build(new Random(seed * 31 + 17).nextInt(NAMES.length), seed, true); }

    private static Project build(int style, long seed, boolean twist) {
        Random r = new Random(seed * 1000003L + style * 7907L + (twist ? 99 : 0));
        r.nextLong();
        Desk d = new Desk(r, style, Math.min(1, ADVENTURE[style] + (twist ? .25f : 0)));
        Project p = d.p;
        p.style = style;
        p.bpm = BPM[style][0] + r.nextInt(BPM[style][1] - BPM[style][0] + 1);
        p.key = KEY[style][r.nextInt(KEY[style].length)];
        p.scale = SCALE[style][r.nextInt(SCALE[style].length)];
        p.title = WORDS[r.nextInt(WORDS.length)] + " " + THINGS[r.nextInt(THINGS.length)];
        if (twist) {
            p.bpm = Project.range(p.bpm + r.nextInt(25) - 12, 56, 200);
            p.key = r.nextInt(12);
            if (r.nextInt(3) > 0) p.scale = RARE[r.nextInt(RARE.length)];
            if (r.nextInt(2) == 0) d.tune = r.nextInt(NAMES.length);
            if (r.nextInt(5) == 0) tune(p, r);
        }
        p.master[Params.M_SWING] = SWING[style];
        parts(d);
        write(d);
        Arranger.song(r, p, FORM[style] == Arranger.CLUB && r.nextInt(4) == 0 ? Arranger.SONG : FORM[style]);
        return p;
    }

    // ---- who plays ----

    private static void parts(Desk d) {
        final int BASS = Project.BASS, CHORDS = Project.CHORDS, MELODY = Project.MELODY, ARP = Project.ARP, TEXTURE = Project.TEXTURE;
        Random r = d.r;
        switch (d.style) {
            case Maker.TECHNO:
                d.scenes("Intro", "Groove", "Lift", "Drop");
                d.master(.4, .2, .56, .5, .5, 7, .5, .55, .65, .5);
                d.drums(d.any("Techno", "909", "Techno"), "367i", 80);
                d.add(BASS, "Bass", d.any("Rumble", "Clean Sub", "One-Oh-One Bass", "Semi-Modular Grind"), ".6.8", 70, 50, 0, 4, 55);
                d.add(CHORDS, "Stabs", d.any("Dub Stab", "Dub Stab", "Rave Stab"), "4568", 52, 44, 42, 34, 35);
                d.add(MELODY, "Hook", d.any("Wave Pluck", "FM Bell", "Pulse Lead", "Glass Pluck"), "..5g", 48, 58, 40, 26, 25);
                d.add(ARP, "Sequence", d.any("One-Oh-One Bass", "Super Pluck", "Glass Pluck"), "..68", 42, 38, 30, 20, 35);
                d.add(TEXTURE, "Air", d.any("Machine Room", "Dark Cloud", "Wind"), "4.55", 34, 52, 10, 45, 30);
                break;
            case Maker.DUBSTEP:
                d.scenes("Intro", "Groove", "Build", "Drop");
                d.master(.45, .2, .6, .52, .55, 7, .35, .6, .4, .58);
                d.drums("Dubstep", "2659", 82);
                d.add(BASS, "Wobble", d.any("Wobble", "Neuro Growl", "Talking Bass", "Mini Growl"), ".6.9", 68, 50, 0, 5, 20);
                d.add(BASS, "Sub", "Clean Sub", ".5.8", 60, 50, 0, 0, 25);
                d.add(CHORDS, "Pads", d.any("Dark Cloud", "Choir", "Warm Pad", "Eight-Voice Strings"), "4456", 44, 50, 10, 50, 30);
                d.add(MELODY, "Lead", d.any("FM Bell", "Vocal Lead", "Sine Whistle", "Music Box"), "4.67", 48, 56, 36, 42, 10);
                d.add(TEXTURE, "Riser", "Riser", "..7.", 38, 50, 0, 30, 0);
                break;
            case Maker.INDUSTRIAL:
                d.scenes("Intro", "Groove", "Strip back", "Full force");
                d.master(.5, .4, .55, .5, .5, 5, .35, .6, .4, .6);
                d.drums("Industrial", "4759", 80);
                d.add(BASS, "Bass", d.any("Semi-Modular Grind", "One-Oh-One Bass", "Pedal Bass", "Hoover Bass"), ".7.9", 70, 50, 0, 3, 30);
                d.add(CHORDS, "Wall", d.any("Dark Cloud", "String Machine", "Five-Voice Brass", "Hoover"), "4.67", 46, 50, 8, 40, 20);
                d.add(MELODY, "Lead", d.any("Sync Lead", "Screamer", "FM Bell", "Tubular Bells"), "..67", 48, 56, 25, 30, 10);
                d.add(ARP, "Machine", d.any("Pulse Lead", "Semi-Modular Grind", "Acid Square"), "..68", 42, 40, 18, 16, 25);
                d.add(TEXTURE, "Room", "Machine Room", "5.44", 34, 50, 0, 30, 10);
                break;
            case Maker.SYNTHWAVE:
                d.scenes("Intro", "Verse", "Rise", "Chorus");
                d.master(.35, .25, .52, .52, .62, 7, .42, .6, .45, .45);
                d.drums(d.any("Synthwave", "Linn", "Simmons", "707"), "3658", 78);
                d.add(BASS, "Bass", d.any("Synthwave Bass", "Mini Bass", "Pedal Bass"), ".6.8", 70, 50, 0, 0, 40);
                d.add(CHORDS, "Pads", d.any("Chorus Pad", "Eight-Voice Strings", "Eight-Voice Brass", "Vangelis Brass"), "5557", 54, 50, 10, 42, 40);
                d.add(ARP, "Arp", d.any("Wave Pluck", "Super Pluck", "Pulse Lead"), "5.68", 44, 64, 34, 28, 30);
                d.add(MELODY, "Lead", d.any("Mini Lead", "Sync Lead", "Pulse Lead", "Saxophone"), "..58", 56, 48, 34, 34, 10);
                if (r.nextInt(2) == 0) d.add(CHORDS, "Brass", "Jump Brass", "...6", 44, 42, 14, 30, 30);
                break;
            case Maker.TRAP:
                d.scenes("Intro", "Verse", "Rise", "Drop");
                d.master(.35, .15, .58, .54, .5, 7, .35, .5, .25, .55);
                d.drums(d.any("Trap", "808"), ".659", 80);
                d.add(BASS, "808", "808 Sub", ".6.9", 76, 50, 0, 0, 10);
                d.add(MELODY, "Melody", d.any("Music Box", "FM Bell", "Koto", "Flute", "Kalimba", "Grand Piano", "Nylon Guitar"), "5667", 54, 54, 30, 38, 10);
                d.add(CHORDS, "Pads", d.any("Choir", "Dark Cloud", "Tape Strings", "Warm Pad"), "4.56", 44, 50, 8, 48, 15);
                d.add(MELODY, "Answer", d.any("Vocal Lead", "Sine Whistle", "Glide Lead", "Pizzicato"), "...6", 44, 40, 40, 42, 10);
                d.add(TEXTURE, "Background", d.any("Vinyl Dust", "Rain", "Riser"), "4.5.", 30, 50, 0, 20, 0);
                break;
            case Maker.ACID:
                d.scenes("Intro", "Groove", "Squelch", "Peak");
                d.master(.4, .3, .55, .52, .5, 7, .5, .45, .5, .5);
                d.drums(d.any("606", "909", "707"), "4659", 78);
                d.add(BASS, "Acid", d.any("Acid Saw", "Acid Square"), "4678", 68, 48, 22, 10, 30);
                Project.Track high = d.add(BASS, "Second acid", d.any("Acid Square", "Acid Scream"), "..68", 52, 60, 34, 14, 30);
                high.p[Params.V_PITCH] = Params.clamp(Params.V_PITCH, high.p[Params.V_PITCH] + 12); // an octave above the first line
                d.add(CHORDS, "Stabs", d.any("House Stab", "Dub Stab", "Rave Stab"), ".4.7", 44, 42, 36, 30, 30);
                d.add(MELODY, "Hook", d.any("Vocal Lead", "FM Bell", "Pulse Lead"), "...6", 42, 56, 40, 30, 15);
                d.add(TEXTURE, "Air", d.any("Wind", "Radio", "Deep Drone"), "3.4.", 32, 50, 10, 40, 20);
                break;
            case Maker.HOUSE:
                d.scenes("Intro", "Groove", "Lift", "Drop");
                d.master(.4, .15, .55, .54, .55, 7, .35, .45, .6, .52);
                d.drums(d.any("909", "707", "909"), "4659", 80);
                d.add(BASS, "Bass", d.any("Solid FM Bass", "Mini Bass", "Donk", "House Organ", "Rubber Bass"), ".6.8", 70, 50, 0, 0, 40);
                d.add(CHORDS, "Piano", d.any("House Piano", "House Organ", "House Stab", "House Piano"), "3678", 58, 47, 16, 22, 35);
                d.add(MELODY, "Hook", d.any("Vocal Lead", "Super Pluck", "Marimba", "Saxophone"), "..68", 50, 56, 32, 28, 20);
                d.add(CHORDS, "Strings", d.any("String Machine", "Eight-Voice Strings", "Chorus Pad"), "..56", 40, 54, 8, 38, 45);
                d.add(ARP, "Sparkle", d.any("Super Pluck", "Glass Pluck", "Clav"), "...6", 38, 66, 28, 22, 30);
                break;
            case Maker.DEEP:
                d.scenes("Intro", "Groove", "Lift", "Full");
                d.master(.35, .25, .56, .47, .55, 7, .5, .6, .5, .42);
                d.drums(d.any("707", "909", "Garage"), "3547", 74);
                d.add(BASS, "Bass", d.any("Clean Sub", "Mini Bass", "Rubber Bass", "Solid FM Bass"), ".5.7", 72, 50, 0, 2, 35);
                d.add(CHORDS, "Keys", d.any("Tine Piano", "Reed Piano", "Dub Stab", "Jazz Organ"), "4567", 58, 46, 32, 32, 30);
                d.add(MELODY, "Lead", d.any("Vibraphone", "Flute", "Saxophone", "Trumpet", "Sine Whistle"), "..56", 48, 57, 36, 38, 10);
                d.add(CHORDS, "Pads", d.any("Warm Pad", "Chorus Pad", "Tape Strings"), "4.55", 40, 50, 6, 44, 45);
                d.add(TEXTURE, "Background", d.any("Vinyl Dust", "Tape Hiss", "Rain"), "4444", 26, 50, 0, 10, 0);
                break;
            case Maker.TRANCE:
                d.scenes("Intro", "Groove", "Break", "Drop");
                d.master(.45, .12, .53, .56, .68, 7, .48, .7, .65, .58);
                d.drums("909", "46.9", 80);
                d.add(BASS, "Bass", d.any("Mini Bass", "One-Oh-One Bass", "Pedal Bass"), ".6.8", 70, 50, 0, 0, 45);
                d.add(CHORDS, "Pads", d.any("Eight-Voice Strings", "Aurora", "Shimmer Pad", "Choir"), "4567", 50, 50, 12, 48, 55);
                d.add(ARP, "Arp", d.any("Trance Pluck", "Super Pluck", "Wave Pluck"), "4668", 48, 60, 36, 28, 40);
                d.add(MELODY, "Lead", d.any("Trance Lead", "Supersaw", "Trance Lead", "Hoover"), "..69", 58, 50, 32, 36, 25);
                d.add(TEXTURE, "Riser", "Riser", "..7.", 38, 50, 0, 36, 0);
                break;
            case Maker.DNB:
                d.scenes("Intro", "Roller", "Break", "Drop");
                d.master(.45, .2, .57, .54, .6, 7, .35, .6, .3, .6);
                d.drums(d.any("909", "Linn", "Garage"), "36.i", 80);
                d.add(Project.DRUMS, "Break", "Break slices", ".4.7", 48, 50, 0, 6, 0);
                d.add(BASS, "Bass", d.any("Reese", "Wide Reese", "Neuro Growl", "Reese"), ".6.8", 70, 50, 0, 2, 25);
                d.add(CHORDS, "Pads", d.any("Aurora", "Warm Pad", "Breath Pad", "Ambient Works"), "4456", 46, 50, 14, 50, 25);
                d.add(MELODY, "Lead", d.any("Grand Piano", "Vocal Lead", "Glass Pluck", "Sine Whistle", "Flute"), "5.67", 48, 56, 36, 42, 10);
                d.add(ARP, "Sparkle", d.any("Crystal", "Super Pluck", "Kalimba"), "..56", 38, 40, 32, 36, 15);
                break;
            case Maker.JUNGLE:
                d.scenes("Intro", "Groove", "Breathe", "Rinse");
                d.master(.45, .3, .6, .5, .55, 7, .5, .6, .2, .56);
                d.add(Project.DRUMS, "Break", "Break slices", "2659", 78, 50, 0, 10, 0);
                d.add(Project.DRUMS, "Drums", "808", ".4.6", 58, 50, 0, 8, 0);
                d.add(BASS, "Sub", d.any("808 Sub", "Clean Sub", "Reese", "Drill Bass"), ".6.8", 74, 50, 0, 0, 10);
                d.add(CHORDS, "Pads", d.any("Fantasia", "Aurora", "Warm Pad", "Ambient Works"), "4456", 46, 50, 14, 52, 15);
                d.add(CHORDS, "Stabs", d.any("Rave Stab", "House Stab", "Orchestra Hit"), "...6", 44, 42, 42, 30, 10);
                d.add(MELODY, "Lead", d.any("Vocal Lead", "Flute", "Glass Pluck", "Hoover"), "..67", 46, 58, 42, 40, 5);
                break;
            case Maker.BRAINDANCE:
                d.scenes("Drift", "Broken", "Wistful", "Unhinged");
                d.master(.35, .22, .54, .52, .62, 1 + r.nextInt(4) * 2, .5, .66, .2, .5);
                tune(d.p, r);
                d.drums(d.any("606", "Glitch", "Break slices", "808"), "2649", 78);
                d.add(BASS, "Bass", d.any("Drill Bass", "Acid Square", "One-Oh-One Bass", "Rubber Bass"), ".6.8", 66, 50, 6, 4, 10);
                d.add(CHORDS, "Pads", d.any("Ambient Works", "Melted Piano", "Tape Strings", "Aurora"), "5566", 52, 50, 14, 52, 15);
                d.add(MELODY, "Lead", d.any("Glide Lead", "Toy Piano", "Theremin", "Pulse Lead", "Sine Whistle"), "..68", 48, 44, 30, 40, 5);
                d.add(ARP, "Clockwork", d.any("Glass Pluck", "Music Box", "Crystal", "Toy Pluck"), "5467", 42, 62, 34, 42, 5);
                d.add(Project.DRUMS, "Splinters", d.any("Glitch", "Break slices"), "...7", 46, 56, 8, 20, 0);
                d.add(TEXTURE, "Air", d.any("Radio", "Tape Hiss", "Swarm"), "4.5.", 28, 50, 14, 40, 0);
                break;
            case Maker.AMBIENT:
                d.scenes("Opening", "Drift", "Bloom", "Tide");
                d.master(.2, .15, .5, .47, .75, 9, .6, .9, .1, .3);
                d.add(CHORDS, "Clouds", d.any("Ambient Works", "Aurora", "Shimmer Pad", "Breath Pad", "Wave Glass"), "3456", 56, 50, 16, 62, 0);
                d.add(ARP, "Bells", d.any("Crystal", "Celesta", "Vibraphone", "Kalimba", "Harp"), "3456", 42, 64, 46, 60, 0);
                d.add(MELODY, "Voice", d.any("Tine Piano", "Grand Piano", "Flute", "Cello", "Melted Piano"), ".456", 48, 42, 40, 56, 0);
                d.add(BASS, "Ground", d.any("Clean Sub", "Deep Drone"), ".334", 50, 50, 0, 20, 0);
                d.drums("Ambient", ".345", 44);
                d.add(TEXTURE, "Weather", d.any("Rain", "Wind", "Tape Hiss"), "4344", 30, 50, 0, 40, 0);
                break;
            case Maker.HARDCORE:
                d.scenes("Intro", "Groove", "Rave", "Drop");
                d.master(.55, .4, .55, .52, .55, 5, .35, .5, .6, .68);
                d.drums("Hardcore", "4759", 82);
                d.add(BASS, "Bass", d.any("Hoover Bass", "Donk", "Mini Growl"), ".6.8", 62, 50, 0, 0, 50);
                d.add(CHORDS, "Stabs", d.any("Rave Stab", "House Piano", "Orchestra Hit"), "3578", 52, 46, 22, 26, 40);
                d.add(MELODY, "Lead", d.any("Hoover", "Supersaw", "Screamer"), "..69", 54, 52, 24, 28, 30);
                d.add(Project.DRUMS, "Break", "Break slices", "..67", 48, 50, 0, 8, 10);
                d.add(TEXTURE, "Siren", d.any("Siren", "Riser"), "..6.", 32, 50, 20, 30, 0);
                break;
            case Maker.GARAGE:
                d.scenes("Intro", "Groove", "Lift", "Drop");
                d.master(.38, .16, .58, .53, .55, 7, .38, .5, .35, .52);
                d.drums("Garage", "3658", 80);
                d.add(BASS, "Bass", d.any("Solid FM Bass", "Clean Sub", "Rubber Bass", "Reese", "Talking Bass"), ".6.8", 74, 50, 0, 2, 20);
                d.add(CHORDS, "Organ", d.any("House Organ", "House Stab", "Tine Piano"), "4568", 54, 46, 24, 26, 25);
                d.add(MELODY, "Voices", d.any("Vocal Lead", "Vocal Lead", "Sine Whistle", "Super Pluck"), "4.67", 50, 57, 36, 36, 10);
                d.add(CHORDS, "Pads", d.any("Warm Pad", "Tape Strings", "Chorus Pad"), "..55", 38, 50, 6, 44, 35);
                if (r.nextInt(2) == 0) d.add(ARP, "Pluck", d.any("Pizzicato", "Marimba", "Wave Pluck"), "...6", 38, 38, 26, 26, 15);
                break;
            case Maker.ELECTRO:
                d.scenes("Intro", "Groove", "Lift", "Full power");
                d.master(.38, .22, .55, .53, .55, 5, .38, .45, .25, .5);
                d.drums(d.any("808", "Simmons", "808"), "4659", 80);
                d.add(BASS, "Bass", d.any("Odyssey Funk", "Mini Bass", "One-Oh-One Bass", "Slap FM Bass"), ".6.8", 70, 50, 0, 0, 15);
                d.add(CHORDS, "Strings", d.any("String Machine", "Chorus Pad", "Vangelis Brass"), "4556", 46, 50, 10, 42, 15);
                d.add(MELODY, "Lead", d.any("Sync Lead", "Pulse Lead", "Mini Lead", "Glide Lead"), "..68", 50, 56, 28, 24, 10);
                d.add(ARP, "Sequence", d.any("Pulse Chip", "Super Pluck", "Wave Pluck"), "5.68", 40, 38, 26, 18, 10);
                d.add(TEXTURE, "Zaps", "Laser", "...5", 32, 60, 34, 30, 0);
                break;
            case Maker.LOFI:
                d.scenes("Intro", "Verse", "Turn", "Hook");
                d.master(.3, .42, .53, .4, .48, 7, .35, .4, .3, .35);
                d.drums("Lo-fi", ".546", 72);
                d.add(CHORDS, "Keys", d.any("Tine Piano", "Reed Piano", "Melted Piano", "Nylon Guitar"), "4556", 60, 47, 10, 26, 20);
                d.add(BASS, "Bass", d.any("Upright Bass", "Picked Bass", "Clean Sub"), ".546", 68, 50, 0, 4, 10);
                d.add(MELODY, "Melody", d.any("Vibraphone", "Flute", "Trumpet", "Kalimba", "Steel Guitar", "Music Box"), "..56", 50, 57, 28, 34, 10);
                d.add(CHORDS, "Tape", d.any("Tape Flutes", "Tape Strings", "Warm Pad"), "3.45", 34, 52, 6, 36, 25);
                d.add(TEXTURE, "Background", d.any("Vinyl Dust", "Rain", "Tape Hiss"), "5555", 30, 50, 0, 6, 0);
                break;
            case Maker.CHIP:
                d.scenes("Title", "Level one", "Hidden room", "Boss");
                d.master(.25, .08, .52, .53, .45, 5, .3, .25, .15, .45);
                d.drums("Chip", "3658", 72);
                d.add(BASS, "Bass", "Triangle Bass", "4657", 70, 50, 0, 0, 0);
                d.add(MELODY, "Lead", d.any("Chip Lead", "Pulse Chip", "SID Sync"), ".668", 56, 52, 22, 10, 0);
                d.add(ARP, "Arp", "Chip Arp", "5568", 44, 38, 14, 8, 0);
                d.add(CHORDS, "Pulse", d.any("SID Pad", "Pulse Chip"), "..56", 38, 62, 10, 12, 0);
                break;
            case Maker.CINEMATIC:
                d.scenes("Opening", "Journey", "Rise", "Summit");
                d.master(.3, .15, .56, .5, .72, 8, .35, .85, .15, .45);
                d.drums("World", ".568", 72);
                d.add(CHORDS, "Strings", d.any("Eight-Voice Strings", "Tape Strings", "Choir", "Warm Pad"), "4568", 56, 50, 4, 50, 5);
                d.add(BASS, "Low strings", d.any("Cello", "Deep Drone", "Clean Sub"), ".457", 58, 50, 0, 26, 5);
                d.add(ARP, "Ostinato", d.any("Pizzicato", "Harp", "Marimba", "Grand Piano"), "4568", 48, 42, 14, 40, 5);
                d.add(MELODY, "Theme", d.any("Violin", "Trumpet", "Cello", "Grand Piano", "Choir"), "4.68", 54, 54, 16, 50, 0);
                d.add(CHORDS, "Brass", d.any("Soft Brass", "Vangelis Brass", "Eight-Voice Brass"), "...7", 48, 48, 4, 46, 5);
                d.add(TEXTURE, "Far away", d.any("Impact", "Gong", "Riser", "Wind"), "4.67", 38, 50, 8, 50, 0);
                break;
            case Maker.PHONK:
                d.scenes("Intro", "Cruise", "Tunnel", "Drift");
                d.master(.55, .5, .6, .52, .5, 7, .3, .4, .4, .68);
                d.drums(d.any("808", "Trap"), "3659", 80);
                d.add(MELODY, "Cowbell", "Phonk Cowbell", "4679", 58, 50, 14, 16, 15);
                d.add(BASS, "808", d.any("808 Sub", "808 Sub", "Mini Growl"), ".7.9", 76, 50, 0, 0, 25);
                d.add(CHORDS, "Choir", d.any("Choir", "Dark Cloud", "Tape Strings"), "4.56", 42, 50, 6, 44, 30);
                d.add(MELODY, "Voice", d.any("Vocal Lead", "G-Funk Lead", "Sine Whistle"), "..57", 42, 58, 34, 36, 10);
                d.add(TEXTURE, "Tape", d.any("Vinyl Dust", "Radio", "Tape Hiss"), "5.5.", 28, 50, 0, 10, 0);
                break;
            case Maker.AMAPIANO:
                d.scenes("Intro", "Groove", "Lift", "Log drum");
                d.master(.35, .15, .58, .53, .58, 7, .4, .55, .3, .48);
                d.drums(d.any("World", "Garage", "707"), "4658", 74);
                d.add(BASS, "Log drum", d.any("Donk", "Rubber Bass", "Donk"), ".5.9", 72, 50, 0, 8, 10);
                d.add(CHORDS, "Keys", d.any("Tine Piano", "Reed Piano", "Grand Piano"), "4567", 56, 46, 16, 30, 15);
                d.add(CHORDS, "Pads", d.any("Warm Pad", "Breath Pad", "Chorus Pad"), "4445", 40, 50, 6, 46, 20);
                d.add(MELODY, "Lead", d.any("Flute", "Saxophone", "Vocal Lead", "Vibraphone", "Glide Lead"), "..67", 50, 57, 32, 38, 5);
                d.add(ARP, "Pluck", d.any("Kalimba", "Marimba", "Nylon Guitar"), "..56", 40, 36, 24, 28, 10);
                break;
            default: // Psytrance
                d.scenes("Intro", "Groove", "Trip", "Full power");
                d.master(.45, .2, .55, .54, .6, 7, .45, .6, .35, .6);
                d.drums(d.any("909", "Techno"), "4649", 80);
                d.add(BASS, "Bass", d.any("One-Oh-One Bass", "Mini Bass", "Pedal Bass"), ".7.8", 74, 50, 0, 0, 25);
                d.add(ARP, "Sequence", d.any("Wave Pluck", "Super Pluck", "Acid Square"), "4568", 46, 60, 30, 20, 25);
                d.add(MELODY, "Lead", d.any("Acid Lead", "Screamer", "Sync Lead"), "..78", 50, 46, 36, 28, 15);
                d.add(CHORDS, "Pads", d.any("Dark Cloud", "Choir", "Aurora", "Deep Drone"), "4.56", 42, 50, 10, 50, 35);
                d.add(TEXTURE, "Lights", d.any("Laser", "Swarm", "Siren"), "3.65", 32, 56, 40, 40, 10);
        }
    }

    // ---- what they play ----

    private static void write(Desk d) {
        Project p = d.p;
        Random r = d.r;
        // One set of chords carries the piece, a second one gives the lift somewhere to go.
        Project.Chord[] home = Maker.progression(r, d.style, p.key, p.scale, d.adventure * .6f), away = home;
        for (int i = 0; i < 6 && same(home, away); i++) away = Maker.progression(r, d.style, p.key, p.scale, d.adventure);
        for (int s = 0; s < 4; s++) p.scenes[s].chords = (s == 2 ? away : home).clone();
        for (int s : new int[]{1, 3, 2, 0}) for (int t = 0; t < p.tracks.length; t++) {
            char c = d.plans.get(t).charAt(s);
            if (c == '.') continue;
            boolean varied = c >= 'a';
            float energy = (varied ? c - 'a' + 1 : c - '0') / 10f + .04f;
            Project.Track track = p.tracks[t];
            boolean tuned = track.role == Project.MELODY || track.role == Project.ARP;
            Maker.Feel f = new Maker.Feel(energy, (.1f + energy * .85f) * (s == 0 ? .74f : 1), d.adventure);
            // The same seed in every scene: the same idea, dressed for the occasion.
            long seed = d.seeds.get(t);
            Project.Clip clip = Maker.make(new Random(seed), p, t, s, tuned ? d.tune : d.style, f);
            if (track.role == Project.ARP && (d.style == Maker.AMBIENT || d.style == Maker.BRAINDANCE)) clip = drifting(new Random(seed), p, d.style, f);
            if (track.role == Project.BASS && d.style == Maker.DUBSTEP && track.name.equals("Sub")) clip = under(p, t - 1, s, clip);
            track.clips[s] = clip;
            if (varied) track.clips[s] = Maker.vary(new Random(seed + s), p, t, s, .35f);
            move(d, track, s, energy);
        }
        // The groove's drums end in a fill every second time round where the style likes it.
        for (int t = 0; t < p.tracks.length; t++) {
            Project.Track track = p.tracks[t];
            if (!track.drums() || track.clips[2] == null || d.style == Maker.AMBIENT) continue;
            track.clips[2] = Maker.fill(new Random(d.seeds.get(t) + 7), p, t, 2);
        }
        if (d.style == Maker.BRAINDANCE) {
            Project.Track last = p.tracks[0];
            if (last.clips[3] != null) last.clips[3] = Maker.mangle(new Random(d.seeds.get(0) + 3), last.clips[3], .6f + .35f * r.nextFloat());
        }
    }

    private static boolean same(Project.Chord[] a, Project.Chord[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i].root != b[i].root || a[i].type != b[i].type) return false;
        return true;
    }

    /** Controls that move by themselves: filters open towards the lift, pads breathe through their first macro. */
    private static void move(Desk d, Project.Track t, int scene, float energy) {
        Project.Clip c = t.clips[scene];
        int cut = Params.FILTER + Params.F_CUTOFF;
        float base = t.p[cut];
        if (c == null || t.drums() || c.steps < 32) return;
        boolean acid = t.patch.startsWith("Acid");
        if (acid) return; // these bring their own sweep
        if (t.role == Project.ARP || t.role == Project.CHORDS && !t.name.equals("Pads") && d.style != Maker.LOFI && d.style != Maker.CINEMATIC) {
            if (scene == 2) Arranger.open(c, t, cut, Math.max(.12f, base - .16f), Math.min(.95f, base + .1f));
            else if (scene == 0) Arranger.open(c, t, cut, Math.max(.12f, base - .24f), Math.max(.12f, base - .08f));
        } else if (t.role == Project.CHORDS || t.role == Project.MELODY && scene == 3 && d.style == Maker.BRAINDANCE) {
            int macro = Params.MACRO;
            float from = t.p[macro];
            Project.Lane l = c.need(macro);
            l.smooth = true;
            for (int s = 0; s < c.steps; s++) l.v[s] = Params.clamp(macro, from + (.12f + .3f * energy) * (float) (.5 - .5 * Math.cos(2 * Math.PI * s / c.steps)));
        }
    }

    /** The sub follows the big bass exactly, an octave below where there is room. */
    private static Project.Clip under(Project p, int track, int scene, Project.Clip own) {
        Project.Clip c = p.tracks[track].clips[scene];
        if (c == null) return own;
        c = c.copy();
        c.lanes = new Project.Lane[0];
        for (Project.Note n : c.notes) if (n.key - 12 >= 28) n.key -= 12;
        return c;
    }

    /**
     * A loop whose length shares nothing with the bar, on notes that suit every chord. Against the rest it never repeats
     * the same way twice.
     */
    private static Project.Clip drifting(Random r, Project p, int style, Maker.Feel f) {
        int[] sizes = style == Maker.AMBIENT ? new int[]{44, 52, 60, 76} : new int[]{20, 28, 36, 44};
        int steps = sizes[r.nextInt(sizes.length)];
        List<Integer> safe = new ArrayList<>();
        for (int k = 67; k < 91; k++) {
            boolean ok = Theory.fits(k, p.key, p.scale) && Theory.fits(k, p.key, Theory.parent(p.scale));
            for (int s = 0; s < 4 && ok; s++) for (Project.Chord c : Maker.chords(p, s)) {
                ok &= Maker.sits(k, c, p.key, p.scale);
                // Nothing a semitone above a chord note.
                if (ok && !Theory.in(c, k) && Theory.in(c, k - 1)) ok = false;
            }
            if (ok) safe.add(k);
        }
        if (safe.size() < 3) { safe.clear(); for (int k = 67; k < 91; k++) if (Theory.fits(k, p.key, p.scale) && Theory.in(Theory.diatonic(0, 4, p.key, p.scale, 16), k)) safe.add(k); }
        if (safe.isEmpty()) safe.add(72 + p.key);
        int hits = Math.max(3, Math.round(steps * (style == Maker.AMBIENT ? .1f + .12f * f.density : .22f + .34f * f.density)));
        int at = r.nextInt(safe.size());
        List<Project.Note> l = new ArrayList<>();
        for (int i = 0; i < hits; i++) {
            float need = r.nextFloat();
            at += r.nextInt(5) - 2;
            if (r.nextInt(5) == 0) at += 3;
            at = Math.max(0, Math.min(safe.size() - 1, at < 0 ? -at : at >= safe.size() ? 2 * safe.size() - 2 - at : at));
            int s = i * steps / hits;
            Project.Note n = new Project.Note(s * Project.TICKS, (style == Maker.AMBIENT ? 6 : 1) * Project.TICKS, safe.get(at), Math.round((i == 0 ? 78 : 52 + r.nextInt(24)) * (.8f + .2f * f.energy)));
            if (need < .2f) n.chance = 70;
            if (style != Maker.AMBIENT && f.energy > .5f && need > .88f) { n.roll = 2 + r.nextInt(3); n.ramp = -50; }
            l.add(n);
        }
        Project.Clip c = new Project.Clip(steps);
        c.set(l);
        return Maker.tidy(c, false);
    }

    /** Bends the twelve notes a little: pure thirds and fifths, an old temperament, or a tired tape machine. */
    private static void tune(Project p, Random r) {
        int[][] cents = {{0, 12, 4, 16, -14, -2, -10, 2, 14, -16, 18, -12}, {0, -10, -4, -6, -8, -2, -12, -2, -8, -6, -4, -8}, {0, 6, -9, 13, -6, 4, -15, 3, 10, -7, 15, -11}};
        int k = r.nextInt(4);
        for (int i = 0; i < 12; i++) p.tuning[(i + p.key) % 12] = k == 3 ? (i == 0 ? 0 : r.nextInt(25) - 12) : cents[k][i];
    }
}
