package com.novisvet.bees;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class BeekeeperMenu implements Listener {

    public enum Page {
        HONEY,
        TOOLS
    }

    public static final class MenuHolder implements InventoryHolder {
        private final Page page;

        public MenuHolder(Page page) {
            this.page = page;
        }

        public Page page() {
            return page;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private final BeekeeperItems items;

    public BeekeeperMenu(BeekeeperItems items) {
        this.items = items;
    }

    public void open(Player player, Page page) {
        String title = page == Page.HONEY
                ? "§6§lПасека — Сорта мёда (10)"
                : "§e§lПасека — Инструменты и крафты";
        Inventory inv = Bukkit.createInventory(new MenuHolder(page), 36, title);

        ItemStack filler = makePane(Material.YELLOW_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, filler);
        }

        if (page == Page.HONEY) {
            int[] slots = {10, 11, 12, 13, 14, 15, 16, 20, 22, 24};
            HoneyType[] types = HoneyType.values();
            for (int i = 0; i < types.length && i < slots.length; i++) {
                inv.setItem(slots[i], items.createHoneyBottle(types[i], 1));
            }
            inv.setItem(31, makeButton(Material.HONEYCOMB, "§eИнструменты, рамки и напитки →",
                    List.of("§7Нажмите, чтобы открыть список", "§7инструментов пчеловода и лакомств.")));
        } else {
            int[] slots = {10, 11, 12, 13, 14, 15, 16, 20, 22, 24};
            String[] toolIds = {
                    BeekeeperItems.ID_BEEKEEPER_HAT,
                    BeekeeperItems.ID_BEE_SMOKER,
                    BeekeeperItems.ID_BEE_NET,
                    BeekeeperItems.ID_HIVE_UPGRADE_T2,
                    BeekeeperItems.ID_HIVE_UPGRADE_T3,
                    BeekeeperItems.ID_ROYAL_JELLY,
                    BeekeeperItems.ID_BEESWAX,
                    BeekeeperItems.ID_HONEY_MEAD,
                    BeekeeperItems.ID_HONEY_TEA,
                    BeekeeperItems.ID_HONEY_GINGERBREAD
            };
            for (int i = 0; i < toolIds.length && i < slots.length; i++) {
                inv.setItem(slots[i], items.createById(toolIds[i], 1));
            }
            inv.setItem(31, makeButton(Material.HONEY_BOTTLE, "§6← Сорта мёда (10 видов)",
                    List.of("§7Вернуться к списку сортов мёда.")));
        }

        inv.setItem(27, makeButton(Material.BEEHIVE, "§aКак работает улучшенная пасека?",
                List.of(
                        "§7• Сажайте нужные цветы в радиусе 6 блоков от улья",
                        "§7• Shift + ПКМ пустой рукой по улью — осмотр сорта",
                        "§7• Ур. 2 и 3 работают даже зимой в снегопад!",
                        "§7• Все рецепты уже открыты в Книге рецептов."
                )));

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getRawSlot() == 31) {
            open(player, holder.page() == Page.HONEY ? Page.TOOLS : Page.HONEY);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack makePane(Material mat, String name) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static ItemStack makeButton(Material mat, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
