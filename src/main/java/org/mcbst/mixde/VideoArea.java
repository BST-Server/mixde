package org.mcbst.mixde;

import org.bukkit.Location;

import java.io.Serializable;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ConcurrentHashMap;

public class VideoArea implements Serializable {
    private final Vector3f min;
    private final Vector3f max;
    public final String name;
    public final String world;
    private transient Set<UUID> players;
    private final List<VideoScreen> screens = new CopyOnWriteArrayList<>();

    public VideoArea(Vector3f a, Vector3f b, String name, String world) {
        this.min = new Vector3f(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()));
        this.max = new Vector3f(Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()));
        this.name = name;
        this.world = world;
        initTransient();
    }

    private void initTransient() {
        this.players = ConcurrentHashMap.newKeySet();
    }

    public void afterLoad() {
        if (players == null) {
            initTransient();
        }
        for (VideoScreen screen : screens) {
            screen.afterLoad(this);
        }
    }

    public Vector3f min() {
        return min;
    }

    public Vector3f max() {
        return max;
    }

    public List<VideoScreen> screens() {
        return screens;
    }

    public boolean contains(Location location) {
        return location.getWorld() != null
                && world.equals(location.getWorld().getName())
                && min.x() <= location.getX() && min.y() <= location.getY() && min.z() <= location.getZ()
                && max.x() >= location.getX() && max.y() >= location.getY() && max.z() >= location.getZ();
    }

    public boolean addPlayer(UUID uuid) {
        return players.add(uuid);
    }

    public boolean removePlayer(UUID uuid) {
        boolean removed = players.remove(uuid);
        if (removed) {
            for (VideoScreen screen : screens) {
                screen.removePlayer(uuid);
            }
        }
        return removed;
    }

    public boolean contains(UUID uuid) {
        return players.contains(uuid);
    }

    public int players() {
        return players.size();
    }

    public Set<UUID> playerSet() {
        return players;
    }

    public void addScreen(VideoScreen screen) {
        screen.afterLoad(this);
        screens.add(screen);
    }

    public VideoScreen getScreen(String screenName) {
        for (VideoScreen screen : screens) {
            if (screen.name().equals(screenName)) {
                return screen;
            }
        }
        return null;
    }

    public VideoScreen removeScreen(String screenName) {
        VideoScreen screen = getScreen(screenName);
        if (screen != null) {
            screens.remove(screen);
            screen.stop();
        }
        return screen;
    }

    public void stop() {
        for (VideoScreen screen : screens) {
            screen.stop();
        }
        players.clear();
    }

    public void writeBounds(PacketBuffer buf) {
        buf.writeVec3(min);
        buf.writeVec3(max);
        buf.writeString(name);
        buf.writeString(world);
    }
}
