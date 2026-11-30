package com.fastharvest;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class HarvestListener implements Listener {

    private final FastHarvestPlugin plugin;
    private final Enchantment silkTouchEnchant;
    private final Enchantment unbreakingEnchant;
    private final Particle blockParticle;

    public HarvestListener(FastHarvestPlugin plugin) {
        this.plugin = plugin;
        this.silkTouchEnchant = resolveEnchantment("silk_touch");
        this.unbreakingEnchant = resolveEnchantment("unbreaking");
        this.blockParticle = resolveBlockParticle();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking()) return;
        if (player.getGameMode() != GameMode.SURVIVAL) return;
        if (!player.hasPermission("fastharvest.use")) return;
        if (!plugin.isPlayerEnabled(player.getUniqueId())) return;

        Block startBlock = event.getBlock();
        Material type = startBlock.getType();
        ItemStack tool = player.getInventory().getItemInMainHand();

        if (plugin.getConfig().getBoolean("tree.enabled", true)
                && Tag.LOGS.isTagged(type)
                && isAxe(tool.getType())) {
            handleTreeChop(event, player, startBlock, tool);
        } else if (plugin.getConfig().getBoolean("ore.enabled", true)
                && isOre(type)
                && isPickaxe(tool.getType())) {
            handleOreMine(event, player, startBlock, tool);
        }
    }

    private void handleTreeChop(BlockBreakEvent event, Player player, Block startBlock, ItemStack tool) {
        int maxLogs = plugin.getConfig().getInt("tree.max-logs", 192);
        boolean requireLeaves = plugin.getConfig().getBoolean("tree.require-leaves", true);

        List<Block> logs = findConnectedLogs(startBlock, maxLogs);
        if (requireLeaves && !hasNaturalLeavesNearby(logs)) {
            return;
        }

        // Tu dong cho go block dau tien vao tui do
        event.setDropItems(false);
        collectDropsToInventory(player, startBlock, tool);

        List<Location> choppedLocations = new ArrayList<>();
        choppedLocations.add(startBlock.getLocation());

        boolean preventBreak = plugin.getConfig().getBoolean("general.prevent-tool-break", false);

        for (Block log : logs) {
            if (log.equals(startBlock)) continue;
            if (!consumeDurability(player, tool, preventBreak)) break;

            collectDropsToInventory(player, log, tool);
            log.setType(Material.AIR, true);
            choppedLocations.add(log.getLocation());
        }

        playSoundSafe(player, startBlock.getLocation(), "block.wood.break", 0.8f, 1.0f);

        if (plugin.getConfig().getBoolean("tree.fast-leaf-decay", true)) {
            scheduleFastLeafDecay(choppedLocations);
        }
    }

    private void handleOreMine(BlockBreakEvent event, Player player, Block startBlock, ItemStack tool) {
        int maxOres = plugin.getConfig().getInt("ore.max-ores", 64);
        boolean groupDeepslate = plugin.getConfig().getBoolean("ore.group-deepslate", true);
        boolean preventBreak = plugin.getConfig().getBoolean("general.prevent-tool-break", false);
        boolean hasSilkTouch = silkTouchEnchant != null && tool.getEnchantmentLevel(silkTouchEnchant) > 0;

        List<Block> vein = findConnectedOres(startBlock, maxOres, groupDeepslate);

        // Tu dong cho quang va kinh nghiem vao nguoi choi
        event.setDropItems(false);
        event.setExpToDrop(0);

        int totalExp = 0;
        boolean startYieldedDrop = collectDropsToInventory(player, startBlock, tool);
        if (!hasSilkTouch && startYieldedDrop) {
            totalExp += getOreExp(startBlock.getType());
        }

        for (Block ore : vein) {
            if (ore.equals(startBlock)) continue;
            if (!consumeDurability(player, tool, preventBreak)) break;

            boolean yielded = collectDropsToInventory(player, ore, tool);
            if (!hasSilkTouch && yielded) {
                totalExp += getOreExp(ore.getType());
            }
            ore.setType(Material.AIR, true);
        }

        if (totalExp > 0) {
            player.giveExp(totalExp);
            playSoundSafe(player, player.getLocation(), "entity.experience_orb.pickup", 0.4f, 1.2f);
        }
    }

    private List<Block> findConnectedLogs(Block start, int max) {
        List<Block> result = new ArrayList<>();
        Set<Block> visited = new HashSet<>();
        Queue<Block> queue = new ArrayDeque<>();

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && result.size() < max) {
            Block current = queue.poll();
            result.add(current);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block neighbor = current.getRelative(dx, dy, dz);
                        if (!visited.contains(neighbor) && Tag.LOGS.isTagged(neighbor.getType())) {
                            visited.add(neighbor);
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }
        return result;
    }

    private boolean hasNaturalLeavesNearby(List<Block> logs) {
        for (Block log : logs) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        Block b = log.getRelative(dx, dy, dz);
                        if (Tag.LEAVES.isTagged(b.getType()) && b.getBlockData() instanceof Leaves leaves) {
                            if (!leaves.isPersistent()) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private void scheduleFastLeafDecay(List<Location> logLocations) {
        int radius = plugin.getConfig().getInt("tree.leaf-radius", 4);
        int perTick = Math.max(1, plugin.getConfig().getInt("tree.leaves-per-tick", 6));

        new BukkitRunnable() {
            @Override
            public void run() {
                Set<Block> leafSet = new LinkedHashSet<>();
                for (Location loc : logLocations) {
                    if (loc.getWorld() == null) continue;
                    Block center = loc.getBlock();
                    for (int dx = -radius; dx <= radius; dx++) {
                        for (int dy = -2; dy <= radius; dy++) {
                            for (int dz = -radius; dz <= radius; dz++) {
                                Block b = center.getRelative(dx, dy, dz);
                                if (Tag.LEAVES.isTagged(b.getType()) && b.getBlockData() instanceof Leaves leaves) {
                                    if (!leaves.isPersistent() && !hasLogNearby(b, 3)) {
                                        leafSet.add(b);
                                    }
                                }
                            }
                        }
                    }
                }

                if (leafSet.isEmpty()) return;
                List<Block> leafList = new ArrayList<>(leafSet);
                Collections.shuffle(leafList);
                Queue<Block> decayQueue = new ArrayDeque<>(leafList);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        int count = 0;
                        while (!decayQueue.isEmpty() && count < perTick) {
                            Block leaf = decayQueue.poll();
                            if (Tag.LEAVES.isTagged(leaf.getType()) && leaf.getBlockData() instanceof Leaves leaves) {
                                if (!leaves.isPersistent() && !hasLogNearby(leaf, 3)) {
                                    spawnBlockParticleSafe(leaf);
                                    leaf.breakNaturally();
                                    count++;
                                }
                            }
                        }
                        if (decayQueue.isEmpty()) {
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 1L, 2L);
            }
        }.runTaskLater(plugin, 2L);
    }

    private boolean hasLogNearby(Block block, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Tag.LOGS.isTagged(block.getRelative(dx, dy, dz).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private List<Block> findConnectedOres(Block start, int max, boolean groupDeepslate) {
        List<Block> result = new ArrayList<>();
        Set<Block> visited = new HashSet<>();
        Queue<Block> queue = new ArrayDeque<>();
        String baseOre = normalizeOreName(start.getType(), groupDeepslate);

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && result.size() < max) {
            Block current = queue.poll();
            result.add(current);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block neighbor = current.getRelative(dx, dy, dz);
                        if (!visited.contains(neighbor)
                                && isOre(neighbor.getType())
                                && normalizeOreName(neighbor.getType(), groupDeepslate).equals(baseOre)) {
                            visited.add(neighbor);
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }
        return result;
    }

    private String normalizeOreName(Material mat, boolean groupDeepslate) {
        String name = mat.name();
        if (groupDeepslate && name.startsWith("DEEPSLATE_")) {
            return name.substring("DEEPSLATE_".length());
        }
        return name;
    }

    private boolean collectDropsToInventory(Player player, Block block, ItemStack tool) {
        Collection<ItemStack> drops = block.getDrops(tool, player);
        if (drops.isEmpty()) return false;

        boolean addedAny = false;
        for (ItemStack drop : drops) {
            if (drop == null || drop.getType().isAir()) continue;
            addedAny = true;
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(drop);
            for (ItemStack extra : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), extra);
            }
        }
        return addedAny;
    }

    private boolean consumeDurability(Player player, ItemStack tool, boolean preventBreak) {
        if (tool == null || tool.getType().isAir()) return false;
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof Damageable damageable) || meta.isUnbreakable()) return true;

        int maxDurability = tool.getType().getMaxDurability();
        if (maxDurability <= 0) return true;

        int currentDamage = damageable.getDamage();
        if (preventBreak && currentDamage >= maxDurability - 1) {
            return false;
        }

        int unbreaking = unbreakingEnchant != null ? tool.getEnchantmentLevel(unbreakingEnchant) : 0;
        if (unbreaking > 0 && ThreadLocalRandom.current().nextInt(unbreaking + 1) != 0) {
            return true;
        }

        int newDamage = currentDamage + 1;
        if (newDamage >= maxDurability) {
            player.getInventory().setItemInMainHand(null);
            playSoundSafe(player, player.getLocation(), "entity.item.break", 1.0f, 1.0f);
            return false;
        }

        damageable.setDamage(newDamage);
        tool.setItemMeta(meta);
        return true;
    }

    private int getOreExp(Material mat) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (mat.name()) {
            case "COAL_ORE", "DEEPSLATE_COAL_ORE" -> rng.nextInt(0, 3);
            case "NETHER_GOLD_ORE" -> rng.nextInt(0, 2);
            case "REDSTONE_ORE", "DEEPSLATE_REDSTONE_ORE" -> rng.nextInt(1, 6);
            case "LAPIS_ORE", "DEEPSLATE_LAPIS_ORE", "NETHER_QUARTZ_ORE" -> rng.nextInt(2, 6);
            case "DIAMOND_ORE", "DEEPSLATE_DIAMOND_ORE", "EMERALD_ORE", "DEEPSLATE_EMERALD_ORE" -> rng.nextInt(3, 8);
            default -> 0;
        };
    }

    private boolean isOre(Material mat) {
        String name = mat.name();
        return name.endsWith("_ORE") || name.equals("ANCIENT_DEBRIS");
    }

    private boolean isAxe(Material mat) {
        return mat.name().endsWith("_AXE");
    }

    private boolean isPickaxe(Material mat) {
        return mat.name().endsWith("_PICKAXE");
    }

    private Enchantment resolveEnchantment(String minecraftKey) {
        NamespacedKey key = NamespacedKey.minecraft(minecraftKey);
        try {
            Enchantment ench = Registry.ENCHANTMENT.get(key);
            if (ench != null) return ench;
        } catch (Throwable ignored) {
        }
        try {
            @SuppressWarnings("deprecation")
            Enchantment legacy = Enchantment.getByKey(key);
            return legacy;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Particle resolveBlockParticle() {
        for (String name : new String[]{"BLOCK", "BLOCK_CRACK"}) {
            try {
                return Particle.valueOf(name);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    private void spawnBlockParticleSafe(Block block) {
        if (blockParticle == null) return;
        try {
            block.getWorld().spawnParticle(
                    blockParticle,
                    block.getLocation().add(0.5, 0.5, 0.5),
                    4, 0.25, 0.25, 0.25,
                    block.getBlockData()
            );
        } catch (Throwable ignored) {
        }
    }

    private void playSoundSafe(Player player, Location location, String soundKey, float volume, float pitch) {
        try {
            player.playSound(location, soundKey, volume, pitch);
        } catch (Throwable ignored) {
        }
    }
}
