package dev.raidminehud;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Рисует в мире круг радиуса действия трапки/стана и вертикальные метки ивентов/шахт. */
public final class WorldMarkers {

    private static final int SEGMENTS = 64;

    private WorldMarkers() {}

    public static void render(WorldRenderContext ctx) {
        Config cfg = RaidMineHud.config;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (cfg == null || !cfg.hudEnabled || !cfg.drawWorldMarkers || mc.player == null) return;

        Tracker t = RaidMineHud.TRACKER;
        if (t.effects.isEmpty() && t.markers.isEmpty()) return;

        MatrixStack ms = ctx.matrixStack();
        VertexConsumerProvider consumers = ctx.consumers();
        if (ms == null || consumers == null) return;

        Vec3d cam = ctx.camera().getPos();
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getLines());

        for (Tracker.Effect e : t.effects) {
            circle(vc, ms, cam, e.center, e.radius, 0.05, e.color);
            circle(vc, ms, cam, e.center, e.radius, 1.0, e.color);
        }

        double playerY = mc.player.getY();
        for (Tracker.Marker m : t.markers) {
            if (m.pos == null) continue;
            double y = Double.isNaN(m.pos.y) ? playerY : m.pos.y;
            Vec3d base = new Vec3d(m.pos.x, y, m.pos.z);
            circle(vc, ms, cam, base, 1.5, 0.05, m.color);
            line(vc, ms, cam, base.add(0, -20, 0), base.add(0, 80, 0), m.color);
        }

        if (consumers instanceof VertexConsumerProvider.Immediate imm) {
            imm.draw(RenderLayer.getLines());
        }
    }

    private static void circle(VertexConsumer vc, MatrixStack ms, Vec3d cam, Vec3d center, double r, double dy, int color) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a1 = 2 * Math.PI * i / SEGMENTS;
            double a2 = 2 * Math.PI * (i + 1) / SEGMENTS;
            Vec3d p1 = new Vec3d(center.x + Math.cos(a1) * r, center.y + dy, center.z + Math.sin(a1) * r);
            Vec3d p2 = new Vec3d(center.x + Math.cos(a2) * r, center.y + dy, center.z + Math.sin(a2) * r);
            line(vc, ms, cam, p1, p2, color);
        }
    }

    private static void line(VertexConsumer vc, MatrixStack ms, Vec3d cam, Vec3d a, Vec3d b, int color) {
        MatrixStack.Entry entry = ms.peek();
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;

        Vec3d d = b.subtract(a);
        double len = d.length();
        float nx = len == 0 ? 0 : (float) (d.x / len);
        float ny = len == 0 ? 1 : (float) (d.y / len);
        float nz = len == 0 ? 0 : (float) (d.z / len);

        vc.vertex(entry.getPositionMatrix(), (float) (a.x - cam.x), (float) (a.y - cam.y), (float) (a.z - cam.z))
                .color(red, green, blue, 220)
                .normal(entry, nx, ny, nz);
        vc.vertex(entry.getPositionMatrix(), (float) (b.x - cam.x), (float) (b.y - cam.y), (float) (b.z - cam.z))
                .color(red, green, blue, 220)
                .normal(entry, nx, ny, nz);
    }
}
