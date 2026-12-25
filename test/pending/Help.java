package app.monogrid;
final class Help { static String control(int track, int param) { return "What " + (track < 0 ? Params.MASTER_NAME[param] : Params.NAME[param]) + " does, in plain words for somebody who never saw a synth."; } }
