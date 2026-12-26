package com.example.ultimateupgrader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class UpgradeButtonConfig {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("ultimateupgrader-buttons.json");

    private static final int BUTTON_COUNT = 5;

    private static Setting[] settings = createDefaults();

    private UpgradeButtonConfig() {
    }

    public static final class Setting {
        public boolean percent;
        public double value;

        public Setting(boolean percent, double value) {
            this.percent = percent;
            this.value = value;
        }

        public Setting copy() {
            return new Setting(percent, value);
        }

        public double getMultiplier() {
            if (percent) {
                // 75% = 1.5x
                // 50% = 2.0x
                // 90% = 1.2x
                return 3.0 - value / 50.0;
            }

            return value;
        }

        public String getLabel() {
            return format(value) + (percent ? "%" : "x");
        }
    }

    private static final class ConfigData {
        public Setting[] buttons;
    }

    private static Setting[] createDefaults() {
        return new Setting[]{
                new Setting(true, 75),
                new Setting(true, 50),
                new Setting(false, 3),
                new Setting(false, 4),
                new Setting(false, 8)
        };
    }

    public static synchronized void load() {
        settings = createDefaults();

        if (!Files.exists(FILE)) {
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(FILE)) {
            ConfigData data = GSON.fromJson(reader, ConfigData.class);

            if (data == null || data.buttons == null
                    || data.buttons.length != BUTTON_COUNT) {
                save();
                return;
            }

            Setting[] loaded = new Setting[BUTTON_COUNT];

            for (int i = 0; i < BUTTON_COUNT; i++) {
                Setting setting = data.buttons[i];

                if (setting == null || !isValid(setting)) {
                    settings = createDefaults();
                    save();
                    return;
                }

                loaded[i] = setting.copy();
            }

            settings = loaded;

        } catch (Exception exception) {
            settings = createDefaults();
            save();
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());

            ConfigData data = new ConfigData();
            data.buttons = new Setting[BUTTON_COUNT];

            for (int i = 0; i < BUTTON_COUNT; i++) {
                data.buttons[i] = settings[i].copy();
            }

            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(data, writer);
            }

        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    public static synchronized Setting get(int index) {
        if (index < 0 || index >= BUTTON_COUNT) {
            return new Setting(false, 1.5);
        }

        return settings[index].copy();
    }

    public static synchronized boolean setAll(Setting[] newSettings) {
        if (newSettings == null || newSettings.length != BUTTON_COUNT) {
            return false;
        }

        for (Setting setting : newSettings) {
            if (setting == null || !isValid(setting)) {
                return false;
            }
        }

        Setting[] copy = new Setting[BUTTON_COUNT];

        for (int i = 0; i < BUTTON_COUNT; i++) {
            copy[i] = newSettings[i].copy();
        }

        settings = copy;
        save();

        return true;
    }

    public static boolean isValid(Setting setting) {
        if (setting == null || !Double.isFinite(setting.value)) {
            return false;
        }

        if (setting.percent) {
            return setting.value >= 1.0
                    && setting.value <= 90.0;
        }

        return setting.value >= 1.2
                && setting.value <= 100.0;
    }

    public static String format(double value) {
        if (value == Math.floor(value)) {
            return String.valueOf((int) value);
        }

        return String.format(java.util.Locale.ROOT, "%.2f", value)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }

    static {
        load();
    }
}
