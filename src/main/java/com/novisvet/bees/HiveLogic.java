package com.novisvet.bees;

import java.util.List;

public final class HiveLogic {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 3;

    private HiveLogic() {
    }

    public static int clampLevel(int level) {
        if (level < MIN_LEVEL) {
            return MIN_LEVEL;
        }
        return Math.min(level, MAX_LEVEL);
    }

    /**
     * Returns the new hive level if the upgrade item can be applied to currentLevel,
     * or -1 if the upgrade cannot be applied.
     */
    public static int nextLevelForUpgradeItem(int currentLevel, String itemId) {
        int lvl = clampLevel(currentLevel);
        if ("hive_upgrade_t2".equals(itemId) && lvl == 1) {
            return 2;
        }
        if ("hive_upgrade_t3".equals(itemId) && lvl == 2) {
            return 3;
        }
        return -1;
    }

    /**
     * Computes how many honey bottles are harvested for a given hive level and random roll [0..1).
     */
    public static int computeHoneyBottleYield(int hiveLevel, double roll) {
        int lvl = clampLevel(hiveLevel);
        if (lvl >= 3) {
            return 2;
        }
        if (lvl == 2) {
            return roll < 0.50 ? 2 : 1;
        }
        return 1;
    }

    public static double royalJellyChance(int hiveLevel) {
        return switch (clampLevel(hiveLevel)) {
            case 2 -> 0.15;
            case 3 -> 0.25;
            default -> 0.10;
        };
    }

    public static double royalHoneyBonusChance(int hiveLevel) {
        return clampLevel(hiveLevel) >= 3 ? 0.10 : 0.0;
    }

    public static int pollinationRadius(int hiveLevel) {
        return switch (clampLevel(hiveLevel)) {
            case 2 -> 5;
            case 3 -> 8;
            default -> 0;
        };
    }

    public static double passiveHoneyStepChance(int hiveLevel) {
        return switch (clampLevel(hiveLevel)) {
            case 2 -> 0.35;
            case 3 -> 0.65;
            default -> 0.18;
        };
    }

    /**
     * Determines whether bees from this hive should get angry upon harvest.
     */
    public static boolean shouldBeesAggro(int hiveLevel, boolean wearingBeekeeperHat, boolean hasCampfireBelow, boolean isSmoked) {
        if (clampLevel(hiveLevel) >= 3) {
            return false;
        }
        if (wearingBeekeeperHat || hasCampfireBelow || isSmoked) {
            return false;
        }
        return true;
    }

    /**
     * Determines whether a hive can produce passive honey during snow/rain (crucial for WinterWorldPlugin).
     */
    public static boolean canProducePassiveHoney(int hiveLevel, boolean isBadWeatherOrSnow, boolean hasNearbyHeatSource) {
        if (!isBadWeatherOrSnow) {
            return true;
        }
        if (clampLevel(hiveLevel) >= 2) {
            return true;
        }
        return hasNearbyHeatSource;
    }

    /**
     * Returns upgrade item IDs to refund when an upgraded hive is broken without Silk Touch.
     */
    public static List<String> upgradeRefundItems(int hiveLevel) {
        int lvl = clampLevel(hiveLevel);
        if (lvl == 2) {
            return List.of("hive_upgrade_t2");
        }
        if (lvl >= 3) {
            return List.of("hive_upgrade_t2", "hive_upgrade_t3");
        }
        return List.of();
    }

    public static String levelTitle(int hiveLevel) {
        return switch (clampLevel(hiveLevel)) {
            case 2 -> "§eУлучшенный улей (Ур. 2)";
            case 3 -> "§6§lЦарская пасека (Ур. 3)";
            default -> "§7Обычный улей (Ур. 1)";
        };
    }
}
