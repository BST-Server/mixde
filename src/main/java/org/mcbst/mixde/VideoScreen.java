package org.mcbst.mixde;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

public class VideoScreen implements Serializable {
    public static final int MAX_NAME_LENGTH = 32;

    private transient VideoArea area;
    private final String name;
    private final Vector3f p1;
    private final Vector3f p2;
    private final Vector3f p3;
    private final Vector3f p4;
    private final String source;
    private float u1 = 0f;
    private float v1 = 0f;
    private float u2 = 1f;
    private float v2 = 1f;
    private boolean fill;
    private float scaleX = 1f;
    private float scaleY = 1f;
    private float skipPercent = 0.5f;
    private Map<String, Integer> meta = new ConcurrentHashMap<>();
    private final ConcurrentLinkedDeque<VideoInfo> playlist = new ConcurrentLinkedDeque<>();
    private transient Set<UUID> skipped;
    private long startedAt = System.currentTimeMillis();

    public VideoScreen(VideoArea area, String name, Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4, String source) {
        this.area = area;
        this.name = name;
        this.p1 = p1;
        this.p2 = p2;
        this.p3 = p3;
        this.p4 = p4;
        this.source = source;
        initTransient();
    }

    private void initTransient() {
        this.skipped = ConcurrentHashMap.newKeySet();
    }

    public void afterLoad(VideoArea area) {
        this.area = area;
        if (skipped == null) {
            initTransient();
        }
        if (meta == null) {
            meta = new ConcurrentHashMap<>();
        }
    }

    public static VideoScreen read(PacketBuffer buf, VideoArea area) throws IOException {
        String name = buf.readString(MAX_NAME_LENGTH);
        Vector3f p1 = buf.readVec3();
        Vector3f p2 = buf.readVec3();
        Vector3f p3 = buf.readVec3();
        Vector3f p4 = buf.readVec3();
        String source = buf.readString(MAX_NAME_LENGTH);
        VideoScreen screen = new VideoScreen(area, name, p1, p2, p3, p4, source);
        screen.u1 = buf.readFloat();
        screen.v1 = buf.readFloat();
        screen.u2 = buf.readFloat();
        screen.v2 = buf.readFloat();
        screen.fill = buf.readBoolean();
        screen.scaleX = buf.readFloat();
        screen.scaleY = buf.readFloat();
        screen.readMeta(buf);
        return screen;
    }

    public void write(PacketBuffer buf) {
        buf.writeString(name);
        buf.writeVec3(p1);
        buf.writeVec3(p2);
        buf.writeVec3(p3);
        buf.writeVec3(p4);
        buf.writeString(source);
    }

    public void writeMeta(PacketBuffer buf) {
        buf.writeByte(meta.size());
        for (Map.Entry<String, Integer> entry : meta.entrySet()) {
            buf.writeString(entry.getKey());
            buf.writeInt(entry.getValue());
        }
    }

    public void readMeta(PacketBuffer buf) throws IOException {
        int size = buf.readUnsignedByte();
        meta = new ConcurrentHashMap<>();
        for (int i = 0; i < size; i++) {
            meta.put(buf.readString(32), buf.readInt());
        }
    }

    public VideoArea area() {
        return area;
    }

    public String name() {
        return name;
    }

    public Vector3f p1() {
        return p1;
    }

    public Vector3f p2() {
        return p2;
    }

    public Vector3f p3() {
        return p3;
    }

    public Vector3f p4() {
        return p4;
    }

    public String source() {
        return source;
    }

    public Map<String, Integer> meta() {
        return meta;
    }

    public float u1() {
        return u1;
    }

    public float v1() {
        return v1;
    }

    public float u2() {
        return u2;
    }

    public float v2() {
        return v2;
    }

    public boolean fill() {
        return fill;
    }

    public float scaleX() {
        return scaleX;
    }

    public float scaleY() {
        return scaleY;
    }

    public float skipPercent() {
        return skipPercent;
    }

    public void setUv(float u1, float v1, float u2, float v2) {
        this.u1 = u1;
        this.v1 = v1;
        this.u2 = u2;
        this.v2 = v2;
    }

    public void setScale(boolean fill, float scaleX, float scaleY) {
        this.fill = fill;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
    }

    public void setSkipPercent(float skipPercent) {
        this.skipPercent = skipPercent;
    }

    public void setMeta(String key, int value) {
        meta.put(key, value);
    }

    public void removeMeta(String key) {
        meta.remove(key);
    }

    public List<VideoInfo> playlist() {
        return new ArrayList<>(playlist);
    }

    public VideoInfo currentPlaying() {
        return playlist.peek();
    }

    public long getProgress() {
        return currentPlaying() == null ? -1L : Math.max(0L, System.currentTimeMillis() - startedAt);
    }

    public boolean enqueue(VideoInfo info) {
        boolean wasEmpty = playlist.isEmpty();
        playlist.offerLast(info);
        if (wasEmpty) {
            startedAt = System.currentTimeMillis();
        }
        return wasEmpty;
    }

    public void touchStart() {
        startedAt = System.currentTimeMillis();
    }

    public boolean voteSkip(UUID uuid, int players) {
        skipped.add(uuid);
        return skipped.size() > players * skipPercent;
    }

    public VideoInfo skipCurrent() {
        playlist.pollFirst();
        skipped.clear();
        startedAt = System.currentTimeMillis();
        return playlist.peekFirst();
    }

    public void removePlayer(UUID uuid) {
        skipped.remove(uuid);
    }

    public void stop() {
        playlist.clear();
        skipped.clear();
    }
}
