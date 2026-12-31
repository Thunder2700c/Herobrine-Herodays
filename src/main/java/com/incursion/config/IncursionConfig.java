package com.incursion.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class IncursionConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static IncursionConfig instance = new IncursionConfig();

    public List<String> target_herobrine_entity_ids = new ArrayList<>(List.of(
        "incursion:herobrine_prime"
    ));
    public float final_breath_hp_threshold = 2.0f;
    public int final_breath_levitate_ticks = 80;
    public int megawar_army_total_base = 120;
    public int megawar_army_per_extra_player = 35;
    public int max_concurrent_hostiles = 28;
    public double arena_leash_radius = 64.0;
    public boolean delete_temporary_arena_on_victory = false;
    public int distress_beacon_cooldown_ticks = 40;
    public int tactical_relay_cooldown_ticks = 200;

    public static IncursionConfig get() {
        return instance;
    }

    public static IncursionConfig load(Path configDir) {
        Path file = configDir.resolve("incursion.json");
        try {
            Files.createDirectories(configDir);
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    IncursionConfig loaded = GSON.fromJson(reader, IncursionConfig.class);
                    if (loaded != null) {
                        if (loaded.target_herobrine_entity_ids == null || loaded.target_herobrine_entity_ids.isEmpty()) {
                            loaded.target_herobrine_entity_ids = new ArrayList<>(List.of("incursion:herobrine_prime"));
                        }
                        loaded.final_breath_hp_threshold = Math.max(1.0f, loaded.final_breath_hp_threshold);
                        loaded.final_breath_levitate_ticks = Math.max(20, loaded.final_breath_levitate_ticks);
                        loaded.megawar_army_total_base = Math.max(12, loaded.megawar_army_total_base);
                        loaded.max_concurrent_hostiles = Math.max(8, Math.min(64, loaded.max_concurrent_hostiles));
                        loaded.arena_leash_radius = Math.max(24.0, loaded.arena_leash_radius);
                        instance = loaded;
                    }
                }
            }
            save(file, instance);
        } catch (IOException e) {
            System.err.println("[incursion] Failed to load config " + file + ": " + e.getMessage());
        }
        return instance;
    }

    private static void save(Path file, IncursionConfig config) throws IOException {
        try (Writer writer = Files.newBufferedWriter(file)) {
            GSON.toJson(config, writer);
        }
    }

    public boolean isTargetHerobrineId(String entityId) {
        for (String configured : target_herobrine_entity_ids) {
            if (configured != null && configured.equals(entityId)) {
                return true;
            }
        }
        return false;
    }
}
