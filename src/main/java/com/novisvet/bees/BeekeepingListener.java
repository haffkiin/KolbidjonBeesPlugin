package com.novisvet.bees;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public final class BeekeepingListener implements Listener {

    private static final int FLOWER_SCAN_RADIUS = 6;
    private static final long SMOKER_DURATION_MS = 60_000L;

    private final KolbidjonBeesPlugin plugin;
    private final BeekeeperItems items;
    private final NamespacedKey hiveLevelKey;
    private final Map<String, Long> smokedHivesUntil = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public BeekeepingListener(KolbidjonBeesPlugin plugin, BeekeeperItems items) {
        this.plugin = plugin;
        this.items = items;
        this.hiveLevelKey = new NamespacedKey(plugin, "hive_level");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (NamespacedKey key : items.registeredRecipes()) {
            player.discoverRecipe(key);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBeeTarget(EntityTargetLivingEntityEvent event) {
        if (event.getEntityType() != EntityType.BEE) {
            return;
        }
        if (event.getTarget() instanceof Player player && isWearingBeekeeperHat(player)) {
            event.setCancelled(true);
            if (event.getEntity() instanceof Bee bee) {
                bee.setAnger(0);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBeeDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Bee bee && event.getEntity() instanceof Player player) {
            if (isWearingBeekeeperHat(player)) {
                event.setCancelled(true);
                bee.setAnger(0);
                bee.setTarget(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!(event.getRightClicked() instanceof Bee bee)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!BeekeeperItems.ID_BEE_NET.equals(items.getItemId(hand))) {
            return;
        }
        event.setCancelled(true);
        ItemMeta meta = hand.getItemMeta();
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (pdc.has(items.caughtBeeDataKey, PersistentDataType.STRING)) {
            player.sendMessage("§e[Пасека] §7В сачке уже сидит пчела! Выпустите её ПКМ по блоку или улью.");
            return;
        }

        // Serialize basic bee state: baby|hasNectar|health|customName
        String beeName = bee.getCustomName() == null ? "" : bee.getCustomName().replace("|", " ");
        String encoded = (bee.isAdult() ? "0" : "1") + "|" + (bee.hasNectar() ? "1" : "0") + "|"
                + Math.round(bee.getHealth()) + "|" + beeName;
        pdc.set(items.caughtBeeDataKey, PersistentDataType.STRING, encoded);
        meta.setDisplayName("§aСачок для пчёл §e[1 пчела]");
        meta.setLore(List.of(
                "§7Внутри аккуратно сидит пойманная пчела.",
                "§a• ПКМ по улью: посадить прямо внутрь",
                "§a• ПКМ по блоку: выпустить на волю",
                "§8Статус: §eпчела внутри" + (beeName.isEmpty() ? "" : " (" + beeName + ")")
        ));
        hand.setItemMeta(meta);

        Location loc = bee.getLocation();
        bee.remove();
        loc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc.add(0, 0.3, 0), 8, 0.25, 0.25, 0.25, 0.02);
        player.playSound(loc, Sound.ENTITY_BEE_POLLINATE, 0.8f, 1.3f);
        player.sendMessage("§a[Пасека] §fВы аккуратно поймали пчелу в сачок!");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        String itemId = items.getItemId(hand);

        // 1. Bee Smoker (works on air or block)
        if (BeekeeperItems.ID_BEE_SMOKER.equals(itemId)) {
            event.setCancelled(true);
            useBeeSmoker(player, hand);
            return;
        }

        if (action != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block block = event.getClickedBlock();

        // 2. Bee Net release
        if (BeekeeperItems.ID_BEE_NET.equals(itemId)) {
            if (tryReleaseBeeFromNet(player, hand, block, event.getBlockFace().getDirection())) {
                event.setCancelled(true);
                return;
            }
        }

        // 3. Beeswax on copper blocks
        if (BeekeeperItems.ID_BEESWAX.equals(itemId)) {
            if (tryWaxCopperBlock(player, hand, block)) {
                event.setCancelled(true);
                return;
            }
        }

        // 4. Beehive / Bee Nest interactions
        if (!isHiveBlock(block.getType())) {
            return;
        }

        // 4a. Upgrade hive with frame
        if (BeekeeperItems.ID_HIVE_UPGRADE_T2.equals(itemId) || BeekeeperItems.ID_HIVE_UPGRADE_T3.equals(itemId)) {
            event.setCancelled(true);
            handleHiveUpgrade(player, hand, itemId, block);
            return;
        }

        // 4b. Shift + Right-Click with empty hand -> Inspect hive
        if (player.isSneaking() && hand.getType() == Material.AIR) {
            event.setCancelled(true);
            inspectHive(player, block);
            return;
        }

        // 4c. Harvest honey with Glass Bottle
        if (hand.getType() == Material.GLASS_BOTTLE) {
            if (handleHoneyHarvest(player, hand, block)) {
                event.setCancelled(true);
            }
            return;
        }

        // 4d. Shear honeycomb with Shears
        if (hand.getType() == Material.SHEARS) {
            if (handleHoneycombShear(player, hand, block)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!isHiveBlock(block.getType())) {
            return;
        }
        int level = getHiveLevel(block);
        if (level <= 1) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        boolean silkTouch = tool.containsEnchantment(Enchantment.SILK_TOUCH);
        if (silkTouch) {
            // Preserve hive level in dropped item after vanilla drop
            Location dropLoc = block.getLocation().add(0.5, 0.5, 0.5);
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (Entity entity : dropLoc.getWorld().getNearbyEntities(dropLoc, 1.2, 1.2, 1.2)) {
                    if (entity instanceof org.bukkit.entity.Item dropped) {
                        ItemStack stack = dropped.getItemStack();
                        if (isHiveBlock(stack.getType())) {
                            ItemMeta meta = stack.getItemMeta();
                            if (meta != null) {
                                meta.getPersistentDataContainer().set(items.hiveLevelItemKey, PersistentDataType.INTEGER, level);
                                meta.setDisplayName(HiveLogic.levelTitle(level));
                                stack.setItemMeta(meta);
                                dropped.setItemStack(stack);
                            }
                            break;
                        }
                    }
                }
            });
        } else {
            // Refund spent upgrade frames so players don't lose progress
            Location dropLoc = block.getLocation().add(0.5, 0.5, 0.5);
            for (String refundId : HiveLogic.upgradeRefundItems(level)) {
                ItemStack refund = items.createById(refundId, 1);
                if (refund != null) {
                    dropLoc.getWorld().dropItemNaturally(dropLoc, refund);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (!isHiveBlock(block.getType())) {
            return;
        }
        ItemStack hand = event.getItemInHand();
        if (!hand.hasItemMeta()) {
            return;
        }
        Integer savedLevel = hand.getItemMeta().getPersistentDataContainer()
                .get(items.hiveLevelItemKey, PersistentDataType.INTEGER);
        if (savedLevel != null && savedLevel > 1) {
            setHiveLevel(block, savedLevel);
            event.getPlayer().sendMessage("§a[Пасека] §fУстановлен " + HiveLogic.levelTitle(savedLevel) + "§f.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        ItemStack stack = event.getItem();
        Player player = event.getPlayer();
        HoneyType honeyType = items.getHoneyType(stack);
        if (honeyType != null) {
            applyHoneyEffects(player, honeyType);
            return;
        }
        String itemId = items.getItemId(stack);
        if (itemId == null) {
            return;
        }
        switch (itemId) {
            case BeekeeperItems.ID_ROYAL_JELLY -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 10 * 20, 1, true, true, true));
                player.setFoodLevel(Math.min(20, player.getFoodLevel() + 8));
                player.setSaturation(Math.min(20f, player.getSaturation() + 8.0f));
                player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0.05);
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.5f);
            }
            case BeekeeperItems.ID_HONEY_MEAD -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 60 * 20, 0, true, true, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60 * 20, 0, true, true, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 4 * 20, 0, true, false, false));
                player.setFreezeTicks(0);
                player.getWorld().spawnParticle(Particle.WAX_ON, player.getLocation().add(0, 1, 0), 10, 0.35, 0.4, 0.35, 0.02);
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1.0f, 0.85f);
            }
            case BeekeeperItems.ID_HONEY_TEA -> {
                for (PotionEffect active : new ArrayList<>(player.getActivePotionEffects())) {
                    if (BeekeeperItems.isNegativeEffect(active.getType())) {
                        player.removePotionEffect(active.getType());
                    }
                }
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 12 * 20, 0, true, true, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30 * 20, 0, true, true, true));
                player.setFreezeTicks(0);
                player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.2, 0), 6, 0.3, 0.3, 0.3, 0.02);
                player.playSound(player.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.7f, 1.4f);
            }
            case BeekeeperItems.ID_HONEY_GINGERBREAD -> {
                player.setFoodLevel(Math.min(20, player.getFoodLevel() + 6));
                player.setSaturation(Math.min(20f, player.getSaturation() + 7.0f));
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 30 * 20, 0, true, true, true));
                player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 6, 0.3, 0.3, 0.3, 0.02);
            }
            default -> {
            }
        }
    }

    /**
     * Periodic task (every 15 seconds):
     * - Passive honey generation for upgraded hives (and heated lvl 1 hives) even during snow/rain.
     * - Crop pollination around Level 2 and Level 3 hives.
     */
    public void tickLoadedHives() {
        long now = System.currentTimeMillis();
        smokedHivesUntil.entrySet().removeIf(e -> e.getValue() < now);

        for (World world : Bukkit.getWorlds()) {
            boolean badWeather = world.hasStorm() || world.isThundering();
            for (Chunk chunk : world.getLoadedChunks()) {
                for (BlockState state : chunk.getTileEntities()) {
                    if (!(state instanceof org.bukkit.block.Beehive hiveTile)) {
                        continue;
                    }
                    Block block = hiveTile.getBlock();
                    if (!(block.getBlockData() instanceof org.bukkit.block.data.type.Beehive hiveData)) {
                        continue;
                    }
                    int level = getHiveLevel(block);
                    int beesInside = hiveTile.getEntityCount();

                    // 1. Passive honey step (works in snow/rain for lvl 2+ or heated lvl 1)
                    if (hiveData.getHoneyLevel() < hiveData.getMaximumHoneyLevel()) {
                        boolean hasBeesOrUpgraded = beesInside > 0 || (level >= 2 && hasNearbyBees(block.getLocation(), 12));
                        if (hasBeesOrUpgraded) {
                            boolean heated = level >= 2 || hasNearbyHeatSource(block, 5);
                            if (HiveLogic.canProducePassiveHoney(level, badWeather, heated)) {
                                if (random.nextDouble() < HiveLogic.passiveHoneyStepChance(level)) {
                                    hiveData.setHoneyLevel(hiveData.getHoneyLevel() + 1);
                                    block.setBlockData(hiveData, false);
                                    if (level >= 3) {
                                        block.getWorld().spawnParticle(Particle.FALLING_HONEY,
                                                block.getLocation().add(0.5, 0.2, 0.5), 4, 0.3, 0.1, 0.3, 0.01);
                                    }
                                }
                            }
                        }
                    }

                    // 2. Active crop pollination for Level 2 (r=5) and Level 3 (r=8)
                    int radius = HiveLogic.pollinationRadius(level);
                    if (radius > 0 && (beesInside > 0 || hasNearbyBees(block.getLocation(), 12))) {
                        pollinateCropsNear(block, radius, level >= 3 ? 3 : 1);
                    }
                }
            }
        }
    }

    private void applyHoneyEffects(Player player, HoneyType type) {
        for (HoneyType.EffectSpec eff : type.effects()) {
            PotionEffect pe = eff.toPotionEffect();
            if (pe != null) {
                player.addPotionEffect(pe);
            }
        }
        if (type.curesPoison()) {
            player.removePotionEffect(PotionEffectType.POISON);
        }
        if (type == HoneyType.WITHER) {
            player.removePotionEffect(PotionEffectType.WITHER);
        }
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + Math.max(0, type.nutrition() - 6)));
        player.setSaturation(Math.min(20f, player.getSaturation() + Math.max(0f, type.saturation() - 1.2f)));
        player.getWorld().spawnParticle(type.particle(), player.getLocation().add(0, 1.0, 0), 12, 0.35, 0.4, 0.35, 0.03);
        player.playSound(player.getLocation(), Sound.ITEM_HONEY_BOTTLE_DRINK, 1.0f, 1.1f);
    }

    private boolean handleHoneyHarvest(Player player, ItemStack hand, Block block) {
        if (!(block.getBlockData() instanceof org.bukkit.block.data.type.Beehive hiveData)) {
            return false;
        }
        if (hiveData.getHoneyLevel() < hiveData.getMaximumHoneyLevel()) {
            return false;
        }

        int level = getHiveLevel(block);
        HoneyType honeyType = detectHiveHoneyType(block);
        int bottles = HiveLogic.computeHoneyBottleYield(level, random.nextDouble());

        // Reset honey level to 0
        hiveData.setHoneyLevel(0);
        block.setBlockData(hiveData, true);

        // Consume 1 glass bottle (unless creative)
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }

        // Give custom honey bottles
        ItemStack honeyStack = items.createHoneyBottle(honeyType, bottles);
        giveOrDrop(player, honeyStack);

        // Bonus Royal Jelly roll
        if (random.nextDouble() < HiveLogic.royalJellyChance(level)) {
            giveOrDrop(player, items.createRoyalJelly(1));
            player.sendMessage("§6✦ [Пасека] §fВам повезло! Вы собрали §6Маточное молочко§f!");
        }

        // Bonus Royal Honey roll (Level 3 only)
        if (random.nextDouble() < HiveLogic.royalHoneyBonusChance(level)) {
            giveOrDrop(player, items.createHoneyBottle(HoneyType.ROYAL, 1));
            player.sendMessage("§6§l✦ [Царская пасека] §fУлей подарил §6§lЦарский мёд§f!");
        }

        Location loc = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawnParticle(honeyType.particle(), loc, 14, 0.35, 0.35, 0.35, 0.02);
        player.playSound(loc, Sound.ITEM_BOTTLE_FILL, 1.0f, 1.05f);
        player.sendMessage("§e[Пасека] §fСобрано: " + honeyType.displayName() + " §7×" + bottles);

        // Aggro bees only if unprotected
        boolean wearingHat = isWearingBeekeeperHat(player);
        boolean campfire = hasCampfireBelow(block);
        boolean smoked = isHiveSmoked(block);
        if (HiveLogic.shouldBeesAggro(level, wearingHat, campfire, smoked)) {
            aggroNearbyBees(block, player);
        }
        return true;
    }

    private boolean handleHoneycombShear(Player player, ItemStack shears, Block block) {
        if (!(block.getBlockData() instanceof org.bukkit.block.data.type.Beehive hiveData)) {
            return false;
        }
        if (hiveData.getHoneyLevel() < hiveData.getMaximumHoneyLevel()) {
            return false;
        }

        int level = getHiveLevel(block);
        hiveData.setHoneyLevel(0);
        block.setBlockData(hiveData, true);

        int combs = level >= 3 ? 5 : (level == 2 ? 4 : 3);
        Location dropLoc = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().dropItemNaturally(dropLoc, new ItemStack(Material.HONEYCOMB, combs));

        if (random.nextDouble() < HiveLogic.royalJellyChance(level)) {
            block.getWorld().dropItemNaturally(dropLoc, items.createRoyalJelly(1));
            player.sendMessage("§6✦ [Пасека] §fИз сот выпало §6Маточное молочко§f!");
        }

        damageTool(player, shears);
        player.playSound(dropLoc, Sound.BLOCK_BEEHIVE_SHEAR, 1.0f, 1.0f);

        boolean wearingHat = isWearingBeekeeperHat(player);
        boolean campfire = hasCampfireBelow(block);
        boolean smoked = isHiveSmoked(block);
        if (HiveLogic.shouldBeesAggro(level, wearingHat, campfire, smoked)) {
            aggroNearbyBees(block, player);
        }
        return true;
    }

    private void handleHiveUpgrade(Player player, ItemStack hand, String itemId, Block block) {
        int current = getHiveLevel(block);
        int next = HiveLogic.nextLevelForUpgradeItem(current, itemId);
        if (next < 0) {
            if (current >= HiveLogic.MAX_LEVEL) {
                player.sendMessage("§6[Пасека] §fЭтот улей уже максимального уровня (§6§lЦарская пасека§f)!");
            } else if (BeekeeperItems.ID_HIVE_UPGRADE_T3.equals(itemId) && current == 1) {
                player.sendMessage("§e[Пасека] §fСначала улучшите улей до §eУр. 2 §fс помощью §eМедовой рамки§f.");
            } else {
                player.sendMessage("§e[Пасека] §fЭта рамка не подходит для текущего уровня улья (Ур. " + current + ").");
            }
            return;
        }

        setHiveLevel(block, next);
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        Location loc = block.getLocation().add(0.5, 0.6, 0.5);
        block.getWorld().spawnParticle(next >= 3 ? Particle.TOTEM_OF_UNDYING : Particle.WAX_ON, loc, 20, 0.4, 0.4, 0.4, 0.05);
        player.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 0.9f, next >= 3 ? 1.3f : 1.1f);
        player.sendMessage("§a[Пасека] §fУлей улучшен до " + HiveLogic.levelTitle(next) + "§f!");
    }

    private void inspectHive(Player player, Block block) {
        int level = getHiveLevel(block);
        int honey = 0;
        int maxHoney = 5;
        if (block.getBlockData() instanceof org.bukkit.block.data.type.Beehive hiveData) {
            honey = hiveData.getHoneyLevel();
            maxHoney = hiveData.getMaximumHoneyLevel();
        }
        int beesInside = 0;
        int maxBees = 3;
        if (block.getState() instanceof org.bukkit.block.Beehive hiveTile) {
            beesInside = hiveTile.getEntityCount();
            maxBees = hiveTile.getMaxEntities();
        }
        HoneyType predicted = detectHiveHoneyType(block);
        boolean calm = !HiveLogic.shouldBeesAggro(level, isWearingBeekeeperHat(player), hasCampfireBelow(block), isHiveSmoked(block));

        player.sendMessage("§6═════ Осмотр улья ═════");
        player.sendMessage("§7Статус: " + HiveLogic.levelTitle(level));
        player.sendMessage("§7Пчёл внутри: §e" + beesInside + "/" + maxBees + " §8| §7Мёд: §6" + honey + "/" + maxHoney);
        player.sendMessage("§7Сорт мёда по цветам вокруг: " + predicted.displayName());
        player.sendMessage("§7Безопасный сбор: " + (calm ? "§aДа (пчёлы спокойны)" : "§cНет (нужен костёр, дымарь или шляпа)"));
        if (level < 3) {
            player.sendMessage("§8Подсказка: ПКМ " + (level == 1 ? "Медовой рамкой" : "Царской рамкой") + " для улучшения.");
        }
    }

    private void useBeeSmoker(Player player, ItemStack hand) {
        Location center = player.getLocation().add(0, 1.0, 0);
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center, 28, 1.4, 0.6, 1.4, 0.02);
        player.playSound(center, Sound.BLOCK_CAMPFIRE_CRACKLE, 1.0f, 0.9f);

        int calmedBees = 0;
        for (Entity entity : world.getNearbyEntities(center, 10, 8, 10)) {
            if (entity instanceof Bee bee) {
                bee.setAnger(0);
                bee.setTarget(null);
                calmedBees++;
            }
        }

        int smokedHives = 0;
        int bx = center.getBlockX();
        int by = center.getBlockY();
        int bz = center.getBlockZ();
        long until = System.currentTimeMillis() + SMOKER_DURATION_MS;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    Block b = world.getBlockAt(bx + dx, by + dy, bz + dz);
                    if (isHiveBlock(b.getType())) {
                        smokedHivesUntil.put(blockKey(b), until);
                        smokedHives++;
                    }
                }
            }
        }

        damageTool(player, hand);
        player.sendMessage("§f[Дымарь] §7Успокоено пчёл: §a" + calmedBees + "§7, окурено ульев: §e" + smokedHives + " §7(60 сек).");
    }

    private boolean tryReleaseBeeFromNet(Player player, ItemStack hand, Block clicked, org.bukkit.util.Vector faceOffset) {
        ItemMeta meta = hand.getItemMeta();
        if (meta == null) {
            return false;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String encoded = pdc.get(items.caughtBeeDataKey, PersistentDataType.STRING);
        if (encoded == null || encoded.isBlank()) {
            return false;
        }

        String[] parts = encoded.split("\\|", -1);
        boolean baby = parts.length > 0 && "1".equals(parts[0]);
        boolean nectar = parts.length > 1 && "1".equals(parts[1]);
        double health = 10.0;
        if (parts.length > 2) {
            try {
                health = Math.max(1.0, Math.min(10.0, Double.parseDouble(parts[2])));
            } catch (NumberFormatException ignored) {
            }
        }
        String customName = parts.length > 3 ? parts[3] : "";

        Location spawnLoc = clicked.getLocation().add(0.5 + faceOffset.getX(), 0.5 + faceOffset.getY(), 0.5 + faceOffset.getZ());
        Bee bee = (Bee) clicked.getWorld().spawnEntity(spawnLoc, EntityType.BEE);
        if (baby) {
            bee.setBaby();
        } else {
            bee.setAdult();
        }
        bee.setHasNectar(nectar);
        bee.setHealth(health);
        if (!customName.isEmpty()) {
            bee.setCustomName(customName);
        }

        // If right-clicked on a hive with room, put the bee directly inside!
        boolean insertedIntoHive = false;
        if (isHiveBlock(clicked.getType()) && clicked.getState() instanceof org.bukkit.block.Beehive hiveTile) {
            if (hiveTile.getEntityCount() < hiveTile.getMaxEntities()) {
                bee.setHive(clicked.getLocation());
                hiveTile.addEntity(bee);
                hiveTile.update();
                insertedIntoHive = true;
            }
        }

        pdc.remove(items.caughtBeeDataKey);
        meta.setDisplayName("§aСачок для пчёл");
        meta.setLore(List.of(
                "§7Аккуратно переносит пчёл на новую пасеку.",
                "§a• ПКМ по пчеле: поймать в сачок",
                "§a• ПКМ по улью/блоку: выпустить пчелу",
                "§8Статус: §7пуст"
        ));
        hand.setItemMeta(meta);

        clicked.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, spawnLoc, 8, 0.3, 0.3, 0.3, 0.02);
        player.playSound(spawnLoc, Sound.BLOCK_BEEHIVE_ENTER, 0.9f, 1.2f);
        player.sendMessage(insertedIntoHive
                ? "§a[Пасека] §fПчела аккуратно поселена прямо в улей!"
                : "§a[Пасека] §fПчела выпущена на волю!");
        return true;
    }

    private boolean tryWaxCopperBlock(Player player, ItemStack hand, Block block) {
        String name = block.getType().name();
        if (!name.contains("COPPER") || name.startsWith("WAXED_")) {
            return false;
        }
        Material waxed = Material.matchMaterial("WAXED_" + name);
        if (waxed == null) {
            return false;
        }
        BlockData oldData = block.getBlockData();
        BlockData newData = Bukkit.createBlockData(waxed);
        try {
            // Preserve slab/stairs/trapdoor/door state via string merge if possible
            String oldStr = oldData.getAsString();
            int bracket = oldStr.indexOf('[');
            if (bracket >= 0) {
                newData = Bukkit.createBlockData(waxed.getKey().toString() + oldStr.substring(bracket));
            }
        } catch (IllegalArgumentException ignored) {
        }
        block.setBlockData(newData, true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        Location loc = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawnParticle(Particle.WAX_ON, loc, 12, 0.4, 0.4, 0.4, 0.02);
        player.playSound(loc, Sound.ITEM_HONEYCOMB_WAX_ON, 1.0f, 1.0f);
        return true;
    }

    private HoneyType detectHiveHoneyType(Block hiveBlock) {
        World world = hiveBlock.getWorld();
        int bx = hiveBlock.getX();
        int by = hiveBlock.getY();
        int bz = hiveBlock.getZ();
        Map<Material, Integer> counts = new EnumMap<>(Material.class);

        for (int dx = -FLOWER_SCAN_RADIUS; dx <= FLOWER_SCAN_RADIUS; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -FLOWER_SCAN_RADIUS; dz <= FLOWER_SCAN_RADIUS; dz++) {
                    Material mat = world.getBlockAt(bx + dx, by + dy, bz + dz).getType();
                    if (HoneyType.matchFlower(mat) != null) {
                        counts.merge(mat, 1, Integer::sum);
                    }
                }
            }
        }
        String biomeKey = hiveBlock.getBiome().getKey().getKey();
        return HoneyType.resolveFromFlowersAndBiome(counts, biomeKey, by);
    }

    private void pollinateCropsNear(Block hiveBlock, int radius, int attempts) {
        World world = hiveBlock.getWorld();
        int bx = hiveBlock.getX();
        int by = hiveBlock.getY();
        int bz = hiveBlock.getZ();

        for (int i = 0; i < attempts; i++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            for (int dy = -2; dy <= 2; dy++) {
                Block candidate = world.getBlockAt(bx + dx, by + dy, bz + dz);
                if (isPollinatableCrop(candidate.getType()) && candidate.getBlockData() instanceof Ageable ageable) {
                    if (ageable.getAge() < ageable.getMaximumAge()) {
                        ageable.setAge(ageable.getAge() + 1);
                        candidate.setBlockData(ageable, true);
                        world.spawnParticle(Particle.HAPPY_VILLAGER,
                                candidate.getLocation().add(0.5, 0.5, 0.5), 4, 0.25, 0.25, 0.25, 0.01);
                    }
                    break;
                }
            }
        }
    }

    private static boolean isPollinatableCrop(Material type) {
        return switch (type) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, SWEET_BERRY_BUSH, MELON_STEM, PUMPKIN_STEM, TORCHFLOWER_CROP, PITCHER_CROP -> true;
            default -> false;
        };
    }

    public int getHiveLevel(Block block) {
        if (block.getState() instanceof org.bukkit.block.Beehive tile) {
            Integer val = tile.getPersistentDataContainer().get(hiveLevelKey, PersistentDataType.INTEGER);
            if (val != null) {
                return HiveLogic.clampLevel(val);
            }
        }
        return 1;
    }

    public void setHiveLevel(Block block, int level) {
        if (block.getState() instanceof org.bukkit.block.Beehive tile) {
            tile.getPersistentDataContainer().set(hiveLevelKey, PersistentDataType.INTEGER, HiveLogic.clampLevel(level));
            tile.update();
        }
    }

    private boolean isWearingBeekeeperHat(Player player) {
        ItemStack helmet = player.getInventory().getHelmet();
        return BeekeeperItems.ID_BEEKEEPER_HAT.equals(items.getItemId(helmet));
    }

    private boolean hasCampfireBelow(Block hive) {
        for (int dy = 1; dy <= 5; dy++) {
            Block below = hive.getRelative(0, -dy, 0);
            if (below.getType() == Material.CAMPFIRE || below.getType() == Material.SOUL_CAMPFIRE) {
                if (below.getBlockData() instanceof Campfire cf && cf.isLit()) {
                    return true;
                }
            }
            if (below.getType().isOccluding() && below.getType() != Material.HAY_BLOCK) {
                return false;
            }
        }
        return false;
    }

    private boolean hasNearbyHeatSource(Block hive, int radius) {
        World world = hive.getWorld();
        int bx = hive.getX();
        int by = hive.getY();
        int bz = hive.getZ();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -3; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Material m = world.getBlockAt(bx + dx, by + dy, bz + dz).getType();
                    if (m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE
                            || m == Material.LANTERN || m == Material.SOUL_LANTERN
                            || m == Material.GLOWSTONE || m == Material.SHROOMLIGHT) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean hasNearbyBees(Location center, double radius) {
        World world = center.getWorld();
        if (world == null) {
            return false;
        }
        for (Entity entity : world.getNearbyEntities(center, radius, radius, radius)) {
            if (entity instanceof Bee) {
                return true;
            }
        }
        return false;
    }

    private void aggroNearbyBees(Block hive, Player player) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (hive.getState() instanceof org.bukkit.block.Beehive tile) {
            tile.releaseEntities();
        }
        Location loc = hive.getLocation().add(0.5, 0.5, 0.5);
        for (Entity entity : hive.getWorld().getNearbyEntities(loc, 10, 8, 10)) {
            if (entity instanceof Bee bee) {
                bee.setAnger(400);
                bee.setTarget(player);
            }
        }
    }

    private boolean isHiveSmoked(Block block) {
        Long until = smokedHivesUntil.get(blockKey(block));
        return until != null && until > System.currentTimeMillis();
    }

    private static String blockKey(Block block) {
        return block.getWorld().getName() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }

    private static boolean isHiveBlock(Material type) {
        return type == Material.BEEHIVE || type == Material.BEE_NEST;
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
        for (ItemStack rem : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
    }

    private static void damageTool(Player player, ItemStack tool) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        ItemMeta meta = tool.getItemMeta();
        if (meta instanceof Damageable dmg) {
            int max = tool.getType().getMaxDurability();
            if (max > 0) {
                int next = dmg.getDamage() + 1;
                if (next >= max) {
                    tool.setAmount(0);
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
                } else {
                    dmg.setDamage(next);
                    tool.setItemMeta(meta);
                }
            }
        }
    }
}
