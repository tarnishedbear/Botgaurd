package com.theossmp.botguard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.List;

public class BotGuard extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("bot") != null) {
            getCommand("bot").setExecutor(this);
            getCommand("bot").setTabCompleter(this);
        }
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            Player bot = getBotPlayer();
            if (bot != null) protectBot(bot);
        }, 40L, 40L);
    }

    private String getBotName() {
        return getConfig().getString("bot-name", "GuardianBot");
    }

    private boolean isBot(Object entity) {
        return entity instanceof Player p && p.getName().equalsIgnoreCase(getBotName());
    }

    private Player getBotPlayer() {
        return Bukkit.getPlayerExact(getBotName());
    }

    private void protectBot(Player bot) {
        if (getConfig().getBoolean("force-creative", true) && bot.getGameMode() != GameMode.CREATIVE) {
            bot.setGameMode(GameMode.CREATIVE);
        }
        bot.setInvulnerable(true);
        bot.setFoodLevel(20);
        bot.setSaturation(20f);
        bot.setFireTicks(0);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (isBot(event.getPlayer())) {
            protectBot(event.getPlayer());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (isBot(event.getPlayer())) {
            Bukkit.getScheduler().runTaskLater(this, () -> protectBot(event.getPlayer()), 1L);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onDamage(EntityDamageEvent event) {
        if (getConfig().getBoolean("block-damage", true) && isBot(event.getEntity())) {
            event.setCancelled(true);
            event.getEntity().setVelocity(new Vector(0, 0, 0));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (getConfig().getBoolean("block-damage", true) && isBot(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPotion(EntityPotionEffectEvent event) {
        if (getConfig().getBoolean("block-potions", true) && isBot(event.getEntity())) {
            if (event.getAction() == EntityPotionEffectEvent.Action.ADDED) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTarget(EntityTargetEvent event) {
        if (getConfig().getBoolean("block-targeting", true) && isBot(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("botguard.admin")) {
            sender.sendMessage(Component.text("OP only.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(Component.text("Usage: /bot <setname|tp|status|reload>", NamedTextColor.YELLOW));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "setname" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /bot setname <name>", NamedTextColor.RED));
                    return true;
                }
                getConfig().set("bot-name", args[1]);
                saveConfig();
                Player bot = getBotPlayer();
                if (bot != null) protectBot(bot);
                sender.sendMessage(Component.text("Protected bot set to: " + args[1], NamedTextColor.GREEN));
            }
            case "tp" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage(Component.text("Players only.", NamedTextColor.RED));
                    return true;
                }
                Player bot = getBotPlayer();
                if (bot == null) {
                    sender.sendMessage(Component.text(getBotName() + " is not online.", NamedTextColor.RED));
                    return true;
                }
                bot.teleport(p.getLocation());
                sender.sendMessage(Component.text("Teleported " + getBotName() + " to you.", NamedTextColor.GREEN));
            }
            case "status" -> {
                Player bot = getBotPlayer();
                String state = (bot != null) ? "ONLINE (" + bot.getGameMode() + ")" : "OFFLINE";
                sender.sendMessage(Component.text(getBotName() + ": " + state, NamedTextColor.GOLD));
            }
            case "reload" -> {
                reloadConfig();
                sender.sendMessage(Component.text("BotGuard config reloaded.", NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Unknown subcommand.", NamedTextColor.RED));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("botguard.admin")) {
            return List.of("setname", "tp", "status", "reload").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
