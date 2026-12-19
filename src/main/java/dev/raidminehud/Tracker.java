package dev.raidminehud;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Хранит всё, что мод знает о происходящем: метки ивентов/шахт, активные эффекты предметов,
 * кулдауны и время последнего ивента. Данные берутся только из сообщений, которые сервер сам
 * присылает игроку, и из предметов, которые использует сам игрок.
 */
public final class Tracker {

    public static final class Marker {
        public final String name;
        public final String kind;
        public final long spawnMs;
        public final long expiresMs;
        public final int color;
        /** Может быть null (координат не было в сообщении). Если y неизвестен - y = NaN. */
        public Vec3d pos;

        Marker(String name, String kind, long spawnMs, long expiresMs, int color, Vec3d pos) {
            this.name = name;
            this.kind = kind;
            this.spawnMs = spawnMs;
            this.expiresMs = expiresMs;
            this.color = color;
            this.pos = pos;
        }

        public boolean horizontalOnly() {
            return pos != null && Double.isNaN(pos.y);
        }
    }

    public static final class Effect {
        public final String name;
        public final Vec3d center;
        public final double radius;
        public final long startMs;
        public final long endMs;
        public final int color;

        Effect(String name, Vec3d center, double radius, long startMs, long endMs, int color) {
            this.name = name;
            this.center = center;
            this.radius = radius;
            this.startMs = startMs;
            this.endMs = endMs;
            this.color = color;
        }
    }

    public static final class Cooldown {
        public final String name;
        public final long startMs;
        public final long endMs;
        public final int color;

        Cooldown(String name, long startMs, long endMs, int color) {
            this.name = name;
            this.startMs = startMs;
            this.endMs = endMs;
            this.color = color;
        }
    }

    private record CompiledEvent(Config.EventRule rule, Pattern pattern) {}
    private record CompiledItem(Config.ItemRule rule, Pattern pattern) {}

    public final List<Marker> markers = new ArrayList<>();
    public final List<Effect> effects = new ArrayList<>();
    public final Map<String, Cooldown> cooldowns = new LinkedHashMap<>();
    public long lastIntervalStartMs = 0;

    private final List<CompiledEvent> events = new ArrayList<>();
    private final List<CompiledItem> items = new ArrayList<>();

    private static final Pattern LABELED3 =
            Pattern.compile("[xX]\\s*[:=]?\\s*(-?\\d+)\\D+?[yY]\\s*[:=]?\\s*(-?\\d+)\\D+?[zZ]\\s*[:=]?\\s*(-?\\d+)");
    private static final Pattern LABELED2 =
            Pattern.compile("[xX]\\s*[:=]?\\s*(-?\\d+)\\D+?[zZ]\\s*[:=]?\\s*(-?\\d+)");
    private static final Pattern PLAIN3 =
            Pattern.compile("(-?\\d{1,6})[\\s,;/]+(-?\\d{1,3})[\\s,;/]+(-?\\d{1,6})");

    private static final long MERGE_WINDOW_MS = 10_000;

    // ---------------------------------------------------------------- config

    public void reload(Config cfg) {
        events.clear();
        items.clear();
        for (Config.EventRule r : cfg.events) {
            Pattern p = compile(r.regex, r.name);
            if (p != null) events.add(new CompiledEvent(r, p));
        }
        for (Config.ItemRule r : cfg.items) {
            Pattern p = compile(r.regex, r.name);
            if (p != null) items.add(new CompiledItem(r, p));
        }
    }

    private static Pattern compile(String regex, String name) {
        if (regex == null || regex.isEmpty()) return null;
        try {
            return Pattern.compile(regex);
        } catch (PatternSyntaxException e) {
            System.err.println("[RaidMineHud] Неверная регулярка у правила '" + name + "': " + e.getMessage());
            return null;
        }
    }

    // ---------------------------------------------------------------- messages

