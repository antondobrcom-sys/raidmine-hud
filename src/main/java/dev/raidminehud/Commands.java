package dev.raidminehud;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public final class Commands {

    private Commands() {}

    private static void msg(CommandContext<FabricClientCommandSource> c, String s) {
        c.getSource().sendFeedback(Text.literal("[RaidMine HUD] " + s));
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("rmhud")

                        .then(ClientCommandManager.literal("toggle").executes(c -> {
                            Config cfg = RaidMineHud.config;
                            cfg.hudEnabled = !cfg.hudEnabled;
                            cfg.save();
                            msg(c, "HUD " + (cfg.hudEnabled ? "включён" : "выключен"));
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("world").executes(c -> {
                            Config cfg = RaidMineHud.config;
                            cfg.drawWorldMarkers = !cfg.drawWorldMarkers;
                            cfg.save();
                            msg(c, "Круги и метки в мире " + (cfg.drawWorldMarkers ? "включены" : "выключены"));
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("reload").executes(c -> {
                            RaidMineHud.config = Config.load();
                            RaidMineHud.TRACKER.reload(RaidMineHud.config);
                            msg(c, "Конфиг перезагружен: " + Config.path().getFileName());
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("clear").executes(c -> {
                            RaidMineHud.TRACKER.clear();
                            msg(c, "Метки, таймеры и кулдауны сброшены");
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("spawned").executes(c -> {
                            RaidMineHud.TRACKER.markIntervalStart();
                            msg(c, "Отсчёт до следующего ивента запущен вручную");
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("log").executes(c -> {
                            Config cfg = RaidMineHud.config;
                            cfg.logChat = !cfg.logChat;
                            cfg.save();
                            msg(c, "Лог сообщений " + (cfg.logChat ? "включён" : "выключен")
                                    + " (config/raidmine-hud-chatlog.txt)");
                            return 1;
                        }))

                        .then(ClientCommandManager.literal("test")
                                .then(ClientCommandManager.argument("text", StringArgumentType.greedyString())
                                        .executes(c -> {
                                            String text = StringArgumentType.getString(c, "text");
                                            boolean hit = RaidMineHud.TRACKER.onMessage(text);
                                            msg(c, hit ? "Сообщение распознано" : "Ни одно правило не сработало");
                                            return 1;
                                        })))

                        .then(ClientCommandManager.literal("add")
                                .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                        .then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
                                                .then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
                                                        .then(ClientCommandManager.argument("z", IntegerArgumentType.integer())
                                                                .executes(c -> {
                                                                    String name = StringArgumentType.getString(c, "name");
                                                                    int x = IntegerArgumentType.getInteger(c, "x");
                                                                    int y = IntegerArgumentType.getInteger(c, "y");
                                                                    int z = IntegerArgumentType.getInteger(c, "z");
                                                                    RaidMineHud.TRACKER.addManual(name, new Vec3d(x + 0.5, y, z + 0.5), 600);
                                                                    msg(c, "Метка добавлена: " + name + " " + x + " " + y + " " + z);
                                                                    return 1;
                                                                }))))))

                        .then(ClientCommandManager.literal("pos")
                                .then(ClientCommandManager.argument("x", IntegerArgumentType.integer(0))
                                        .then(ClientCommandManager.argument("y", IntegerArgumentType.integer(0))
                                                .executes(c -> {
                                                    Config cfg = RaidMineHud.config;
                                                    cfg.hudX = IntegerArgumentType.getInteger(c, "x");
                                                    cfg.hudY = IntegerArgumentType.getInteger(c, "y");
                                                    cfg.save();
                                                    msg(c, "Позиция HUD: " + cfg.hudX + ", " + cfg.hudY);
                                                    return 1;
                                                }))))

                        .then(ClientCommandManager.literal("scale")
                                .then(ClientCommandManager.argument("value", FloatArgumentType.floatArg(0.5f, 3f))
                                        .executes(c -> {
                                            Config cfg = RaidMineHud.config;
                                            cfg.hudScale = FloatArgumentType.getFloat(c, "value");
                                            cfg.save();
                                            msg(c, "Масштаб HUD: " + cfg.hudScale);
                                            return 1;
                                        })))
                ));
    }
}
