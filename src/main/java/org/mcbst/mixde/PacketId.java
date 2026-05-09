package org.mcbst.mixde;

public final class PacketId {
    public static final int CONFIG = 0;
    public static final int REQUEST = 1;
    public static final int SYNC = 2;
    public static final int CREATE_AREA = 3;
    public static final int REMOVE_AREA = 4;
    public static final int CREATE_SCREEN = 5;
    public static final int REMOVE_SCREEN = 6;
    public static final int LOAD_AREA = 7;
    public static final int UNLOAD_AREA = 8;
    public static final int UPDATE_PLAYLIST = 9;
    public static final int SKIP = 10;
    public static final int SKIP_PERCENT = 11;
    public static final int EXECUTE = 12;
    public static final int IDLE_PLAY = 13;
    public static final int SET_UV = 14;
    public static final int OPEN_MENU = 15;
    public static final int SET_META = 16;
    public static final int SET_CUSTOM_META = 17;
    public static final int SET_SCALE = 18;
    public static final int AUTO_SYNC = 19;

    private PacketId() {
    }
}
