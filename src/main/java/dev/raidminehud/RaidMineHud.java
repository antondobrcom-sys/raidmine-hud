package dev.raidminehud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import java.util.regex.Pattern;

public class RaidMineHud implements ClientModInitializer {

    public static final String MOD_ID = "raidminehud";
    public static final Tracker TRACKER = new Tracker();
    public static Config config;

    private static KeyBinding toggleKey;

    /** Что попадает в лог, когда включён /rmhud log - чтобы подогнать регулярки под реальные сообщения сервера. */
    private static final Pattern LOG_FILTER = Pattern.compile(
            "(?iu)ивент|шахт|трап|стан|метеор|кладбищ|координат|event|mine|[xX]\\s*[:=]\\s*-?\\d");

    @Override
    public void onInitializeClient() {
        config = Config.load();
        TRACKER.reload(config);

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.raidminehud.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "category.raidminehud"));

        // Системные сообщения сервера (сюда обычно приходят объявления ивентов).
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            String text = message.getString();
            logLine(overlay ? "[actionbar] " : "[system] ", text);
            if (!overlay) TRACKER.onMessage(text);
        });
        // Обычный чат игроков - только пишем в лог, ивенты из него не разбираем.
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) ->
                logLine("[chat] ", message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                config.hudEnabled = !config.hudEnabled;
                config.save();
            }
            TRACKER.tick();
        });

        // Использование трапки/стана и т.п. самим игроком.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient) {
                var stack = player.getStackInHand(hand);
                if (!player.getItemCooldownManager().isCoolingDown(stack)) {
                    TRACKER.onItemUse(stack, player);
                }
            }
            return ActionResult.PASS;
        });

        HudRenderCallback.EVENT.register(Hud::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WorldMarkers::render);
        Commands.register();
    }

    private static void logLine(String prefix, String text) {
        if (config == null || !config.logChat) return;
        if (!LOG_FILTER.matcher(text).find()) return;
        Path p = FabricLoader.getInstance().getConfigDir().resolve("raidmine-hud-chatlog.txt");
        try {
            Files.writeString(p, LocalTime.now().withNano(0) + " " + prefix + text + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
