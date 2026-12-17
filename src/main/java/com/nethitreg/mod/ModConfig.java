package com.nethitreg.mod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModConfig {
    public static class State {
        public boolean hitDelayFix = true;
        public boolean critParticles = false;
        public boolean debugHud = true;
        public boolean qosPriority = true;
        public int activeIndex = 0;
        public List<RelayNode> relays = new ArrayList<>();
    }

    public static State state = new State();
    public static final List<RelayNode> NODES = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "NetHitReg-Pinger");
        t.setDaemon(true);
        return t;
    });
    private static File configFile;

    public static void load() {
        configFile = new File(Minecraft.getMinecraft().mcDataDir, "config/nethitreg.json");
        if (configFile.exists()) {
            try (Reader r = new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8)) {
                State loaded = GSON.fromJson(r, State.class);
                if (loaded != null) state = loaded;
            } catch (Exception ignored) {}
        }
        rebuildNodeList();
    }

    public static void save() {
        if (configFile == null) return;
        state.relays.clear();
        for (int i = 1; i < NODES.size(); i++) {
            state.relays.add(NODES.get(i));
        }
        try {
            configFile.getParentFile().mkdirs();
            try (Writer w = new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8)) {
                GSON.toJson(state, w);
            }
        } catch (Exception ignored) {}
    }

    private static void rebuildNodeList() {
        NODES.clear();
        NODES.add(new RelayNode("Direct Connection", "", 0, "", ""));
        if (state.relays != null) {
            for (RelayNode n : state.relays) {
                if (n != null && !n.isDirect()) NODES.add(n);
            }
        }
        if (state.activeIndex < 0 || state.activeIndex >= NODES.size()) {
            state.activeIndex = 0;
        }
    }

    public static RelayNode getActiveNode() {
        if (state.activeIndex < 0 || state.activeIndex >= NODES.size()) return NODES.get(0);
        return NODES.get(state.activeIndex);
    }

    public static void setActiveIndex(int idx) {
        if (idx >= 0 && idx < NODES.size()) {
            state.activeIndex = idx;
            save();
        }
    }

    public static void pingAll() {
        for (RelayNode node : NODES) {
            if (node.isDirect()) continue;
            node.ping = -1L;
            PING_POOL.submit(() -> {
                long start = System.nanoTime();
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(node.host, node.port), 1500);
                    node.ping = (System.nanoTime() - start) / 1_000_000L;
                } catch (Exception e) {
                    node.ping = -2L;
                }
            });
        }
    }
}