    /** Разбирает системное сообщение сервера. Возвращает true, если оно что-то изменило. */
    public boolean onMessage(String text) {
        long now = System.currentTimeMillis();
        Vec3d coords = parseCoords(text);

        for (CompiledEvent ce : events) {
            if (!ce.pattern().matcher(text).find()) continue;
            Config.EventRule r = ce.rule();
            if (r.requireCoords && coords == null) continue;

            Marker recent = findRecent(r.name, now);
            if (recent != null) {
                if (recent.pos == null && coords != null) recent.pos = coords;
                return true;
            }
            int life = r.lifetimeSeconds > 0 ? r.lifetimeSeconds : 600;
            markers.add(new Marker(r.name, r.kind, now, now + life * 1000L,
                    Config.parseColor(r.color, 0xFFFFFFFF), coords));
            if (r.startsIntervalTimer) lastIntervalStartMs = now;
            while (markers.size() > 12) markers.remove(0);
            return true;
        }

        // Координаты могли прийти отдельной строкой сразу после названия ивента.
        if (coords != null) {
            for (int i = markers.size() - 1; i >= 0; i--) {
                Marker m = markers.get(i);
                if (m.pos == null && now - m.spawnMs < MERGE_WINDOW_MS) {
                    m.pos = coords;
                    return true;
                }
            }
        }
        return false;
    }

    private Marker findRecent(String name, long now) {
        for (int i = markers.size() - 1; i >= 0; i--) {
            Marker m = markers.get(i);
            if (m.name.equals(name) && now - m.spawnMs < MERGE_WINDOW_MS) return m;
        }
        return null;
    }

    public static Vec3d parseCoords(String text) {
        Matcher m = LABELED3.matcher(text);
        if (m.find()) return new Vec3d(Integer.parseInt(m.group(1)) + 0.5, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) + 0.5);
        m = LABELED2.matcher(text);
        if (m.find()) return new Vec3d(Integer.parseInt(m.group(1)) + 0.5, Double.NaN, Integer.parseInt(m.group(2)) + 0.5);
        m = PLAIN3.matcher(text);
        if (m.find()) return new Vec3d(Integer.parseInt(m.group(1)) + 0.5, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) + 0.5);
        return null;
    }

    // ---------------------------------------------------------------- manual input

    public void addManual(String name, Vec3d pos, int lifetimeSeconds) {
        long now = System.currentTimeMillis();
        markers.add(new Marker(name, "event", now, now + lifetimeSeconds * 1000L, 0xFF55FFFF, pos));
    }

    public void markIntervalStart() {
        lastIntervalStartMs = System.currentTimeMillis();
    }

    public void clear() {
        markers.clear();
        effects.clear();
        cooldowns.clear();
        lastIntervalStartMs = 0;
    }

    // ---------------------------------------------------------------- items

    /** Вызывается, когда игрок использует предмет. Старт эффекта и кулдауна по правилам из конфига. */
    public void onItemUse(ItemStack stack, PlayerEntity player) {
        if (stack == null || stack.isEmpty()) return;
        String itemName = stack.getName().getString();
        long now = System.currentTimeMillis();

        for (CompiledItem ci : items) {
            if (!ci.pattern().matcher(itemName).find()) continue;
            Config.ItemRule r = ci.rule();

            Cooldown cd = cooldowns.get(r.name);
            if (cd != null && cd.endMs > now) return; // предмет ещё на перезарядке - использование не пройдёт

            int color = Config.parseColor(r.color, 0xFFFFFFFF);
            if (r.durationSeconds > 0 && r.radius > 0) {
                effects.add(new Effect(r.name, player.getPos(), r.radius, now, now + r.durationSeconds * 1000L, color));
            }
            if (r.cooldownSeconds > 0) {
                cooldowns.put(r.name, new Cooldown(r.name, now, now + r.cooldownSeconds * 1000L, color));
            }
            return;
        }
    }

    // ---------------------------------------------------------------- time

    public void tick() {
        long now = System.currentTimeMillis();
        markers.removeIf(m -> m.expiresMs <= now);
        effects.removeIf(e -> e.endMs <= now);
        cooldowns.values().removeIf(c -> c.endMs <= now);
    }

    public String nextEventText(long now, Config cfg) {
        if (lastIntervalStartMs == 0) return null;
        long elapsed = (now - lastIntervalStartMs) / 1000;
        long min = cfg.eventIntervalMinSec;
        long max = cfg.eventIntervalMaxSec;
        if (elapsed < min) return "След. ивент: через " + fmt(min - elapsed) + " - " + fmt(max - elapsed);
        if (elapsed < max) return "След. ивент: может быть в любой момент (до " + fmt(max - elapsed) + ")";
        return "След. ивент: задерживается на " + fmt(elapsed - max);
    }

    public static String fmt(long seconds) {
        if (seconds < 0) seconds = 0;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
