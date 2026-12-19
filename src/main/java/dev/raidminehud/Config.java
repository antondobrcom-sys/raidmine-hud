package dev.raidminehud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Настройки мода. Лежат в config/raidmine-hud.json, правятся руками, применяются командой /rmhud reload.
 */
public class Config {

    /** Правило для сообщений сервера (ивенты, шахты, любые таймеры). */
    public static class EventRule {
        public String name;
        /** Регулярка, которая ищется в тексте системного сообщения. */
        public String regex;
        /** "event" или "mine" - просто метка для себя. */
        public String kind = "event";
        /** Сколько секунд держать метку на HUD. */
        public int lifetimeSeconds = 600;
        /** Если true - при срабатывании запускается отсчёт до следующего ивента. */
        public boolean startsIntervalTimer = true;
        /** Не создавать метку, пока в сообщении нет координат (нужно для общих правил). */
        public boolean requireCoords = false;
        public String color = "#FFFFFF";

        public EventRule() {}

        public EventRule(String name, String regex, String kind, int life, boolean timer, boolean requireCoords, String color) {
            this.name = name;
            this.regex = regex;
            this.kind = kind;
            this.lifetimeSeconds = life;
            this.startsIntervalTimer = timer;
            this.requireCoords = requireCoords;
            this.color = color;
        }
    }

    /** Правило для предметов (трапка, стан и т.д.): срабатывает при использовании предмета. */
    public static class ItemRule {
        public String name;
        /** Регулярка, которая ищется в названии предмета в руке. */
        public String regex;
        /** Радиус действия в блоках (0 - круг не рисуется). */
        public double radius = 0;
        /** Сколько секунд действует эффект. */
        public int durationSeconds = 0;
        /** Перезарядка в секундах. */
        public int cooldownSeconds = 0;
        public String color = "#FFFFFF";

        public ItemRule() {}

        public ItemRule(String name, String regex, double radius, int duration, int cooldown, String color) {
            this.name = name;
            this.regex = regex;
            this.radius = radius;
            this.durationSeconds = duration;
            this.cooldownSeconds = cooldown;
            this.color = color;
        }
    }

    public String _comment = "Значения трапок/стана и время жизни ивентов - ПРИМЕРНЫЕ, сверь с игрой и поправь. "
            + "Интервал ивентов 35-65 минут взят из анонса RaidMine (ускоряется через /invest).";

    public boolean hudEnabled = true;
    public boolean drawWorldMarkers = true;
    public boolean logChat = false;
    public int hudX = 6;
    public int hudY = 6;
    public float hudScale = 1.0f;

    /** Ивенты на RaidMine появляются раз в 35-65 минут (по заявлению сервера). */
    public int eventIntervalMinSec = 35 * 60;
    public int eventIntervalMaxSec = 65 * 60;

    public List<EventRule> events = defaultEvents();
    public List<ItemRule> items = defaultItems();

    public static List<EventRule> defaultEvents() {
        List<EventRule> l = new ArrayList<>();
        // ВАЖНО: в Java \w не видит кириллицу, поэтому везде \p{L}.
        l.add(new EventRule("Смертельная шахта", "(?iu)смертельн\\p{L}*\\s+шахт\\p{L}*", "mine", 900, true, false, "#FF5555"));
        l.add(new EventRule("Кладбище", "(?iu)кладбищ", "event", 900, true, false, "#B388FF"));
        l.add(new EventRule("Метеорит", "(?iu)метеорит", "event", 600, true, false, "#FFAA00"));
        l.add(new EventRule("Ивент", "(?iu)ивент", "event", 600, true, true, "#55FFFF"));
        return l;
    }

    public static List<ItemRule> defaultItems() {
        List<ItemRule> l = new ArrayList<>();
        // Радиус 3.5 = трапка 7x7 вокруг игрока. Цифры примерные - проверь на сервере.
        l.add(new ItemRule("Трапка", "(?iu)трапк", 3.5, 30, 25, "#FF8844"));
        l.add(new ItemRule("Стан", "(?iu)(^|[^\\p{L}])стан([^\\p{L}]|$)", 5.0, 3, 15, "#FFDD33"));
        return l;
    }

    // ---------------------------------------------------------------- load/save

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("raidmine-hud.json");
    }

    public static Config load() {
        Path p = path();
        Config cfg = null;
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                cfg = GSON.fromJson(r, Config.class);
            } catch (Exception e) {
                System.err.println("[RaidMineHud] Не удалось прочитать конфиг, беру настройки по умолчанию: " + e);
            }
        }
        if (cfg == null) {
            cfg = new Config();
            cfg.save();
        }
        if (cfg.events == null) cfg.events = defaultEvents();
        if (cfg.items == null) cfg.items = defaultItems();
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(path().getParent());
            try (Writer w = Files.newBufferedWriter(path(), StandardCharsets.UTF_8)) {
                GSON.toJson(this, w);
            }
        } catch (IOException e) {
            System.err.println("[RaidMineHud] Не удалось сохранить конфиг: " + e);
        }
    }

    public static int parseColor(String s, int fallback) {
        try {
            String h = s.startsWith("#") ? s.substring(1) : s;
            return 0xFF000000 | Integer.parseInt(h, 16);
        } catch (Exception e) {
            return fallback;
        }
    }
}
