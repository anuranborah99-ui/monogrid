package app.monogrid;

/** Tick's lessons: making a first song from nothing, one idea at a time. */
final class Quests {
    static final class Quest {
        final String title, lesson, goal, done;
        final int tab, track, point;
        final int[] steps;
        Quest(String title, int tab, int track, int[] steps, int point, String goal, String lesson, String done) {
            this.title = title; this.tab = tab; this.track = track; this.steps = steps; this.point = point;
            this.goal = goal; this.lesson = lesson; this.done = done;
        }
    }

    private static final int BD = 0, SN = 1, CH = 3, BS = 6;

    static final Quest[] ALL = {
        new Quest("THE PULSE", GrooveView.TAB_STEPS, BD, new int[]{0, 4, 8, 12}, -1,
            "Tap the blinking keys to put the KICK on 1, 5, 9 and 13. Then press play.",
            "Every beat starts with a pulse, the part you nod your head to. This room has 16 tiles. I walk over them "
                + "in a loop, and whatever stands on a tile plays when I reach it. Four even kicks make the pulse.",
            "That is called four on the floor. Techno, house and disco are built on it."),
        new Quest("THE ANSWER", GrooveView.TAB_STEPS, SN, new int[]{4, 12}, -1,
            "Put the SNARE on 5 and 13.",
            "A kick asks, a snare answers. Count 1, 2, 3, 4 out loud: the snare lands on 2 and 4. Musicians call it "
                + "the backbeat, and it is where people clap.",
            "Kick, snare, kick, snare. You have just made the most used rhythm in pop music."),
        new Quest("THE CLOCK", GrooveView.TAB_STEPS, CH, new int[]{0, 2, 4, 6, 8, 10, 12, 14}, -1,
            "Put the HAT on every odd step: 1, 3, 5 and so on.",
            "Hats are the ticking clock on top. They fill the gaps and tell people how fast to move. Low sounds carry "
                + "the weight, high sounds carry the speed.",
            "Low, middle and high are all covered now. That is a full drum beat."),
        new Quest("LOUD AND SOFT", GrooveView.TAB_STEPS, CH, new int[0], GrooveView.H_STEP,
            "Drag down on three HAT keys to make them softer, below 60.",
            "Machines hit everything equally hard. People do not. Making some hits softer gives the beat a shape, "
                + "and that is most of what people mean by groove. Try the hats between the kicks.",
            "Hear it breathe? Producers call the strong hits accents and the quiet ones ghost notes."),
        new Quest("THE LOW ROAD", GrooveView.TAB_STEPS, BS, new int[0], GrooveView.H_STEP,
            "Place at least 4 BASS hits. Hold one and change its NOTE.",
            "The bass joins the drums to the tune. Leave most hits on note 0, which is home. Move one or two, and it "
                + "feels like a journey away and back. I only allow notes that fit together, so you cannot pick a wrong one.",
            "The set of notes that fit is called a scale. Yours is minor, the darker sounding one. GEN can change it."),
        new Quest("THE LIMP", GrooveView.TAB_FX, BS, new int[0], 8 + Project.M_SWING,
            "Drag SWING to between 20 and 70.",
            "Straight beats march. Swing makes every second step a little late, like a limp, and suddenly it dances. "
                + "Hip-hop, house and jazz all lean on this.",
            "A little goes a long way. Most producers stay under 60."),
        new Quest("THE RATTLE", GrooveView.TAB_STEPS, CH, new int[0], GrooveView.H_STEP,
            "Hold a HAT key and set ROLL to x2 or more.",
            "One step can hold up to four quick hits. That rattle is the sound of trap hats, and it is a handy way to "
                + "pull the ear towards whatever comes next.",
            "Rolls work best just before a big hit, and best of all when there are only a few."),
        new Quest("THE CAVE", GrooveView.TAB_SOUND, SN, new int[0], Project.REVERB,
            "Drag VERB on the SNARE above 40.",
            "Reverb is the sound of a room. A little puts the snare in a hall, a lot puts it in a cave. Keep the kick "
                + "and bass dry, so the low end stays clear.",
            "Close sounds feel dry and distant ones feel wet. You are now placing things in space."),
        new Quest("THE NEXT ROOM", GrooveView.TAB_SONG, BD, new int[0], GrooveView.H_COPY,
            "Tap COPY, tap B, tap PASTE. Then change something in B.",
            "One loop gets tired after a while. Songs move between rooms that are almost alike: a verse, then a chorus "
                + "with something added or taken away. Copy your beat to pattern B and give it a twist.",
            "Change one or two things, not ten. The ear wants to recognise where it is."),
        new Quest("THE MAP", GrooveView.TAB_SONG, BD, new int[0], GrooveView.H_CHAIN_ADD,
            "Add A and B to the song. Switch to PLAYS SONG and press play.",
            "Now draw the map: which room, in what order, how many times. Pick a pattern, then tap + to add it. Tap a "
                + "part to repeat it. Things tend to feel right in groups of 4.",
            "That is an arrangement. You have written a song."),
        new Quest("THE TRAP DOOR", GrooveView.TAB_LIVE, BD, new int[0], GrooveView.H_LIVE,
            "While it plays, hold any effect pad for a moment, then let go.",
            "Here is the DJ trick. Take something away, let people miss it, then give it all back at once. Hold DIVE "
                + "or REPEAT for a few beats and let go on step 1.",
            "That moment is called the drop. Everyone in the room felt it."),
        new Quest("THE TREASURE", GrooveView.TAB_SONG, BD, new int[0], GrooveView.H_EXPORT,
            "Tap EXPORT WAV and save your song.",
            "A song nobody hears is just treasure in a chest. Export turns it into a sound file that you can send to "
                + "anyone.",
            "You came in knowing nothing and you leave with a song. I put a copy in your BEATS list.")};

