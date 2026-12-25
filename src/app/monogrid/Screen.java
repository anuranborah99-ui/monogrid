package app.monogrid;

/**
 * A page or a sheet. Drawn from scratch every frame through {@link Ui}, which remembers what can be touched and
 * reports back here. Positions are in dp. Ids are private to each screen.
 */
abstract class Screen {
    StudioView v;

    /** Draws inside the given box and registers what can be touched. */
    abstract void draw(Ui u, float l, float t, float r, float b);

    /** A tap on something registered with an id. a and b are the numbers given when it was registered. */
    void tap(int id, int a, int b, float x, float y) {}

    /** Held for a moment without moving. Return true if it did something; the finger's later movement is then ignored. */
    boolean hold(int id, int a, int b, float x, float y) { return false; }

    static final int DOWN = 0, MOVE = 1, UP = 2;

    /** Finger on something registered as a drag area. dx, dy: distance since the finger went down. finger: pointer id, for several at once. */
    void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {}

    /** Two fingers spread or pinched over a zoom area. */
    void zoom(int id, float factorX, float factorY, float x, float y) {}

    void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    /** True when what the sheet is about is gone, for example after an undo. The sheet then closes. */
    boolean stale() { return false; }

    /** The page came to the front, or a sheet opened. */
    void shown() {}

    /** The page or sheet went away. */
    void hidden() {}

    // ---- sheets only ----

    String title() { return ""; }

    /** Height the content wants, in dp. The sheet gets at most the screen. */
    float height(float width) { return 400; }

    /** True for sheets that scroll a part of themselves. Others scroll as a whole when they do not fit. */
    boolean scrolls() { return false; }

    /** Key for {@link Help}, or null when there is nothing to explain. */
    String help() { return null; }
}
