package com.atom.firefly.config;

import com.atom.firefly.Constants;
import com.atom.firefly.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class FireflyConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "betterfireflies.json";

    private static FireflyConfig instance = new FireflyConfig();

    public boolean enableDynamicLight = true;
    public boolean enableParticles = true;
    public boolean enableSpawning = true;
    public int maxFireflies = 25;
    public int lightLevel = 9;
    public int spawnChance = 10;
    public float pulseSpeed = 1.0F;

    public static FireflyConfig get() {
        return instance;
    }

    public static void load() {
        Path configPath = Services.PLATFORM.getConfigDir().resolve(FILE_NAME);

        if (Files.exists(configPath)) {
            try (Reader reader = Files.newBufferedReader(configPath)) {
                FireflyConfig loaded = GSON.fromJson(reader, FireflyConfig.class);
                if (loaded != null) {
                    loaded.validate();
                    instance = loaded;
                }
            } catch (Exception e) {
                Constants.LOG.error("Failed to load {}, falling back to defaults.", FILE_NAME, e);
                instance = new FireflyConfig();
            }
        } else {
            save();
        }
    }

    public static void save() {
        Path configPath = Services.PLATFORM.getConfigDir().resolve(FILE_NAME);
        try {
            Files.createDirectories(configPath.getParent());
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            Constants.LOG.error("Failed to save {}.", FILE_NAME, e);
        }
    }

    private void validate() {
        this.maxFireflies = Mth.clamp(this.maxFireflies, 1, 200);
        this.lightLevel = Mth.clamp(this.lightLevel, 1, 15);
        this.spawnChance = Mth.clamp(this.spawnChance, 1, 1000);
        this.pulseSpeed = Mth.clamp(this.pulseSpeed, 0.0F, 5.0F);
    }
}