package com.novisvet.bees;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class BeekeepingCheck {

    private static final Pattern MODEL_ID_PATTERN = Pattern.compile("^[a-z0-9_]+$");

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAIL: " + msg);
        }
    }

    public static void main(String[] args) {
        testHoneyTypesAndFlowerResolution();
        testHiveUpgradesAndFormulas();
        testBeeAggroAndWeatherLogic();
        testBeekeeperCatalogAndTeaFilter();
        System.out.println("PASS: KolbidjonBeesPlugin (HoneyType, HiveLogic, Aggro/Weather, Catalog & Honey Tea)");
    }

    private static void testHoneyTypesAndFlowerResolution() {
        check(HoneyType.values().length == 10, "expected 10 honey types, got " + HoneyType.values().length);

        for (HoneyType type : HoneyType.values()) {
            check(MODEL_ID_PATTERN.matcher(type.modelId()).matches(), "valid modelId for " + type);
            check(!type.displayName().isBlank(), "non-blank displayName for " + type);
            check(!type.effects().isEmpty(), "at least one effect for " + type);
            check(HoneyType.fromId(type.id()) == type, "fromId round-trip for " + type.id());
        }
        check(HoneyType.fromId("unknown_honey") == null, "unknown id returns null");

        // Dominant flower selection
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.ALLIUM, 3, Material.POPPY, 1), "plains") == HoneyType.LAVENDER,
                "3 allium + 1 poppy -> LAVENDER");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.POPPY, 2, Material.RED_TULIP, 2, Material.DANDELION, 3), "plains") == HoneyType.POPPY,
                "4 poppy-group vs 3 sunflower-group -> POPPY");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.SUNFLOWER, 2), "plains") == HoneyType.SUNFLOWER,
                "sunflower -> SUNFLOWER");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.PINK_PETALS, 4), "plains") == HoneyType.CHERRY,
                "pink_petals -> CHERRY");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.OXEYE_DAISY, 2, Material.WHITE_TULIP, 1), "plains") == HoneyType.ALPINE,
                "white flowers -> ALPINE");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.LILY_PAD, 2, Material.SPORE_BLOSSOM, 1), "plains") == HoneyType.SWAMP,
                "swamp flowers -> SWAMP");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.CRIMSON_FUNGUS, 1, Material.NETHER_WART, 2), "plains") == HoneyType.NETHER,
                "nether flora -> NETHER");
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.WITHER_ROSE, 2), "plains") == HoneyType.WITHER,
                "wither rose -> WITHER");

        // Rare flower priority: 1 Wither Rose beats 1 Dandelion (tie-breaker / weight)
        check(HoneyType.resolveFromFlowersAndBiome(
                Map.of(Material.WITHER_ROSE, 1, Material.DANDELION, 1), "plains") == HoneyType.WITHER,
                "wither rose has higher weight than dandelion");

        // WinterWorldPlugin compatibility: snowy_plains / snowy_taiga at normal Y must fallback to MEADOW, NOT ALPINE!
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(), "snowy_plains", 64) == HoneyType.MEADOW,
                "snowy_plains at Y=64 -> MEADOW (WinterWorld compatibility)");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(), "snowy_taiga", 70) == HoneyType.MEADOW,
                "snowy_taiga at Y=70 -> MEADOW (WinterWorld compatibility)");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(), "snowy_plains", 128) == HoneyType.ALPINE,
                "high altitude Y>=120 -> ALPINE");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(), "nether_wastes", 64) == HoneyType.NETHER,
                "nether_wastes fallback -> NETHER");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(), "plains", 64) == HoneyType.MEADOW,
                "plains fallback -> MEADOW");
        // Swamp & Cherry work via blocks/flowers even in snowy_plains
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(Material.MOSS_BLOCK, 3), "snowy_plains", 64) == HoneyType.SWAMP,
                "moss block in snowy_plains -> SWAMP");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(Material.CHERRY_LEAVES, 4), "snowy_plains", 64) == HoneyType.CHERRY,
                "cherry leaves in snowy_plains -> CHERRY");
        check(HoneyType.resolveFromFlowersAndBiome(Map.of(Material.BLUE_ICE, 2), "snowy_plains", 64) == HoneyType.ALPINE,
                "blue ice in snowy_plains -> ALPINE");
    }

    private static void testHiveUpgradesAndFormulas() {
        check(HiveLogic.clampLevel(0) == 1, "level clamped min 1");
        check(HiveLogic.clampLevel(5) == 3, "level clamped max 3");

        check(HiveLogic.nextLevelForUpgradeItem(1, "hive_upgrade_t2") == 2, "lvl 1 + t2 -> 2");
        check(HiveLogic.nextLevelForUpgradeItem(2, "hive_upgrade_t3") == 3, "lvl 2 + t3 -> 3");
        check(HiveLogic.nextLevelForUpgradeItem(1, "hive_upgrade_t3") == -1, "cannot skip 1 -> 3");
        check(HiveLogic.nextLevelForUpgradeItem(2, "hive_upgrade_t2") == -1, "cannot reapply t2 on lvl 2");
        check(HiveLogic.nextLevelForUpgradeItem(3, "hive_upgrade_t3") == -1, "cannot upgrade past lvl 3");

        // Harvest yields
        check(HiveLogic.computeHoneyBottleYield(1, 0.99) == 1, "lvl 1 always 1 bottle");
        check(HiveLogic.computeHoneyBottleYield(2, 0.25) == 2, "lvl 2 bonus bottle at roll < 0.50");
        check(HiveLogic.computeHoneyBottleYield(2, 0.75) == 1, "lvl 2 normal bottle at roll >= 0.50");
        check(HiveLogic.computeHoneyBottleYield(3, 0.99) == 2, "lvl 3 always 2 bottles");

        // Royal jelly & royal honey chances
        check(HiveLogic.royalJellyChance(1) == 0.10, "lvl 1 royal jelly 10%");
        check(HiveLogic.royalJellyChance(2) == 0.15, "lvl 2 royal jelly 15%");
        check(HiveLogic.royalJellyChance(3) == 0.25, "lvl 3 royal jelly 25%");
        check(HiveLogic.royalHoneyBonusChance(1) == 0.0, "lvl 1 royal honey 0%");
        check(HiveLogic.royalHoneyBonusChance(2) == 0.0, "lvl 2 royal honey 0%");
        check(HiveLogic.royalHoneyBonusChance(3) == 0.10, "lvl 3 royal honey 10%");

        // Pollination radius
        check(HiveLogic.pollinationRadius(1) == 0, "lvl 1 pollination 0");
        check(HiveLogic.pollinationRadius(2) == 5, "lvl 2 pollination 5");
        check(HiveLogic.pollinationRadius(3) == 8, "lvl 3 pollination 8");

        // Refund upgrades on break without Silk Touch
        check(HiveLogic.upgradeRefundItems(1).isEmpty(), "lvl 1 refund empty");
        check(HiveLogic.upgradeRefundItems(2).equals(List.of("hive_upgrade_t2")), "lvl 2 refund t2");
        check(HiveLogic.upgradeRefundItems(3).equals(List.of("hive_upgrade_t2", "hive_upgrade_t3")), "lvl 3 refund t2+t3");
    }

    private static void testBeeAggroAndWeatherLogic() {
        // Aggro checks
        check(HiveLogic.shouldBeesAggro(1, false, false, false), "lvl 1 unprotected aggros");
        check(!HiveLogic.shouldBeesAggro(1, true, false, false), "beekeeper hat prevents aggro");
        check(!HiveLogic.shouldBeesAggro(1, false, true, false), "campfire prevents aggro");
        check(!HiveLogic.shouldBeesAggro(1, false, false, true), "smoker prevents aggro");
        check(!HiveLogic.shouldBeesAggro(3, false, false, false), "lvl 3 hive never aggros");

        // Winter / bad weather passive honey generation
        check(!HiveLogic.canProducePassiveHoney(1, true, false), "lvl 1 without heat stops in snow/rain");
        check(HiveLogic.canProducePassiveHoney(1, true, true), "lvl 1 with nearby heat works in snow/rain");
        check(HiveLogic.canProducePassiveHoney(2, true, false), "lvl 2 works in snow/rain");
        check(HiveLogic.canProducePassiveHoney(3, true, false), "lvl 3 works in snow/rain");
        check(HiveLogic.canProducePassiveHoney(1, false, false), "lvl 1 works in clear weather");
    }

    private static void testBeekeeperCatalogAndTeaFilter() {
        Set<String> allModels = BeekeeperItems.allModelIds();
        check(allModels.size() == 20, "expected 20 total custom item models (10 honey + 10 tools/treats), got " + allModels.size());
        for (String modelId : allModels) {
            check(MODEL_ID_PATTERN.matcher(modelId).matches(), "valid modelId: " + modelId);
        }
        check(allModels.contains("beekeeper_hat"), "has beekeeper_hat");
        check(allModels.contains("bee_smoker"), "has bee_smoker");
        check(allModels.contains("bee_net"), "has bee_net");
        check(allModels.contains("hive_upgrade_t2"), "has hive_upgrade_t2");
        check(allModels.contains("hive_upgrade_t3"), "has hive_upgrade_t3");
        check(allModels.contains("royal_jelly"), "has royal_jelly");
        check(allModels.contains("beeswax"), "has beeswax");
        check(allModels.contains("honey_mead"), "has honey_mead");
        check(allModels.contains("honey_tea"), "has honey_tea");
        check(allModels.contains("honey_gingerbread"), "has honey_gingerbread");

        // Negative effects removed by Honey Tea (preserving positive buffs)
        check(BeekeeperItems.isNegativeEffectKey("poison"), "poison is negative");
        check(BeekeeperItems.isNegativeEffectKey("wither"), "wither is negative");
        check(BeekeeperItems.isNegativeEffectKey("slowness"), "slowness is negative");
        check(BeekeeperItems.isNegativeEffectKey("mining_fatigue"), "mining_fatigue is negative");
        check(BeekeeperItems.isNegativeEffectKey("weakness"), "weakness is negative");
        check(BeekeeperItems.isNegativeEffectKey("nausea"), "nausea is negative");
        check(BeekeeperItems.isNegativeEffectKey("hunger"), "hunger is negative");
        check(BeekeeperItems.isNegativeEffectKey("blindness"), "blindness is negative");
        check(BeekeeperItems.isNegativeEffectKey("darkness"), "darkness is negative");

        check(!BeekeeperItems.isNegativeEffectKey("regeneration"), "regeneration is positive");
        check(!BeekeeperItems.isNegativeEffectKey("strength"), "strength is positive");
        check(!BeekeeperItems.isNegativeEffectKey("speed"), "speed is positive");
        check(!BeekeeperItems.isNegativeEffectKey("night_vision"), "night_vision is positive");
    }
}
