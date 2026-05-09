package org.mcbst.mixde;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

public final class Mixde extends JavaPlugin implements Listener, PluginMessageListener, CommandExecutor, TabCompleter {
    public static final String CHANNEL = "videoplayer:video";

    private static final String DATA_FILE = "videoplayer.dat";

    private ServerConfig config;
    private final Map<String, Map<String, VideoArea>> areas = new ConcurrentHashMap<>();
    private ScheduledTask tickTask;

    @Override
    public void onEnable() {
        loadState();
        Messenger messenger = Bukkit.getMessenger();
        messenger.registerIncomingPluginChannel(this, CHANNEL, this);
        messenger.registerOutgoingPluginChannel(this, CHANNEL);
        Bukkit.getPluginManager().registerEvents(this, this);
        if (getCommand("video") != null) {
            getCommand("video").setExecutor(this);
            getCommand("video").setTabCompleter(this);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            schedulePlayerTask(player, () -> sendConfig(player));
        }
        tickTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, task -> tick(), 1L, 1L);
        getLogger().info("VideoPlayer bridge enabled");
    }

    @Override
    public void onDisable() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        saveState();
        Messenger messenger = Bukkit.getMessenger();
        messenger.unregisterIncomingPluginChannel(this, CHANNEL, this);
        messenger.unregisterOutgoingPluginChannel(this, CHANNEL);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        schedulePlayerTask(event.getPlayer(), () -> sendConfig(event.getPlayer()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        for (Map<String, VideoArea> byWorld : areas.values()) {
            for (VideoArea area : byWorld.values()) {
                area.removePlayer(uuid);
            }
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || message.length == 0) {
            return;
        }
        try (PacketBuffer buf = PacketBuffer.read(message)) {
            int type = buf.readUnsignedByte();
            switch (type) {
                case PacketId.CONFIG -> buf.readString(16);
                case PacketId.REQUEST -> handleRequest(player, buf);
                case PacketId.SYNC -> handleSync(player, buf);
                case PacketId.CREATE_AREA -> handleCreateArea(player, buf);
                case PacketId.REMOVE_AREA -> handleRemoveArea(player, buf);
                case PacketId.CREATE_SCREEN -> handleCreateScreen(player, buf);
                case PacketId.REMOVE_SCREEN -> handleRemoveScreen(player, buf);
                case PacketId.SKIP -> handleSkip(player, buf);
                case PacketId.SKIP_PERCENT -> handleSkipPercent(player, buf);
                case PacketId.IDLE_PLAY -> handleRequest(player, buf);
                case PacketId.SET_UV -> handleSetUv(player, buf);
                case PacketId.OPEN_MENU -> {
                }
                case PacketId.SET_META -> handleSetMeta(player, buf);
                case PacketId.SET_CUSTOM_META -> handleSetCustomMeta(player, buf);
                case PacketId.SET_SCALE -> handleSetScale(player, buf);
                case PacketId.AUTO_SYNC -> handleAutoSync(player, buf);
                default -> getLogger().warning("Unknown packet type: " + type);
            }
            if (buf.remaining() > 0) {
                getLogger().warning("Remaining bytes after packet " + type + ": " + buf.remaining());
            }
        } catch (Exception e) {
            getLogger().warning("Failed to handle packet from " + player.getName() + ": " + e.getMessage());
        }
    }

    private void loadState() {
        Path file = getDataFolder().toPath().resolve(DATA_FILE);
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file)) {
                try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
                    ServerConfig loaded = new ServerConfig();
                    loaded.remoteControlName = readString(in);
                    loaded.remoteControlId = in.readFloat();
                    loaded.remoteControlRange = in.readFloat();
                    loaded.noControlRange = in.readFloat();
                    int areaCount = in.readInt();
                    loaded.areas = new ArrayList<>();
                    for (int i = 0; i < areaCount; i++) {
                        loaded.areas.add(readArea(in));
                    }
                    config = loaded;
                }
            }
        } catch (Exception e) {
            getLogger().warning("Failed to load persisted state: " + e.getMessage());
        }
        if (config == null) {
            config = new ServerConfig();
        }
        areas.clear();
        for (VideoArea area : config.areas) {
            area.afterLoad();
            areas.computeIfAbsent(area.world, k -> new ConcurrentHashMap<>()).put(area.name, area);
        }
    }

    private void saveState() {
        Path file = getDataFolder().toPath().resolve(DATA_FILE);
        try {
            Files.createDirectories(file.getParent());
            config.areas.clear();
            for (Map<String, VideoArea> byWorld : areas.values()) {
                config.areas.addAll(byWorld.values());
            }
            try (java.io.DataOutputStream out = new java.io.DataOutputStream(Files.newOutputStream(file))) {
                writeString(out, config.remoteControlName);
                out.writeFloat(config.remoteControlId);
                out.writeFloat(config.remoteControlRange);
                out.writeFloat(config.noControlRange);
                out.writeInt(config.areas.size());
                for (VideoArea area : config.areas) {
                    writeArea(out, area);
                }
            }
        } catch (Exception e) {
            getLogger().warning("Failed to save persisted state: " + e.getMessage());
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            schedulePlayerTask(player, () -> processPlayer(player));
        }
    }

    private void processPlayer(Player player) {
        String worldName = player.getWorld().getName();
        for (VideoArea area : areas.getOrDefault(worldName, Collections.emptyMap()).values()) {
            boolean inBounds = area.contains(player.getLocation());
            if (inBounds && area.addPlayer(player.getUniqueId())) {
                send(player, VideoPacket.createArea(area));
                if (!area.screens().isEmpty()) {
                    send(player, VideoPacket.createScreen(area, area.screens().toArray(new VideoScreen[0])));
                }
                send(player, VideoPacket.loadArea(area));
                send(player, VideoPacket.updatePlaylist(area));
                player.sendMessage("Entered video area " + area.name);
            } else if (!inBounds && area.removePlayer(player.getUniqueId())) {
                send(player, VideoPacket.unloadArea(area));
                send(player, VideoPacket.removeArea(area));
                player.sendMessage("Left video area " + area.name);
            }
        }
    }

    private void sendConfig(Player player) {
        send(player, VideoPacket.config(getDescription().getVersion(), config));
    }

    private void send(Player player, byte[] payload) {
        player.sendPluginMessage(this, CHANNEL, payload);
    }

    private void broadcastToArea(VideoArea area, byte[] payload) {
        for (UUID uuid : area.playerSet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                send(player, payload);
            }
        }
    }

    private void schedulePlayerTask(Player player, Runnable action) {
        if (player == null) {
            return;
        }
        EntityScheduler scheduler = player.getScheduler();
        scheduler.execute(this, action, () -> {
        }, 0L);
    }

    private VideoArea getRestrictedArea(Player player, String areaName) {
        VideoArea area = getArea(player.getWorld().getName(), areaName);
        return area != null && area.contains(player.getUniqueId()) ? area : null;
    }

    private VideoArea getArea(String world, String areaName) {
        Map<String, VideoArea> byWorld = areas.get(world);
        return byWorld == null ? null : byWorld.get(areaName);
    }

    private VideoArea removeArea(String world, String areaName) {
        Map<String, VideoArea> byWorld = areas.get(world);
        return byWorld == null ? null : byWorld.remove(areaName);
    }

    private void handleRequest(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(VideoScreen.MAX_NAME_LENGTH));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(VideoScreen.MAX_NAME_LENGTH));
        if (screen == null) {
            return;
        }
        VideoInfo info = VideoInfo.read(buf);
        boolean started = screen.enqueue(info);
        broadcastToArea(area, VideoPacket.request(screen, info));
        broadcastToArea(area, VideoPacket.updatePlaylist(area));
        if (started) {
            screen.touchStart();
        }
    }

    private void handleSync(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(VideoScreen.MAX_NAME_LENGTH));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(VideoScreen.MAX_NAME_LENGTH));
        if (screen == null || screen.currentPlaying() == null) {
            return;
        }
        send(player, VideoPacket.sync(screen, screen.getProgress()));
    }

    private void handleCreateArea(Player player, PacketBuffer buf) throws IOException {
        Vector3f a = buf.readVec3();
        Vector3f b = buf.readVec3();
        String name = buf.readString(32);
        VideoArea area = new VideoArea(a, b, name, player.getWorld().getName());
        areas.computeIfAbsent(area.world, k -> new ConcurrentHashMap<>()).put(area.name, area);
    }

    private void handleRemoveArea(Player player, PacketBuffer buf) throws IOException {
        String name = buf.readString(32);
        VideoArea area = removeArea(player.getWorld().getName(), name);
        if (area != null) {
            area.stop();
        }
    }

    private void handleCreateScreen(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getArea(player.getWorld().getName(), buf.readString(32));
        if (area == null) {
            return;
        }
        int count = buf.readUnsignedByte();
        for (int i = 0; i < count; i++) {
            VideoScreen screen = VideoScreen.read(buf, area);
            area.addScreen(screen);
        }
        broadcastToArea(area, VideoPacket.createScreen(area, area.screens().toArray(new VideoScreen[0])));
        broadcastToArea(area, VideoPacket.updatePlaylist(area));
    }

    private void handleRemoveScreen(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        String screenName = buf.readString(32);
        VideoScreen screen = area.removeScreen(screenName);
        if (screen != null) {
            broadcastToArea(area, VideoPacket.removeScreen(screen));
            broadcastToArea(area, VideoPacket.updatePlaylist(area));
        }
    }

    private void handleSkip(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        boolean force = buf.readBoolean();
        if (!force && !screen.voteSkip(player.getUniqueId(), area.players())) {
            return;
        }
        VideoInfo next = screen.skipCurrent();
        broadcastToArea(area, VideoPacket.skip(screen));
        broadcastToArea(area, VideoPacket.updatePlaylist(area));
        if (next != null) {
            broadcastToArea(area, VideoPacket.request(screen, next));
        }
    }

    private void handleSkipPercent(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        screen.setSkipPercent(buf.readFloat());
    }

    private void handleSetUv(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        screen.setUv(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        broadcastToArea(area, VideoPacket.setUv(screen));
    }

    private void handleSetMeta(Player player, PacketBuffer buf) throws IOException {
        int action = buf.readUnsignedByte();
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        int value = buf.readInt();
        switch (action) {
            case 0 -> screen.setMeta("mute", value);
            case 1 -> screen.setMeta("interactable", value);
            case 2 -> screen.setMeta("aspect", value);
            case 3 -> screen.setMeta("fov", value);
            case 4 -> screen.setMeta("autoSync", value);
            default -> {
            }
        }
        broadcastToArea(area, VideoPacket.setMeta(screen, action, value));
    }

    private void handleSetCustomMeta(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        String key = buf.readString(32);
        int value = buf.readInt();
        boolean remove = buf.readBoolean();
        if (remove) {
            screen.removeMeta(key);
        } else {
            screen.setMeta(key, value);
        }
        broadcastToArea(area, VideoPacket.setCustomMeta(screen, key, value, remove));
    }

    private void handleSetScale(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null) {
            return;
        }
        boolean fill = buf.readBoolean();
        float scaleX = buf.readFloat();
        float scaleY = buf.readFloat();
        screen.setScale(fill, scaleX, scaleY);
        broadcastToArea(area, VideoPacket.setScale(screen));
    }

    private void handleAutoSync(Player player, PacketBuffer buf) throws IOException {
        VideoArea area = getRestrictedArea(player, buf.readString(32));
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(buf.readString(32));
        if (screen == null || screen.currentPlaying() == null) {
            return;
        }
        long clientTime = buf.readLong();
        send(player, VideoPacket.autoSync(screen, clientTime, screen.getProgress()));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is player only.");
            return true;
        }
        if (args.length == 0) {
            player.sendMessage("/video area|screen|play|skip");
            return true;
        }
        try {
            switch (args[0].toLowerCase()) {
                case "area" -> handleAreaCommand(player, args);
                case "screen" -> handleScreenCommand(player, args);
                case "play" -> handlePlayCommand(player, args);
                case "skip" -> handleSkipCommand(player, args);
                default -> player.sendMessage("Unknown subcommand.");
            }
        } catch (Exception e) {
            player.sendMessage("Command failed: " + e.getMessage());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }

    private void handleAreaCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("/video area create|remove");
            return;
        }
        if ("create".equalsIgnoreCase(args[1])) {
            if (args.length < 9) {
                player.sendMessage("/video area create <x1> <y1> <z1> <x2> <y2> <z2> <name>");
                return;
            }
            Vector3f a = new Vector3f(Float.parseFloat(args[2]), Float.parseFloat(args[3]), Float.parseFloat(args[4]));
            Vector3f b = new Vector3f(Float.parseFloat(args[5]), Float.parseFloat(args[6]), Float.parseFloat(args[7]));
            String name = join(args, 8);
            VideoArea area = new VideoArea(a, b, name, player.getWorld().getName());
            areas.computeIfAbsent(area.world, k -> new ConcurrentHashMap<>()).put(area.name, area);
        } else if ("remove".equalsIgnoreCase(args[1])) {
            if (args.length < 3) {
                player.sendMessage("/video area remove <name>");
                return;
            }
            VideoArea area = removeArea(player.getWorld().getName(), join(args, 2));
            if (area != null) {
                area.stop();
            }
        }
    }

    private void handleScreenCommand(Player player, String[] args) throws IOException {
        if (args.length < 2) {
            player.sendMessage("/video screen create|remove");
            return;
        }
        if ("create".equalsIgnoreCase(args[1])) {
            if (args.length < 17) {
                player.sendMessage("/video screen create <area> <name> <x1> <y1> <z1> <x2> <y2> <z2> <x3> <y3> <z3> <x4> <y4> <z4> <source>");
                return;
            }
            VideoArea area = getArea(player.getWorld().getName(), args[2]);
            if (area == null) {
                return;
            }
            VideoScreen screen = new VideoScreen(
                    area,
                    args[3],
                    new Vector3f(Float.parseFloat(args[4]), Float.parseFloat(args[5]), Float.parseFloat(args[6])),
                    new Vector3f(Float.parseFloat(args[7]), Float.parseFloat(args[8]), Float.parseFloat(args[9])),
                    new Vector3f(Float.parseFloat(args[10]), Float.parseFloat(args[11]), Float.parseFloat(args[12])),
                    new Vector3f(Float.parseFloat(args[13]), Float.parseFloat(args[14]), Float.parseFloat(args[15])),
                    join(args, 16)
            );
            area.addScreen(screen);
            broadcastToArea(area, VideoPacket.createScreen(area, screen));
            broadcastToArea(area, VideoPacket.updatePlaylist(area));
        } else if ("remove".equalsIgnoreCase(args[1])) {
            if (args.length < 4) {
                player.sendMessage("/video screen remove <area> <name>");
                return;
            }
            VideoArea area = getArea(player.getWorld().getName(), args[2]);
            if (area == null) {
                return;
            }
            VideoScreen screen = area.removeScreen(join(args, 3));
            if (screen != null) {
                broadcastToArea(area, VideoPacket.removeScreen(screen));
                broadcastToArea(area, VideoPacket.updatePlaylist(area));
            }
        }
    }

    private void handlePlayCommand(Player player, String[] args) {
        if (args.length < 4) {
            player.sendMessage("/video play <area> <screen> <url>");
            return;
        }
        VideoArea area = getRestrictedArea(player, args[1]);
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(args[2]);
        if (screen == null) {
            return;
        }
        String url = join(args, 3);
        VideoInfo info = VideoInfo.direct(player.getName(), url, url);
        boolean started = screen.enqueue(info);
        broadcastToArea(area, VideoPacket.request(screen, info));
        broadcastToArea(area, VideoPacket.updatePlaylist(area));
        if (started) {
            screen.touchStart();
        }
    }

    private void handleSkipCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage("/video skip <area> <screen> [force]");
            return;
        }
        VideoArea area = getRestrictedArea(player, args[1]);
        if (area == null) {
            return;
        }
        VideoScreen screen = area.getScreen(args[2]);
        if (screen == null) {
            return;
        }
        boolean force = args.length > 3 && Boolean.parseBoolean(args[3]);
        if (!force && !screen.voteSkip(player.getUniqueId(), area.players())) {
            return;
        }
        VideoInfo next = screen.skipCurrent();
        broadcastToArea(area, VideoPacket.skip(screen));
        broadcastToArea(area, VideoPacket.updatePlaylist(area));
        if (next != null) {
            broadcastToArea(area, VideoPacket.request(screen, next));
        }
    }

    private static String join(String[] args, int from) {
        StringBuilder builder = new StringBuilder();
        for (int i = from; i < args.length; i++) {
            if (i > from) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }

    private static String readString(DataInputStream in) throws IOException {
        int len = in.readUnsignedShort();
        byte[] bytes = new byte[len];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writeString(java.io.DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.writeShort(bytes.length);
        out.write(bytes);
    }

    private static VideoArea readArea(DataInputStream in) throws IOException {
        Vector3f min = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
        Vector3f max = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
        String name = readString(in);
        String world = readString(in);
        VideoArea area = new VideoArea(min, max, name, world);
        int screenCount = in.readInt();
        for (int i = 0; i < screenCount; i++) {
            area.addScreen(readScreen(in, area));
        }
        return area;
    }

    private static void writeArea(java.io.DataOutputStream out, VideoArea area) throws IOException {
        writeVector(out, area.min());
        writeVector(out, area.max());
        writeString(out, area.name);
        writeString(out, area.world);
        out.writeInt(area.screens().size());
        for (VideoScreen screen : area.screens()) {
            writeScreen(out, screen);
        }
    }

    private static VideoScreen readScreen(DataInputStream in, VideoArea area) throws IOException {
        String name = readString(in);
        Vector3f p1 = readVector(in);
        Vector3f p2 = readVector(in);
        Vector3f p3 = readVector(in);
        Vector3f p4 = readVector(in);
        String source = readString(in);
        VideoScreen screen = new VideoScreen(area, name, p1, p2, p3, p4, source);
        screen.setUv(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
        screen.setScale(in.readBoolean(), in.readFloat(), in.readFloat());
        int metaSize = in.readUnsignedByte();
        for (int i = 0; i < metaSize; i++) {
            screen.setMeta(readString(in), in.readInt());
        }
        return screen;
    }

    private static void writeScreen(java.io.DataOutputStream out, VideoScreen screen) throws IOException {
        writeString(out, screen.name());
        writeVector(out, screen.p1());
        writeVector(out, screen.p2());
        writeVector(out, screen.p3());
        writeVector(out, screen.p4());
        writeString(out, screen.source());
        out.writeFloat(screen.u1());
        out.writeFloat(screen.v1());
        out.writeFloat(screen.u2());
        out.writeFloat(screen.v2());
        out.writeBoolean(screen.fill());
        out.writeFloat(screen.scaleX());
        out.writeFloat(screen.scaleY());
        Map<String, Integer> meta = screen.meta();
        out.writeByte(meta.size());
        for (Map.Entry<String, Integer> entry : meta.entrySet()) {
            writeString(out, entry.getKey());
            out.writeInt(entry.getValue());
        }
    }

    private static Vector3f readVector(DataInputStream in) throws IOException {
        return new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
    }

    private static void writeVector(java.io.DataOutputStream out, Vector3f vector) throws IOException {
        out.writeFloat(vector.x());
        out.writeFloat(vector.y());
        out.writeFloat(vector.z());
    }
}
