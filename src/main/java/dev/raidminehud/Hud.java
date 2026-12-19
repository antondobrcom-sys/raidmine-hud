package dev.raidminehud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class Hud {

    private record Line(String text, int color, double frac) {}

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private Hud() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        Config cfg = RaidMineHud.config;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (cfg == null || !cfg.hudEnabled || mc.player == null || mc.options.hudHidden) return;

        Tracker t = RaidMineHud.TRACKER;
        long now = System.currentTimeMillis();
        List<Line> lines = new ArrayList<>();

        String next = t.nextEventText(now, cfg);
        lines.add(new Line(next != null ? next : "Ивенты: жду сообщение сервера (или /rmhud spawned)",
                0xFFE0E0E0, -1));

        Vec3d pp = mc.player.getPos();
        float yaw = mc.player.getYaw();

        for (int i = t.markers.size() - 1; i >= 0; i--) {
            Tracker.Marker m = t.markers.get(i);
            long remaining = Math.max(0, (m.expiresMs - now) / 1000);
            double total = Math.max(1, (m.expiresMs - m.spawnMs) / 1000.0);
            StringBuilder sb = new StringBuilder(m.name);
            if (m.pos != null) {
                double dx = m.pos.x - pp.x;
                double dz = m.pos.z - pp.z;
                double dist = m.horizontalOnly()
                        ? Math.sqrt(dx * dx + dz * dz)
                        : Math.sqrt(dx * dx + (m.pos.y - pp.y) * (m.pos.y - pp.y) + dz * dz);
                double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
                double rel = MathHelper.wrapDegrees(targetYaw - yaw);
                int idx = ((int) Math.round(rel / 45.0) + 8) % 8;
                sb.append("  ").append(ARROWS[idx]).append(' ').append((int) dist).append(" м");
                sb.append("  [").append((int) Math.floor(m.pos.x)).append(' ');
                if (!m.horizontalOnly()) sb.append((int) Math.floor(m.pos.y)).append(' ');
                sb.append((int) Math.floor(m.pos.z)).append(']');
            } else {
                sb.append("  (координат нет)");
            }
            sb.append("  ").append(Tracker.fmt(remaining));
            lines.add(new Line(sb.toString(), m.color, remaining / total));
        }

        for (Tracker.Effect e : t.effects) {
            long remaining = Math.max(0, (e.endMs - now) / 1000);
            double total = Math.max(1, (e.endMs - e.startMs) / 1000.0);
            lines.add(new Line(e.name + " активна: " + remaining + " с, радиус " + trim(e.radius) + " бл.",
                    e.color, remaining / total));
        }
        for (Tracker.Cooldown c : t.cooldowns.values()) {
            long remaining = Math.max(0, (c.endMs - now + 999) / 1000);
            double total = Math.max(1, (c.endMs - c.startMs) / 1000.0);
            lines.add(new Line(c.name + " КД: " + remaining + " с", 0xFFFF7777, remaining / total));
        }

        TextRenderer tr = mc.textRenderer;
        final int pad = 3;
        final int lineH = 11;
        int w = 0;
        for (Line l : lines) w = Math.max(w, tr.getWidth(l.text()));
        int h = lines.size() * lineH + pad * 2 - 1;

        MatrixStack ms = ctx.getMatrices();
        ms.push();
        float s = cfg.hudScale <= 0 ? 1f : cfg.hudScale;
        ms.scale(s, s, 1f);

        int x = cfg.hudX;
        int y = cfg.hudY;
        ctx.fill(x, y, x + w + pad * 2, y + h, 0x90000000);
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            int ty = y + pad + i * lineH;
            ctx.drawTextWithShadow(tr, l.text(), x + pad, ty, l.color());
            if (l.frac() >= 0) {
                int bw = (int) Math.round(w * Math.min(1.0, l.frac()));
                ctx.fill(x + pad, ty + 9, x + pad + bw, ty + 10, l.color());
            }
        }
        ms.pop();
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }
}
