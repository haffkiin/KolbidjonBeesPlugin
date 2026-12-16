package com.novisvet.bees;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public enum HoneyType {

    MEADOW(
            "meadow_honey",
            "§eЛуговой мёд",
            ItemRarity.COMMON,
            6, 4.0f,
            "Классический цветочный мёд с мягким целебным вкусом.",
            "Любые луга или без особых цветов",
            Particle.FALLING_HONEY,
            List.of(new EffectSpec("regeneration", 8 * 20, 0)),
            true
    ),
    LAVENDER(
            "lavender_honey",
            "§dЛавандовый мёд",
            ItemRarity.UNCOMMON,
            6, 4.5f,
            "Ароматный душистый мёд для ночных странствий и высот.",
            "Лук-батун (Allium), сирень, синяя орхидея, василёк",
            Particle.PORTAL,
            List.of(
                    new EffectSpec("night_vision", 90 * 20, 0),
                    new EffectSpec("slow_falling", 25 * 20, 0)
            ),
            true
    ),
    POPPY(
            "poppy_honey",
            "§cБагряный маковый мёд",
            ItemRarity.UNCOMMON,
            6, 4.5f,
            "Терпкий алый мёд, придающий боевую мощь.",
            "Мак, красный тюльпан, розовый куст, пион",
            Particle.CRIT,
            List.of(
                    new EffectSpec("strength", 45 * 20, 0),
                    new EffectSpec("regeneration", 6 * 20, 0)
            ),
            true
    ),
    SUNFLOWER(
            "sunflower_honey",
            "§6Солнечный мёд",
            ItemRarity.UNCOMMON,
            6, 5.0f,
            "Тёплый золотистый мёд, наполняющий ноги лёгкостью.",
            "Подсолнух, одуванчик, факельник, оранжевый тюльпан",
            Particle.WAX_ON,
            List.of(
                    new EffectSpec("speed", 45 * 20, 1),
                    new EffectSpec("jump_boost", 45 * 20, 0)
            ),
            true
    ),
    CHERRY(
            "cherry_honey",
            "§dВишнёвый мёд",
            ItemRarity.RARE,
            7, 5.5f,
            "Нежный мёд из лепестков сакуры с защитной сладостью.",
            "Розовые лепестки, розовый тюльпан, саженец/листва вишни",
            Particle.CHERRY_LEAVES,
            List.of(
                    new EffectSpec("absorption", 60 * 20, 1),
                    new EffectSpec("regeneration", 10 * 20, 0)
            ),
            true
    ),
    ALPINE(
            "alpine_honey",
            "§bГорный снежный мёд",
            ItemRarity.RARE,
            6, 5.5f,
            "Кристально чистый зимний мёд для шахтёров и покорителей снега.",
            "Белый тюльпан, ромашка, ландыш, плотный/синий лёд или высота Y ≥ 120",
            Particle.SNOWFLAKE,
            List.of(
                    new EffectSpec("resistance", 45 * 20, 0),
                    new EffectSpec("haste", 60 * 20, 0)
            ),
            true
    ),
    SWAMP(
            "swamp_honey",
            "§3Болотный мёд",
            ItemRarity.UNCOMMON,
            6, 4.5f,
            "Вязкий пряный мёд с дыханием глубин.",
            "Кувшинка, спороцвет, блок мха, лианы, тростник",
            Particle.BUBBLE_POP,
            List.of(
                    new EffectSpec("water_breathing", 90 * 20, 0),
                    new EffectSpec("dolphins_grace", 45 * 20, 0)
            ),
            true
    ),
    NETHER(
            "nether_honey",
            "§4Огненный адский мёд",
            ItemRarity.RARE,
            6, 5.0f,
            "Обжигающе-пряный нектар, защищающий от пламени.",
            "Багровый/искажённый гриб, адский нарост, светогриб или Нижний мир",
            Particle.FLAME,
            List.of(
                    new EffectSpec("fire_resistance", 120 * 20, 0),
                    new EffectSpec("strength", 30 * 20, 0)
            ),
            true
    ),
    WITHER(
            "wither_honey",
            "§8Теневой мёд",
            ItemRarity.EPIC,
            7, 6.0f,
            "Загадочный чёрный мёд из роз иссушения. Скрывает в тени и снимает порчу.",
            "Роза иссушения, глазоцвет (Eyeblossom), скалк",
            Particle.SMOKE,
            List.of(
                    new EffectSpec("invisibility", 60 * 20, 0),
                    new EffectSpec("strength", 25 * 20, 1)
            ),
            true
    ),
    ROYAL(
            "royal_honey",
            "§6§lЦарский мёд",
            ItemRarity.EPIC,
            8, 8.0f,
            "Редчайший эликсир Царской пасеки. Дарует мощнейшее благословение.",
            "10% шанс с улья Ур. 3 или крафт из Маточного молочка",
            Particle.TOTEM_OF_UNDYING,
            List.of(
                    new EffectSpec("regeneration", 15 * 20, 1),
                    new EffectSpec("absorption", 120 * 20, 1),
                    new EffectSpec("resistance", 60 * 20, 0),
                    new EffectSpec("luck", 180 * 20, 0)
            ),
            true
    );

    public record EffectSpec(String effectKey, int durationTicks, int amplifier) {
        public PotionEffect toPotionEffect() {
            PotionEffectType resolved = Registry.EFFECT.get(NamespacedKey.minecraft(effectKey));
            if (resolved == null) {
                return null;
            }
            return new PotionEffect(resolved, durationTicks, amplifier, true, true, true);
        }
    }

    private final String id;
    private final String displayName;
    private final ItemRarity rarity;
    private final int nutrition;
    private final float saturation;
    private final String description;
    private final String sourceHint;
    private final Particle particle;
    private final List<EffectSpec> effects;
    private final boolean curesPoison;

    HoneyType(
            String id,
            String displayName,
            ItemRarity rarity,
            int nutrition,
            float saturation,
            String description,
            String sourceHint,
            Particle particle,
            List<EffectSpec> effects,
            boolean curesPoison
    ) {
        this.id = id;
        this.displayName = displayName;
        this.rarity = rarity;
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.description = description;
        this.sourceHint = sourceHint;
        this.particle = particle;
        this.effects = effects;
        this.curesPoison = curesPoison;
    }

    public String id() {
        return id;
    }

    public String modelId() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public ItemRarity rarity() {
        return rarity;
    }

    public int nutrition() {
        return nutrition;
    }

    public float saturation() {
        return saturation;
    }

    public String description() {
        return description;
    }

    public String sourceHint() {
        return sourceHint;
    }

    public Particle particle() {
        return particle;
    }

    public List<EffectSpec> effects() {
        return effects;
    }

    public boolean curesPoison() {
        return curesPoison;
    }

    public static HoneyType fromId(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        String normalized = rawId.trim().toLowerCase(Locale.ROOT);
        for (HoneyType type : values()) {
            if (type.id.equals(normalized) || type.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Maps a nearby flower/flora block material to a HoneyType with a weight.
     * Rare flowers (Wither Rose, Torchflower, Spore Blossom, Nether flora) have higher weight.
     */
    public static FlowerMatch matchFlower(Material material) {
        if (material == null) {
            return null;
        }
        String name = material.name();
        return switch (name) {
            case "WITHER_ROSE", "OPEN_EYEBLOSSOM", "CLOSED_EYEBLOSSOM" -> new FlowerMatch(WITHER, 4);
            case "SCULK", "SCULK_SENSOR", "SCULK_CATALYST" -> new FlowerMatch(WITHER, 2);

            case "CRIMSON_FUNGUS", "WARPED_FUNGUS", "NETHER_WART", "SHROOMLIGHT" -> new FlowerMatch(NETHER, 3);
            case "MAGMA_BLOCK", "CRIMSON_ROOTS", "WARPED_ROOTS" -> new FlowerMatch(NETHER, 2);

            case "ALLIUM", "LILAC", "BLUE_ORCHID", "CORNFLOWER" -> new FlowerMatch(LAVENDER, 2);

            case "POPPY", "RED_TULIP", "ROSE_BUSH", "PEONY" -> new FlowerMatch(POPPY, 2);

            case "SUNFLOWER", "TORCHFLOWER" -> new FlowerMatch(SUNFLOWER, 3);
            case "DANDELION", "ORANGE_TULIP" -> new FlowerMatch(SUNFLOWER, 2);

            case "PINK_PETALS", "PINK_TULIP", "CHERRY_SAPLING" -> new FlowerMatch(CHERRY, 3);
            case "CHERRY_LEAVES", "CHERRY_LOG" -> new FlowerMatch(CHERRY, 1);

            case "WHITE_TULIP", "OXEYE_DAISY", "LILY_OF_THE_VALLEY", "AZURE_BLUET" -> new FlowerMatch(ALPINE, 2);
            case "BLUE_ICE", "PACKED_ICE", "POWDER_SNOW" -> new FlowerMatch(ALPINE, 2);

            case "SPORE_BLOSSOM", "PITCHER_PLANT" -> new FlowerMatch(SWAMP, 3);
            case "LILY_PAD", "MANGROVE_PROPAGULE", "MOSS_BLOCK", "VINE", "SUGAR_CANE" -> new FlowerMatch(SWAMP, 2);

            default -> null;
        };
    }

    public record FlowerMatch(HoneyType type, int weight) {
    }

    public static HoneyType resolveFromFlowersAndBiome(Map<Material, Integer> nearbyCounts, String biomeKey) {
        return resolveFromFlowersAndBiome(nearbyCounts, biomeKey, 64);
    }

    /**
     * Resolves the honey type for a hive based on nearby flower/flora counts, biome key, and altitude.
     * Note: Because WinterWorldPlugin turns Overworld biomes into snowy variants, normal-altitude
     * snowy_plains / snowy_taiga fall back to MEADOW rather than ALPINE.
     * ALPINE requires white/ice flora or mountain altitude (Y >= 120).
     */
    public static HoneyType resolveFromFlowersAndBiome(Map<Material, Integer> nearbyCounts, String biomeKey, int hiveY) {
        EnumMap<HoneyType, Integer> scores = new EnumMap<>(HoneyType.class);
        if (nearbyCounts != null) {
            for (Map.Entry<Material, Integer> entry : nearbyCounts.entrySet()) {
                int count = entry.getValue() == null ? 0 : entry.getValue();
                if (count <= 0) {
                    continue;
                }
                FlowerMatch match = matchFlower(entry.getKey());
                if (match != null) {
                    scores.merge(match.type(), count * match.weight(), Integer::sum);
                }
            }
        }

        HoneyType best = null;
        int bestScore = 0;
        for (Map.Entry<HoneyType, Integer> entry : scores.entrySet()) {
            if (entry.getValue() > bestScore) {
                bestScore = entry.getValue();
                best = entry.getKey();
            }
        }
        if (best != null) {
            return best;
        }
        return resolveFallback(biomeKey, hiveY);
    }

    public static HoneyType resolveFallback(String biomeKey, int hiveY) {
        if (biomeKey != null && !biomeKey.isBlank()) {
            String key = biomeKey.toLowerCase(Locale.ROOT);
            if (key.contains("nether") || key.contains("crimson") || key.contains("warped")
                    || key.contains("basalt") || key.contains("soul_sand")) {
                return NETHER;
            }
            if (key.contains("cherry")) {
                return CHERRY;
            }
            if (key.contains("swamp") || key.contains("mangrove") || key.contains("lush") || key.contains("jungle")) {
                return SWAMP;
            }
        }
        if (hiveY >= 120) {
            return ALPINE;
        }
        return MEADOW;
    }
}
