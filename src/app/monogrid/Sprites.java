package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Pixel art, drawn as text: '#' bright, '+' mid, '-' dark, 'W' white, '.' see-through. */
final class Sprites {
    static final String[] TICK = {
        "...######...",
        "..########..",
        ".##++++++##.",
        ".#+------+#.",
        ".#-W----W-#.",
        ".#-W----W-#.",
        ".##------##.",
        "..########..",
        ".+###WW###+.",
        ".+###WW###+.",
        "..########..",
        "..##....##.."};
    private static final String[] FEET = {"..##....##..", "...##..##...", "....####....", "...##..##..."};

    static final String[][] MONSTERS = {
        {"..........", "..........", "...####...", ".########.", ".#W-##W-#.", "##W-##W-##", "##########", "##+####+##", "##########", ".########."},
        {".########.", "##########", "#--####--#", "#-W####W-#", "#--####--#", "####--####", ".########.", "..#-#-#-..", "..#-#-#-..", ".........."},
        {"...####...", "..######..", ".########.", ".#W-##W-#.", ".#W-##W-#.", ".########.", ".########.", ".########.", ".########.", ".#.##.##.."},
        {"..........", "#........#", "##..##..##", "###.##.###", "##########", "##W-##W-##", ".########.", "..##--##..", "...#..#...", ".........."},
        {"#...##...#", ".#.####.#.", "..######..", "##W-##W-##", "..######..", "##########", "#.######.#", "#..####..#", ".#......#.", ".........."},
        {"...####...", ".########.", ".##WWWW##.", "##WW--WW##", "##WW--WW##", ".##WWWW##.", ".########.", "...####...", "..#.##.#..", ".........."},
        {"...####...", ".##W#####.", "####W##W##", "##W#######", "##########", "...++++...", "..+-++-+..", "..++++++..", "..++++++..", "...++++..."},
        {".########.", "##########", "#W-####W-#", "##########", "W-W-W-W-W-", "-W-W-W-W-W", "##########", "#++#WW#++#", "#++####++#", "##########"}};

    private Sprites() {}

    /** Draws a sprite standing on (cx, bottom). squash above 0 flattens it, below 0 stretches it. */
    static void draw(Canvas c, Paint p, String[] art, float cx, float bottom, float size, float squash,
                     int bright, int mid, int dark, int white) {
        int n = art.length;
        float w = size / n * (1 + squash * 0.35f), h = size / n * (1 - squash * 0.35f);
        for (int y = 0; y < n; y++) {
            String row = art[y];
            for (int x = 0; x < row.length(); x++) {
                char k = row.charAt(x);
                if (k == '.') continue;
                p.setColor(k == '#' ? bright : k == '+' ? mid : k == 'W' ? white : dark);
                float l = cx + (x - row.length() / 2f) * w, t = bottom - (n - y) * h;
                c.drawRect(l, t, l + w + 0.4f, t + h + 0.4f, p);
            }
        }
    }

    /** Tick, the guide. walk picks the step of the walking cycle; blink shuts the eyes. */
    static void tick(Canvas c, Paint p, float cx, float bottom, float size, float squash, int walk, boolean blink,
                     int bright, int mid, int dark, int white) {
        String[] art = TICK.clone();
        art[11] = FEET[walk & 3];
        if (blink) { art[4] = ".#--------#."; art[5] = ".#--------#."; }
        draw(c, p, art, cx, bottom, size, squash, bright, mid, dark, white);
    }
}
