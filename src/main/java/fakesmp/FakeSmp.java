package fakesmp;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class FakeSmp implements ModInitializer {
    // Read by the client to draw the balance (single player only)
    public static volatile String hud;

    // Default prices from donutmarket.cc/quick-buy, 27 Dec 2026
    private static final Map<String, Double> P = new HashMap<>();
    static {
        P.put("elytra", 710e6);
        P.put("netherite_block", 180e6);
        P.put("dragon_head", 178e6);
        P.put("netherite_ingot", 19.8e6);
        P.put("netherite_boots", 19.8e6);
        P.put("netherite_leggings", 18.5e6);
        P.put("netherite_chestplate", 18.3e6);
        P.put("netherite_pickaxe", 16.2e6);
        P.put("netherite_sword", 15.4e6);
        P.put("netherite_helmet", 15.2e6);
        P.put("ancient_debris", 10.5e6);
        P.put("gilded_blackstone", 8.5e6);
        P.put("netherite_scrap", 8e6);
        P.put("mace", 7.5e6);
        P.put("heavy_core", 7.2e6);
        P.put("netherite_axe", 3e6);
        P.put("enchanted_golden_apple", 3e6);
        P.put("piglin_head", 1.8e6);
        P.put("wet_sponge", 1.7e6);
        P.put("sponge", 1.6e6);
        P.put("deepslate_emerald_ore", 1.6e6);
        P.put("trident", 997e3);
        P.put("creeper_head", 856e3);
        P.put("skeleton_skull", 777e3);
        P.put("zombie_head", 741e3);
        P.put("ominous_trial_key", 511e3);
        P.put("heart_of_the_sea", 457e3);
        P.put("conduit", 420e3);
        P.put("echo_shard", 226e3);
        P.put("diamond_shovel", 203e3);
        P.put("diamond_ore", 178e3);
        P.put("dragon_breath", 167e3);
        P.put("beacon", 147e3);
        P.put("nether_star", 140e3);
        P.put("honeycomb", 136e3);
        P.put("respawn_anchor", 120e3);
        P.put("sniffer_egg", 111e3);
        P.put("diamond_block", 99.7e3);
        P.put("rabbit_foot", 96.9e3);
        P.put("turtle_scute", 81.5e3);
        P.put("diamond_axe", 76.7e3);
        P.put("diamond_pickaxe", 74.8e3);
        P.put("diamond_sword", 71.4e3);
        P.put("diamond_leggings", 62.2e3);
        P.put("wither_skeleton_skull", 61.3e3);
        P.put("sea_lantern", 52.9e3);
        P.put("breeze_rod", 41.5e3);
        P.put("netherite_upgrade_smithing_template", 40.1e3);
        P.put("diamond_helmet", 39.9e3);
        P.put("iron_block", 37.8e3);
        P.put("golden_apple", 24.2e3);
        P.put("gold_block", 22.9e3);
        P.put("diamond_chestplate", 20.4e3);
        P.put("experience_bottle", 20e3);
        P.put("end_crystal", 18.3e3);
        P.put("emerald_block", 18e3);
        P.put("golden_carrot", 17.7e3);
        P.put("diamond", 15.7e3);
        P.put("shulker_box", 12.7e3);
        P.put("diamond_boots", 12.7e3);
        P.put("firework_rocket", 11.9e3);
        P.put("shulker_shell", 10.9e3);
        P.put("totem_of_undying", 14e3);
        P.put("gold_ingot", 5.3e3);
        P.put("iron_ingot", 4.9e3);
        P.put("emerald", 3.5e3);
        P.put("obsidian", 1.9e3);
        P.put("ender_pearl", 1e3);
        P.put("sugar_cane", 1.3e3);
        P.put("diamond_spear", 76.5e3);
        P.put("netherite_spear", 14.9e6);
    }

    private final Properties save = new Properties();
    private MinecraftServer server;
    private ServerPlayer traveller;
    private String destination;
    private double startX, startY, startZ;
    private int ticks;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            save.clear();
            if (Files.exists(file())) {
                try (Reader in = Files.newBufferedReader(file())) {
                    save.load(in);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            refresh();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            hud = null;
            traveller = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> tickTeleport());

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            dispatcher.register(plain("sell", this::openSell));
            dispatcher.register(plain("bal", p -> say(p, "\u00a7aYour balance: \u00a7f$" + format(balance()))));
            dispatcher.register(plain("worth", p -> {
                ItemStack held = p.getMainHandItem();
                double price = price(held);
                say(p, "\u00a7aWorth: \u00a7f$" + format(price) + " each, $" + format(price * held.getCount()) + " for this stack");
            }));
            dispatcher.register(plain("rtp", p -> rtp(p, "minecraft:overworld", "5000"))
                .then(plain("overworld", p -> rtp(p, "minecraft:overworld", "5000")))
                .then(plain("nether", p -> rtp(p, "minecraft:the_nether", "2000 under 120")))
                .then(plain("end", p -> rtp(p, "minecraft:the_end", "80"))));
            dispatcher.register(Commands.literal("eco")
                .then(amount("set", (p, n) -> setBalance(n)))
                .then(amount("add", (p, n) -> setBalance(balance() + n)))
                .then(amount("take", (p, n) -> setBalance(balance() - n))));
            dispatcher.register(amount("setprice", (p, n) -> {
                ItemStack held = p.getMainHandItem();
                if (held.isEmpty()) {
                    say(p, "\u00a7cHold the item first");
                    return;
                }
                save.setProperty("price." + id(held), String.valueOf(n));
                store();
                say(p, "\u00a7a" + id(held) + " now sells for \u00a7f$" + format(n));
            }));
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> plain(String name, Consumer<ServerPlayer> action) {
        return Commands.literal(name).executes(ctx -> {
            action.accept(ctx.getSource().getPlayerOrException());
            return 1;
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> amount(String name, BiConsumer<ServerPlayer, Double> action) {
        return Commands.literal(name).then(Commands.argument("amount", StringArgumentType.word()).executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            String text = StringArgumentType.getString(ctx, "amount").toLowerCase();
            if (!text.matches("[0-9]*\\.?[0-9]+[kmbt]?")) {
                say(player, "\u00a7cUse a number like 500, 25k, 3.6m or 2b");
                return 0;
            }
            int unit = "kmbt".indexOf(text.charAt(text.length() - 1));
            double value = unit < 0 ? Double.parseDouble(text)
                : Double.parseDouble(text.substring(0, text.length() - 1)) * Math.pow(1000, unit + 1);
            action.accept(player, value);
            return 1;
        }));
    }

    private void openSell(ServerPlayer player) {
        SimpleContainer box = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider((syncId, inventory, p) ->
            new ChestMenu(MenuType.GENERIC_9x6, syncId, inventory, box, 6) {
                @Override
                public void removed(Player closer) {
                    super.removed(closer);
                    sell((ServerPlayer) closer, box);
                }
            }, Component.literal("Sell")));
    }

    private void sell(ServerPlayer player, SimpleContainer box) {
        double total = 0;
        int sold = 0;
        int returned = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack stack = box.removeItemNoUpdate(i);
            if (stack.isEmpty()) continue;
            ItemContainerContents inside = stack.get(DataComponents.CONTAINER);
            boolean filled = inside != null && !inside.equals(ItemContainerContents.EMPTY);
            if (filled || price(stack) <= 0) {
                returned += stack.getCount();
                player.getInventory().placeItemBackInInventory(stack);
            } else {
                total += price(stack) * stack.getCount();
                sold += stack.getCount();
            }
        }
        if (sold > 0) {
            setBalance(balance() + total);
            say(player, "\u00a7aYou sold \u00a7f" + sold + " \u00a7aitems for \u00a7f$" + format(total));
            actionbar(player, "+$" + format(total), "green");
            sound(player, "minecraft:entity.experience_orb.pickup");
        }
        if (returned > 0) say(player, "\u00a7c" + returned + " items could not be sold and were returned.");
    }

    private void rtp(ServerPlayer player, String dimension, String range) {
        if (traveller != null) return;
        traveller = player;
        destination = "execute in " + dimension + " run spreadplayers 0 0 0 " + range + " false " + player.getScoreboardName();
        startX = player.getX();
        startY = player.getY();
        startZ = player.getZ();
        ticks = 100;
    }

    private void tickTeleport() {
        if (traveller == null) return;
        double moved = Math.abs(traveller.getX() - startX) + Math.abs(traveller.getY() - startY) + Math.abs(traveller.getZ() - startZ);
        if (moved > 0.5) {
            actionbar(traveller, "Teleport cancelled, you moved", "red");
            traveller = null;
            return;
        }
        if (ticks > 0) {
            if (ticks % 20 == 0) {
                actionbar(traveller, "Teleporting in " + ticks / 20 + "s", "aqua");
                sound(traveller, "minecraft:block.note_block.pling");
            }
            ticks--;
            return;
        }
        run(destination);
        actionbar(traveller, "Teleported to a random location", "green");
        sound(traveller, "minecraft:entity.enderman.teleport");
        traveller = null;
    }

    private void run(String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private void actionbar(ServerPlayer player, String text, String color) {
        run("title " + player.getScoreboardName() + " actionbar {\"text\":\"" + text + "\",\"color\":\"" + color + "\"}");
    }

    private void sound(ServerPlayer player, String name) {
        String who = player.getScoreboardName();
        run("execute at " + who + " run playsound " + name + " master " + who);
    }

    private void say(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private double price(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String custom = save.getProperty("price." + id(stack));
        if (custom != null) return Double.parseDouble(custom);
        return P.getOrDefault(id(stack).replace("minecraft:", ""), 0.0);
    }

    private double balance() {
        return Double.parseDouble(save.getProperty("balance", "0"));
    }

    private void setBalance(double value) {
        save.setProperty("balance", String.valueOf(Math.max(0, value)));
        store();
        refresh();
    }

    private void refresh() {
        hud = "\u00a7a\u00a7l$ \u00a7r\u00a7f" + format(balance());
    }

    private Path file() {
        return server.getWorldPath(LevelResource.ROOT).resolve("fakesmp.properties");
    }

    private void store() {
        try (Writer out = Files.newBufferedWriter(file())) {
            save.store(out, "Fake SMP");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String format(double n) {
        String[] units = {"", "K", "M", "B", "T"};
        int u = 0;
        while (n >= 1000 && u < 4) {
            n /= 1000;
            u++;
        }
        double short1 = Math.floor(n * 10) / 10;
        String text = short1 == Math.floor(short1) ? String.valueOf((long) short1) : String.valueOf(short1);
        return text + units[u];
    }
}
