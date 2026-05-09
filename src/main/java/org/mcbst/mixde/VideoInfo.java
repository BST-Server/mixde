package org.mcbst.mixde;

import java.io.Serializable;

public record VideoInfo(
        String playerName,
        String name,
        String path,
        String rawPath,
        long expire,
        boolean seekable,
        String[] params
) implements Serializable {
    public static VideoInfo direct(String playerName, String name, String url) {
        return new VideoInfo(playerName, name, url, "", -1L, false, new String[0]);
    }

    public void write(PacketBuffer buf) {
        buf.writeString(playerName == null ? "" : playerName);
        buf.writeString(name == null ? "" : name);
        buf.writeString(path == null ? "" : path);
        buf.writeString(rawPath == null ? "" : rawPath);
        buf.writeLong(expire);
        buf.writeBoolean(seekable);
        buf.writeByte(params == null ? 0 : params.length);
        if (params != null) {
            for (String param : params) {
                buf.writeString(param);
            }
        }
    }

    public static VideoInfo read(PacketBuffer buf) throws java.io.IOException {
        String playerName = buf.readString(256);
        String name = buf.readString(256);
        String path = buf.readString(1024);
        String rawPath = buf.readString(1024);
        long expire = buf.readLong();
        boolean seekable = buf.readBoolean();
        int len = buf.readUnsignedByte();
        String[] params = new String[len];
        for (int i = 0; i < len; i++) {
            params[i] = buf.readString(256);
        }
        return new VideoInfo(playerName, name, path, rawPath, expire, seekable, params);
    }
}
