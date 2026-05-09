package org.mcbst.mixde;

public final class VideoPacket {
    private VideoPacket() {
    }

    public static byte[] config(String version, ServerConfig config) {
        PacketBuffer buf = PacketBuffer.write(PacketId.CONFIG);
        buf.writeString(version == null ? "" : version);
        buf.writeString(config.remoteControlName);
        buf.writeFloat(config.remoteControlId);
        buf.writeFloat(config.remoteControlRange);
        buf.writeFloat(config.noControlRange);
        return buf.toByteArray();
    }

    public static byte[] createArea(VideoArea area) {
        PacketBuffer buf = PacketBuffer.write(PacketId.CREATE_AREA);
        buf.writeString(area.name);
        area.writeBounds(buf);
        return buf.toByteArray();
    }

    public static byte[] removeArea(VideoArea area) {
        PacketBuffer buf = PacketBuffer.write(PacketId.REMOVE_AREA);
        buf.writeString(area.name);
        return buf.toByteArray();
    }

    public static byte[] createScreen(VideoArea area, VideoScreen... screens) {
        PacketBuffer buf = PacketBuffer.write(PacketId.CREATE_SCREEN);
        buf.writeString(area.name);
        buf.writeByte(screens.length);
        for (VideoScreen screen : screens) {
            screen.write(buf);
            buf.writeFloat(screen.u1());
            buf.writeFloat(screen.v1());
            buf.writeFloat(screen.u2());
            buf.writeFloat(screen.v2());
            buf.writeBoolean(screen.fill());
            buf.writeFloat(screen.scaleX());
            buf.writeFloat(screen.scaleY());
            screen.writeMeta(buf);
        }
        return buf.toByteArray();
    }

    public static byte[] removeScreen(VideoScreen screen) {
        PacketBuffer buf = PacketBuffer.write(PacketId.REMOVE_SCREEN);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        return buf.toByteArray();
    }

    public static byte[] loadArea(VideoArea area) {
        PacketBuffer buf = PacketBuffer.write(PacketId.LOAD_AREA);
        buf.writeString(area.name);
        for (VideoScreen screen : area.screens()) {
            VideoInfo current = screen.currentPlaying();
            if (current == null) {
                continue;
            }
            buf.writeString(screen.name());
            current.write(buf);
            buf.writeLong(screen.getProgress());
        }
        return buf.toByteArray();
    }

    public static byte[] unloadArea(VideoArea area) {
        PacketBuffer buf = PacketBuffer.write(PacketId.UNLOAD_AREA);
        buf.writeString(area.name);
        return buf.toByteArray();
    }

    public static byte[] updatePlaylist(VideoArea area) {
        PacketBuffer buf = PacketBuffer.write(PacketId.UPDATE_PLAYLIST);
        buf.writeString(area.name);
        buf.writeByte(area.screens().size());
        for (VideoScreen screen : area.screens()) {
            buf.writeString(screen.name());
            buf.writeByte(screen.playlist().size());
            for (VideoInfo info : screen.playlist()) {
                buf.writeString(info.playerName());
                buf.writeString(info.name());
            }
        }
        return buf.toByteArray();
    }

    public static byte[] request(VideoScreen screen, VideoInfo info) {
        PacketBuffer buf = PacketBuffer.write(PacketId.REQUEST);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        info.write(buf);
        return buf.toByteArray();
    }

    public static byte[] sync(VideoScreen screen, long progress) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SYNC);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeLong(progress);
        return buf.toByteArray();
    }

    public static byte[] skip(VideoScreen screen) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SKIP);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        return buf.toByteArray();
    }

    public static byte[] setUv(VideoScreen screen) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SET_UV);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeFloat(screen.u1());
        buf.writeFloat(screen.v1());
        buf.writeFloat(screen.u2());
        buf.writeFloat(screen.v2());
        return buf.toByteArray();
    }

    public static byte[] setMeta(VideoScreen screen, int action, int value) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SET_META);
        buf.writeByte(action);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeInt(value);
        return buf.toByteArray();
    }

    public static byte[] setCustomMeta(VideoScreen screen, String key, int value, boolean remove) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SET_CUSTOM_META);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeString(key);
        buf.writeInt(value);
        buf.writeBoolean(remove);
        return buf.toByteArray();
    }

    public static byte[] setScale(VideoScreen screen) {
        PacketBuffer buf = PacketBuffer.write(PacketId.SET_SCALE);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeBoolean(screen.fill());
        buf.writeFloat(screen.scaleX());
        buf.writeFloat(screen.scaleY());
        return buf.toByteArray();
    }

    public static byte[] autoSync(VideoScreen screen, long clientTime, long progress) {
        PacketBuffer buf = PacketBuffer.write(PacketId.AUTO_SYNC);
        buf.writeString(screen.area().name);
        buf.writeString(screen.name());
        buf.writeLong(clientTime);
        buf.writeLong(progress);
        return buf.toByteArray();
    }
}