    static final String[] RANKS = {"WANDERER", "SQUIRE", "BARD", "BEAT KNIGHT", "DUNGEON MASTER"};

    static String rank(int done) { return RANKS[done >= ALL.length ? 4 : done >= 9 ? 3 : done >= 5 ? 2 : done >= 2 ? 1 : 0]; }

    private Quests() {}

    /** Progress as {have, needed}. The quest is done when they meet. */
    static int[] progress(int q, Project p, Engine e, boolean usedLive, boolean exported) {
        Project.Pattern a = p.patterns[0], b = p.patterns[1];
        Quest quest = ALL[q];
        switch (q) {
            case 0: return new int[]{count(a, quest) + (e.isPlaying() ? 1 : 0), 5};
            case 1: case 2: return new int[]{count(a, quest), quest.steps.length};
            case 3: {
                int n = 0;
                for (int s = 0; s < 16; s++) if (a.vel[CH][s] > 0 && a.vel[CH][s] < 60) n++;
                return new int[]{Math.min(3, n), 3};
            }
            case 4: {
                int n = 0, moved = 0;
                for (int s = 0; s < a.length; s++) if (a.vel[BS][s] > 0) { n++; if (a.note[BS][s] != 0) moved = 1; }
                return new int[]{Math.min(4, n) + moved, 5};
            }
            case 5: return yes(p.master[Project.M_SWING] >= 0.195f && p.master[Project.M_SWING] <= 0.705f);
            case 6: {
                for (int s = 0; s < a.length; s++) if (a.vel[CH][s] > 0 && a.roll[CH][s] > 1) return yes(true);
                return yes(false);
            }
            case 7: return yes(p.track[SN][Project.REVERB] > 0.4f);
            case 8: return new int[]{b.isEmpty() ? 0 : b.same(a) ? 1 : 2, 2};
            case 9: {
                boolean hasA = false, hasB = false;
                int[] c;
                for (int i = 0; (c = p.chainAt(i)) != null; i++) { hasA |= c[0] == 0; hasB |= c[0] == 1; }
                return new int[]{(hasA ? 1 : 0) + (hasB ? 1 : 0) + (e.songMode && e.isPlaying() ? 1 : 0), 3};
            }
            case 10: return yes(usedLive);
            default: return yes(exported);
        }
    }

    private static int[] yes(boolean b) { return new int[]{b ? 1 : 0, 1}; }

    private static int count(Project.Pattern p, Quest q) {
        int n = 0;
        for (int s : q.steps) if (p.vel[q.track][s] > 0) n++;
        return n;
    }

    /** A practice beat with every quest before this one already solved. */
    static Project start(int quest) {
        Project p = Kits.blank(Kits.SYNTHWAVE);
        Project.Pattern a = p.patterns[0];
        for (int q = 0; q < quest; q++) {
            for (int s : ALL[q].steps) a.vel[ALL[q].track][s] = (byte) (q == 0 ? 95 : 80);
            switch (q) {
                case 3: for (int s = 2; s < 16; s += 4) a.vel[CH][s] = 45; break;
                case 4:
                    for (int s : new int[]{0, 3, 6, 8, 11, 14}) {
                        a.vel[BS][s] = 80;
                        a.note[BS][s] = (byte) (s == 11 ? 3 : s == 14 ? -2 : 0);
                    }
                    break;
                case 5: p.master[Project.M_SWING] = 0.3f; break;
                case 6: a.roll[CH][14] = 3; break;
                case 7: p.track[SN][Project.REVERB] = 0.5f; break;
                case 8:
                    p.patterns[1].copyFrom(a);
                    p.patterns[1].euclid(5, 5, 2);
                    break;
                case 9: p.chain.add(new int[]{0, 2}); p.chain.add(new int[]{1, 2}); break;
                default:
            }
        }
        return p;
    }
}
