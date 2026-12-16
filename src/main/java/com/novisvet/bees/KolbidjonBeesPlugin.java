package com.novisvet.bees;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class KolbidjonBeesPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private BeekeeperItems items;
    private BeekeepingListener listener;
    private BeekeeperMenu menu;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.items = new BeekeeperItems(this);
        this.items.registerRecipes();
        this.listener = new BeekeepingListener(this, items);
        this.menu = new BeekeeperMenu(items);

        Bukkit.getPluginManager().registerEvents(listener, this);
        Bukkit.getPluginManager().registerEvents(menu, this);

        var cmd = getCommand("bees");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        long intervalTicks = Math.max(100L, getConfig().getLong("hive-tick-interval-seconds", 15L) * 20L);
        Bukkit.getScheduler().runTaskTimer(this, listener::tickLoadedHives, intervalTicks, intervalTicks);

        // Unlock recipes for already-online players (on reload)
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (var key : items.registeredRecipes()) {
                player.discoverRecipe(key);
            }
        }

        getLogger().info("KolbidjonBeesPlugin enabled: 10 honey types, 3 hive tiers, 10 tools & treats.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("guide") || args[0].equalsIgnoreCase("menu")) {
            if (sender instanceof Player player) {
                menu.open(player, BeekeeperMenu.Page.HONEY);
            } else {
                sender.sendMessage("Use /bees give <item|all> <player> or /bees info");
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "info" -> {
                sender.sendMessage("§6═════ Улучшенное пчеловодство (KolbidjonBees) ═════");
                sender.sendMessage("§e• 10 сортов мёда §7— зависят от цветов в радиусе 6 блоков вокруг улья.");
                sender.sendMessage("§e• Осмотр улья: §fShift + ПКМ §7пустой рукой по улью.");
                sender.sendMessage("§e• Апгрейд улья: §fМедовая рамка (Ур. 2) §7и §6Царская рамка (Ур. 3)§7.");
                sender.sendMessage("§e• Инструменты: §fШляпа пчеловода, Дымарь, Сачок для пчёл.");
                sender.sendMessage("§e• Напитки: §fМедовуха, Медовый чай (снимает дебаффы), Пряник.");
                sender.sendMessage("§7Откройте справочник: §a/bees");
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("kolbidjonbees.admin")) {
                    sender.sendMessage("§cНет прав.");
                    return true;
                }
                reloadConfig();
                sender.sendMessage("§a[Пасека] Конфигурация перезагружена.");
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("kolbidjonbees.admin")) {
                    sender.sendMessage("§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("§eИспользование: /bees give <id|all> [игрок] [кол-во]");
                    return true;
                }
                String targetId = args[1].toLowerCase(Locale.ROOT);
                Player target = null;
                int amount = 1;
                if (args.length >= 3) {
                    target = Bukkit.getPlayerExact(args[2]);
                    if (target == null) {
                        sender.sendMessage("§cИгрок не найден: " + args[2]);
                        return true;
                    }
                } else if (sender instanceof Player p) {
                    target = p;
                } else {
                    sender.sendMessage("§cУкажите игрока.");
                    return true;
                }
                if (args.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                    } catch (NumberFormatException ignored) {
                    }
                }

                if ("all".equals(targetId)) {
                    for (String id : BeekeeperItems.allModelIds()) {
                        ItemStack st = items.createById(id, 1);
                        if (st != null) {
                            target.getInventory().addItem(st);
                        }
                    }
                    sender.sendMessage("§a[Пасека] Выданы все 20 предметов пасечника игроку " + target.getName() + ".");
                    return true;
                }

                ItemStack stack = items.createById(targetId, amount);
                if (stack == null) {
                    sender.sendMessage("§cНеизвестный предмет: " + targetId);
                    return true;
                }
                target.getInventory().addItem(stack);
                sender.sendMessage("§a[Пасека] Выдано " + targetId + " ×" + amount + " игроку " + target.getName() + ".");
                return true;
            }
            default -> {
                sender.sendMessage("§eКоманды: /bees [guide|info|give|reload]");
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("guide", "info"));
            if (sender.hasPermission("kolbidjonbees.admin")) {
                subs.add("give");
                subs.add("reload");
            }
            return filterPrefix(subs, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("kolbidjonbees.admin")) {
            List<String> ids = new ArrayList<>();
            ids.add("all");
            ids.addAll(BeekeeperItems.allModelIds());
            return filterPrefix(ids, args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("kolbidjonbees.admin")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return filterPrefix(names, args[2]);
        }
        return List.of();
    }

    private static List<String> filterPrefix(List<String> options, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(opt);
            }
        }
        return out;
    }
}
