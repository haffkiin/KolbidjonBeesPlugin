package com.novisvet.bees;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class BeekeeperItems {

    public static final String MODEL_NAMESPACE = "kolbidjon";

    public static final String ID_BEEKEEPER_HAT = "beekeeper_hat";
    public static final String ID_BEE_SMOKER = "bee_smoker";
    public static final String ID_BEE_NET = "bee_net";
    public static final String ID_HIVE_UPGRADE_T2 = "hive_upgrade_t2";
    public static final String ID_HIVE_UPGRADE_T3 = "hive_upgrade_t3";
    public static final String ID_ROYAL_JELLY = "royal_jelly";
    public static final String ID_BEESWAX = "beeswax";
    public static final String ID_HONEY_MEAD = "honey_mead";
    public static final String ID_HONEY_TEA = "honey_tea";
    public static final String ID_HONEY_GINGERBREAD = "honey_gingerbread";

    private static final List<String> TOOL_AND_TREAT_IDS = List.of(
            ID_BEEKEEPER_HAT,
            ID_BEE_SMOKER,
            ID_BEE_NET,
            ID_HIVE_UPGRADE_T2,
            ID_HIVE_UPGRADE_T3,
            ID_ROYAL_JELLY,
            ID_BEESWAX,
            ID_HONEY_MEAD,
            ID_HONEY_TEA,
            ID_HONEY_GINGERBREAD
    );

    private static final Set<String> NEGATIVE_EFFECT_KEYS = Set.of(
            "poison",
            "wither",
            "slowness",
            "mining_fatigue",
            "weakness",
            "nausea",
            "hunger",
            "blindness",
            "darkness",
            "unluck",
            "levitation",
            "bad_omen",
            "infested",
            "oozing",
            "weaving",
            "wind_charged"
    );

    private final JavaPlugin plugin;
    public final NamespacedKey itemIdKey;
    public final NamespacedKey honeyTypeKey;
    public final NamespacedKey caughtBeeDataKey;
    public final NamespacedKey hiveLevelItemKey;
    private final List<NamespacedKey> registeredRecipes = new ArrayList<>();

    public BeekeeperItems(JavaPlugin plugin) {
        this.plugin = plugin;
        this.itemIdKey = new NamespacedKey(plugin, "item_id");
        this.honeyTypeKey = new NamespacedKey(plugin, "honey_type");
        this.caughtBeeDataKey = new NamespacedKey(plugin, "caught_bee");
        this.hiveLevelItemKey = new NamespacedKey(plugin, "hive_level");
    }

    public static Set<String> allModelIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (HoneyType type : HoneyType.values()) {
            ids.add(type.modelId());
        }
        ids.addAll(TOOL_AND_TREAT_IDS);
        return Collections.unmodifiableSet(ids);
    }

    public static boolean isNegativeEffectKey(String key) {
        return key != null && NEGATIVE_EFFECT_KEYS.contains(key.toLowerCase());
    }

    public static boolean isNegativeEffect(PotionEffectType type) {
        return type != null && isNegativeEffectKey(type.getKey().getKey());
    }

    public String getItemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(itemIdKey, PersistentDataType.STRING);
    }

    public HoneyType getHoneyType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String raw = meta.getPersistentDataContainer().get(honeyTypeKey, PersistentDataType.STRING);
        return HoneyType.fromId(raw);
    }

    public ItemStack createById(String id, int amount) {
        if (id == null) {
            return null;
        }
        HoneyType honey = HoneyType.fromId(id);
        if (honey != null) {
            return createHoneyBottle(honey, amount);
        }
        return switch (id.toLowerCase()) {
            case ID_BEEKEEPER_HAT -> createBeekeeperHat();
            case ID_BEE_SMOKER -> createBeeSmoker();
            case ID_BEE_NET -> createBeeNet();
            case ID_HIVE_UPGRADE_T2 -> createHiveUpgradeT2(amount);
            case ID_HIVE_UPGRADE_T3 -> createHiveUpgradeT3(amount);
            case ID_ROYAL_JELLY -> createRoyalJelly(amount);
            case ID_BEESWAX -> createBeeswax(amount);
            case ID_HONEY_MEAD -> createHoneyMead(amount);
            case ID_HONEY_TEA -> createHoneyTea(amount);
            case ID_HONEY_GINGERBREAD -> createHoneyGingerbread(amount);
            default -> null;
        };
    }

    public ItemStack createHoneyBottle(HoneyType type, int amount) {
        ItemStack stack = new ItemStack(Material.HONEY_BOTTLE, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(type.displayName());
            List<String> lore = new ArrayList<>();
            lore.add("§7" + type.description());
            lore.add("");
            lore.add("§fЭффекты при питье:");
            for (HoneyType.EffectSpec eff : type.effects()) {
                lore.add("  §a• " + formatEffectRussian(eff));
            }
            if (type == HoneyType.WITHER) {
                lore.add("  §a• Снимает Иссушение и Яд");
            } else if (type.curesPoison()) {
                lore.add("  §7• Снимает отравление");
            }
            lore.add("");
            lore.add("§8Источник: " + type.sourceHint());
            meta.setLore(lore);
            meta.setRarity(type.rarity());
            meta.setMaxStackSize(64);
            applyModel(meta, type.modelId());
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemIdKey, PersistentDataType.STRING, type.id());
            pdc.set(honeyTypeKey, PersistentDataType.STRING, type.id());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createBeekeeperHat() {
        ItemStack stack = new ItemStack(Material.LEATHER_HELMET, 1);
        ItemMeta raw = stack.getItemMeta();
        if (raw instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(245, 224, 150));
            meta.setDisplayName("§eШляпа пчеловода");
            meta.setLore(List.of(
                    "§7Лёгкая шляпа с защитной сеткой.",
                    "§a• 100% защита от укусов и агра пчёл",
                    "§a• Безопасный сбор мёда и сот без костра",
                    "§8Наденьте на голову"
            ));
            meta.setRarity(ItemRarity.UNCOMMON);
            meta.addItemFlags(ItemFlag.HIDE_DYE);
            applyModel(meta, ID_BEEKEEPER_HAT);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_BEEKEEPER_HAT);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createBeeSmoker() {
        ItemStack stack = new ItemStack(Material.FLINT_AND_STEEL, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§fДымарь пчеловода");
            meta.setLore(List.of(
                    "§7Выпускает мягкий успокаивающий дым.",
                    "§a• ПКМ: успокаивает всех пчёл в радиусе 10 блоков",
                    "§a• Защищает ближайшие ульи на 60 сек"
            ));
            meta.setRarity(ItemRarity.UNCOMMON);
            applyModel(meta, ID_BEE_SMOKER);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_BEE_SMOKER);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createBeeNet() {
        ItemStack stack = new ItemStack(Material.STICK, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§aСачок для пчёл");
            meta.setLore(List.of(
                    "§7Аккуратно переносит пчёл на новую пасеку.",
                    "§a• ПКМ по пчеле: поймать в сачок",
                    "§a• ПКМ по улью/блоку: выпустить пчелу",
                    "§8Статус: §7пуст"
            ));
            meta.setRarity(ItemRarity.UNCOMMON);
            meta.setMaxStackSize(1);
            applyModel(meta, ID_BEE_NET);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_BEE_NET);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createHiveUpgradeT2(int amount) {
        ItemStack stack = new ItemStack(Material.HONEYCOMB, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§eМедовая рамка (Улучшение Ур. 2)");
            meta.setLore(List.of(
                    "§7ПКМ по обычному улью (Ур. 1), чтобы улучшить.",
                    "§a• Работает даже в зимний снегопад",
                    "§a• 50% шанс собрать 2 банки мёда",
                    "§a• 15% шанс на Маточное молочко",
                    "§a• Авто-опыление грядок в радиусе 5 блоков"
            ));
            meta.setRarity(ItemRarity.RARE);
            applyModel(meta, ID_HIVE_UPGRADE_T2);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_HIVE_UPGRADE_T2);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createHiveUpgradeT3(int amount) {
        ItemStack stack = new ItemStack(Material.HONEYCOMB, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6§lЦарская рамка (Улучшение Ур. 3)");
            meta.setLore(List.of(
                    "§7ПКМ по улью Ур. 2, чтобы сделать Царской пасекой.",
                    "§a• Пчёлы НИКОГДА не злятся при сборе",
                    "§a• Гарантированно 2 банки сортового мёда",
                    "§a• 10% шанс Царского мёда + 25% Маточного молочка",
                    "§a• Быстрый рост грядок в радиусе 8 блоков"
            ));
            meta.setRarity(ItemRarity.EPIC);
            applyModel(meta, ID_HIVE_UPGRADE_T3);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_HIVE_UPGRADE_T3);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createRoyalJelly(int amount) {
        ItemStack stack = new ItemStack(Material.HONEY_BOTTLE, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6Маточное молочко");
            meta.setLore(List.of(
                    "§7Редкий дар улья. Можно выпить или пустить в крафт.",
                    "§a• При питье: Регенерация II (10с) + Насыщение",
                    "§8Используется для Царского мёда и Царской рамки"
            ));
            meta.setRarity(ItemRarity.RARE);
            meta.setMaxStackSize(64);
            applyModel(meta, ID_ROYAL_JELLY);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_ROYAL_JELLY);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createBeeswax(int amount) {
        ItemStack stack = new ItemStack(Material.HONEYCOMB, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§eПчелиный воск");
            meta.setLore(List.of(
                    "§7Очищенный золотистый воск из пчелиных сот.",
                    "§a• ПКМ по меди: покрывает воском от окисления",
                    "§8Используется в крафте рамок и свечей"
            ));
            meta.setRarity(ItemRarity.COMMON);
            applyModel(meta, ID_BEESWAX);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_BEESWAX);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createHoneyMead(int amount) {
        ItemStack stack = new ItemStack(Material.HONEY_BOTTLE, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6Медовуха");
            meta.setLore(List.of(
                    "§7Хмельной согревающий напиток пасечников.",
                    "§a• Сила I (60с) + Сопротивление I (60с)",
                    "§e• Лёгкий хмель на 4 сек"
            ));
            meta.setRarity(ItemRarity.UNCOMMON);
            meta.setMaxStackSize(64);
            applyModel(meta, ID_HONEY_MEAD);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_HONEY_MEAD);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createHoneyTea(int amount) {
        ItemStack stack = new ItemStack(Material.HONEY_BOTTLE, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§aМедовый травяной чай");
            meta.setLore(List.of(
                    "§7Целебный горячий отвар с цветочным мёдом.",
                    "§a• Снимает ВСЕ негативные эффекты (сохраняя баффы!)",
                    "§a• Регенерация I (12с) + Скорость I (30с)"
            ));
            meta.setRarity(ItemRarity.RARE);
            meta.setMaxStackSize(64);
            applyModel(meta, ID_HONEY_TEA);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_HONEY_TEA);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createHoneyGingerbread(int amount) {
        ItemStack stack = new ItemStack(Material.COOKIE, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6Медовый пряник");
            meta.setLore(List.of(
                    "§7Сытное ароматное лакомство с мёдом.",
                    "§a• Восстанавливает много сытости",
                    "§a• Спешка I (30с)"
            ));
            meta.setRarity(ItemRarity.UNCOMMON);
            applyModel(meta, ID_HONEY_GINGERBREAD);
            meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, ID_HONEY_GINGERBREAD);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void applyModel(ItemMeta meta, String modelId) {
        try {
            meta.setItemModel(new NamespacedKey(MODEL_NAMESPACE, modelId));
        } catch (Throwable ignored) {
        }
    }

    public void registerRecipes() {
        registeredRecipes.clear();

        // 1. Beekeeper Hat
        NamespacedKey hatKey = new NamespacedKey(plugin, "recipe_beekeeper_hat");
        Bukkit.removeRecipe(hatKey);
        ShapedRecipe hat = new ShapedRecipe(hatKey, createBeekeeperHat());
        hat.shape("SCS", "SHS", "   ");
        hat.setIngredient('S', Material.STRING);
        hat.setIngredient('C', Material.HONEYCOMB);
        hat.setIngredient('H', Material.LEATHER_HELMET);
        Bukkit.addRecipe(hat);
        registeredRecipes.add(hatKey);

        // 2. Bee Smoker
        NamespacedKey smokerKey = new NamespacedKey(plugin, "recipe_bee_smoker");
        Bukkit.removeRecipe(smokerKey);
        ShapedRecipe smoker = new ShapedRecipe(smokerKey, createBeeSmoker());
        smoker.shape(" I ", "ICI", " L ");
        smoker.setIngredient('I', Material.IRON_INGOT);
        smoker.setIngredient('C', Material.CAMPFIRE);
        smoker.setIngredient('L', Material.COAL);
        Bukkit.addRecipe(smoker);
        registeredRecipes.add(smokerKey);

        // 3. Bee Net
        NamespacedKey netKey = new NamespacedKey(plugin, "recipe_bee_net");
        Bukkit.removeRecipe(netKey);
        ShapedRecipe net = new ShapedRecipe(netKey, createBeeNet());
        net.shape(" SS", " CS", "T  ");
        net.setIngredient('S', Material.STRING);
        net.setIngredient('C', Material.HONEYCOMB);
        net.setIngredient('T', Material.STICK);
        Bukkit.addRecipe(net);
        registeredRecipes.add(netKey);

        // 4. Hive Upgrade T2 (Медовая рамка)
        NamespacedKey t2Key = new NamespacedKey(plugin, "recipe_hive_upgrade_t2");
        Bukkit.removeRecipe(t2Key);
        ShapedRecipe t2 = new ShapedRecipe(t2Key, createHiveUpgradeT2(1));
        t2.shape("PCP", "CGC", "PCP");
        t2.setIngredient('P', new RecipeChoice.MaterialChoice(
                Material.OAK_PLANKS, Material.SPRUCE_PLANKS, Material.BIRCH_PLANKS,
                Material.JUNGLE_PLANKS, Material.ACACIA_PLANKS, Material.DARK_OAK_PLANKS,
                Material.CHERRY_PLANKS, Material.MANGROVE_PLANKS, Material.BAMBOO_PLANKS
        ));
        t2.setIngredient('C', Material.HONEYCOMB);
        t2.setIngredient('G', Material.GOLD_INGOT);
        Bukkit.addRecipe(t2);
        registeredRecipes.add(t2Key);

        // 5. Hive Upgrade T3 (Царская рамка)
        NamespacedKey t3Key = new NamespacedKey(plugin, "recipe_hive_upgrade_t3");
        Bukkit.removeRecipe(t3Key);
        ShapedRecipe t3 = new ShapedRecipe(t3Key, createHiveUpgradeT3(1));
        t3.shape("GCG", "EJE", "GCG");
        t3.setIngredient('G', Material.GOLD_INGOT);
        t3.setIngredient('C', Material.HONEYCOMB_BLOCK);
        t3.setIngredient('E', Material.EMERALD);
        t3.setIngredient('J', new RecipeChoice.ExactChoice(createRoyalJelly(1)));
        Bukkit.addRecipe(t3);
        registeredRecipes.add(t3Key);

        // 6. Beeswax (2 Honeycomb -> 4 Beeswax)
        NamespacedKey waxKey = new NamespacedKey(plugin, "recipe_beeswax");
        Bukkit.removeRecipe(waxKey);
        ShapelessRecipe wax = new ShapelessRecipe(waxKey, createBeeswax(4));
        wax.addIngredient(2, Material.HONEYCOMB);
        Bukkit.addRecipe(wax);
        registeredRecipes.add(waxKey);

        // 7. Honey Mead (2 Honey Bottle + Wheat + Sugar)
        NamespacedKey meadKey = new NamespacedKey(plugin, "recipe_honey_mead");
        Bukkit.removeRecipe(meadKey);
        ShapelessRecipe mead = new ShapelessRecipe(meadKey, createHoneyMead(2));
        mead.addIngredient(2, Material.HONEY_BOTTLE);
        mead.addIngredient(Material.WHEAT);
        mead.addIngredient(Material.SUGAR);
        Bukkit.addRecipe(mead);
        registeredRecipes.add(meadKey);

        // 8. Honey Tea (Honey Bottle + Sugar + Any Flower/Leaves + Glass Bottle)
        NamespacedKey teaKey = new NamespacedKey(plugin, "recipe_honey_tea");
        Bukkit.removeRecipe(teaKey);
        ShapelessRecipe tea = new ShapelessRecipe(teaKey, createHoneyTea(1));
        tea.addIngredient(Material.HONEY_BOTTLE);
        tea.addIngredient(Material.GLASS_BOTTLE);
        tea.addIngredient(new RecipeChoice.MaterialChoice(
                Material.DANDELION, Material.POPPY, Material.OXEYE_DAISY, Material.ALLIUM,
                Material.CORNFLOWER, Material.LILY_OF_THE_VALLEY, Material.PINK_PETALS,
                Material.OAK_LEAVES, Material.BIRCH_LEAVES, Material.SPRUCE_LEAVES, Material.CHERRY_LEAVES
        ));
        Bukkit.addRecipe(tea);
        registeredRecipes.add(teaKey);

        // 9. Honey Gingerbread (Honey Bottle + 2 Wheat + Cocoa Beans -> 4)
        NamespacedKey breadKey = new NamespacedKey(plugin, "recipe_honey_gingerbread");
        Bukkit.removeRecipe(breadKey);
        ShapelessRecipe bread = new ShapelessRecipe(breadKey, createHoneyGingerbread(4));
        bread.addIngredient(Material.HONEY_BOTTLE);
        bread.addIngredient(2, Material.WHEAT);
        bread.addIngredient(Material.SUGAR);
        Bukkit.addRecipe(bread);
        registeredRecipes.add(breadKey);

        // 10. Royal Honey craft (Royal Jelly + 2 Honey Bottle + Gold Nugget)
        NamespacedKey royalKey = new NamespacedKey(plugin, "recipe_royal_honey");
        Bukkit.removeRecipe(royalKey);
        ShapelessRecipe royal = new ShapelessRecipe(royalKey, createHoneyBottle(HoneyType.ROYAL, 1));
        royal.addIngredient(new RecipeChoice.ExactChoice(createRoyalJelly(1)));
        royal.addIngredient(2, Material.HONEY_BOTTLE);
        royal.addIngredient(Material.GOLD_NUGGET);
        Bukkit.addRecipe(royal);
        registeredRecipes.add(royalKey);
    }

    public List<NamespacedKey> registeredRecipes() {
        return Collections.unmodifiableList(registeredRecipes);
    }

    public static String formatEffectRussian(HoneyType.EffectSpec eff) {
        String name = switch (eff.effectKey()) {
            case "regeneration" -> "Регенерация";
            case "night_vision" -> "Ночное зрение";
            case "slow_falling" -> "Плавное падение";
            case "strength" -> "Сила";
            case "speed" -> "Скорость";
            case "jump_boost" -> "Прыгучесть";
            case "absorption" -> "Поглощение";
            case "resistance" -> "Сопротивление";
            case "haste" -> "Спешка";
            case "water_breathing" -> "Подводное дыхание";
            case "dolphins_grace" -> "Грация дельфина";
            case "fire_resistance" -> "Огнестойкость";
            case "invisibility" -> "Невидимость";
            case "luck" -> "Удача";
            default -> eff.effectKey();
        };
        String level = eff.amplifier() <= 0 ? "I" : (eff.amplifier() == 1 ? "II" : "III");
        int seconds = Math.max(1, eff.durationTicks() / 20);
        return name + " " + level + " (" + seconds + "с)";
    }
}
