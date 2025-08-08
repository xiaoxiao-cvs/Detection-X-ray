package com.xraydetection.listeners;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.MiningEvent;
import com.xraydetection.data.models.PunishmentRecord;
import com.xraydetection.managers.MiningSessionManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 挖矿事件监听器
 * 监听玩家的方块破坏事件，收集挖矿数据
 */
public class MiningListener implements Listener {
    
    private final XRayDetectionPlugin plugin;
    
    // 监控的矿物类型
    private final Set<Material> monitoredOres;
    
    // 常见方块类型（用于对比分析）
    private final Set<Material> commonBlocks;
    
    // 玩家最后挖矿时间缓存（用于防止重复处理）
    private final ConcurrentHashMap<UUID, Long> lastMiningTime;
    
    // 限制挖矿的玩家
    private final Set<UUID> restrictedPlayers;
    
    public MiningListener(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.lastMiningTime = new ConcurrentHashMap<>();
        this.restrictedPlayers = ConcurrentHashMap.newKeySet();
        
        // 从配置文件读取监控的矿物类型
        List<String> oreNames = plugin.getConfigManager().getStringList("detection.monitored_ores");
        this.monitoredOres = ConcurrentHashMap.newKeySet();
        
        for (String oreName : oreNames) {
            try {
                Material ore = Material.valueOf(oreName.toUpperCase());
                monitoredOres.add(ore);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("未知的矿物类型: " + oreName);
            }
        }
        
        // 如果配置为空，使用默认矿物
        if (monitoredOres.isEmpty()) {
            monitoredOres.addAll(Arrays.asList(
                Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
                Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE,
                Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
                Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
                Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE,
                Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
                Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
                Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE,
                Material.ANCIENT_DEBRIS, Material.NETHER_QUARTZ_ORE,
                Material.NETHER_GOLD_ORE
            ));
        }
        
        // 初始化常见方块类型
        this.commonBlocks = ConcurrentHashMap.newKeySet();
        this.commonBlocks.addAll(Arrays.asList(
            Material.STONE, Material.COBBLESTONE, Material.DIRT,
            Material.GRAVEL, Material.SAND, Material.GRANITE,
            Material.DIORITE, Material.ANDESITE, Material.DEEPSLATE,
            Material.COBBLED_DEEPSLATE, Material.TUFF
        ));
        
        plugin.getLogger().info("监控矿物类型: " + monitoredOres.size() + " 种");
    }
    
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        
        // 检查是否为监控的方块类型
        if (!shouldMonitorBlock(block.getType())) {
            return;
        }
        
        plugin.getLogManager().logDebug("检测到玩家 " + player.getName() + " 破坏方块: " + block.getType() + 
            " 位置: (" + block.getX() + ", " + block.getY() + ", " + block.getZ() + ")", player.getName());
        
        // 获取会话管理器
        MiningSessionManager sessionManager = plugin.getSessionManager();
        
        // 检查玩家是否有绕过权限
        if (player.hasPermission("xraydetection.bypass")) {
            plugin.getLogManager().logDebug("玩家 " + player.getName() + " 拥有绕过权限，跳过检测", player.getName());
            return;
        }
        
        // 检查世界是否在监控列表中
        if (!isWorldMonitored(player.getWorld().getName())) {
            plugin.getLogManager().logDebug("世界 " + player.getWorld().getName() + " 不在监控列表中", player.getName());
            return;
        }
        
        // 防止重复处理（同一毫秒内的多次事件）
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        Long lastTime = lastMiningTime.get(playerId);
        
        if (lastTime != null && (currentTime - lastTime) < 50) { // 50毫秒内的重复事件
            plugin.getLogManager().logDebug("检测到重复事件，跳过处理 (间隔: " + (currentTime - lastTime) + "ms)", player.getName());
            return;
        }
        lastMiningTime.put(playerId, currentTime);
        
        // 检查玩家是否被限制挖矿
        if (isPlayerRestricted(player, block)) {
            plugin.getLogManager().logDebug("玩家 " + player.getName() + " 被限制挖矿，取消事件", player.getName());
            event.setCancelled(true);
            sendRestrictionMessage(player, block.getType());
            return;
        }
        
        // 创建挖矿事件记录
        MiningEvent miningEvent = new MiningEvent(
            player.getUniqueId(),
            block.getLocation(),
            block.getType(),
            System.currentTimeMillis(),
            player.getLocation(),
            player.getLocation().getYaw(),
            player.getLocation().getPitch(),
            player.getInventory().getItemInMainHand(),
            block.getLightLevel(),
            player.hasPotionEffect(PotionEffectType.NIGHT_VISION)
        );
        
        plugin.getLogManager().logDebug("创建挖矿事件记录 - 方块类型: " + block.getType() + 
            ", 光照等级: " + block.getLightLevel() + 
            ", 夜视效果: " + player.hasPotionEffect(PotionEffectType.NIGHT_VISION) + 
            ", 工具: " + (player.getInventory().getItemInMainHand().getType()), player.getName());
        
        // 异步保存数据（避免影响游戏性能）
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                plugin.getLogManager().logDebug("开始异步保存挖矿事件数据", player.getName());
                
                // 保存挖矿事件
                plugin.getDataManager().saveMiningEvent(miningEvent);
                
                // 添加到挖矿会话
                sessionManager.handleMiningEvent(miningEvent);
                
                plugin.getLogManager().logDebug("挖矿事件数据保存完成", player.getName());
                
                // 如果是贵重矿物，立即进行检测
                if (miningEvent.isValuableOre()) {
                    plugin.getLogManager().logDebug("检测到贵重矿物 " + block.getType() + "，触发立即检测", player.getName());
                    performImmediateDetection(playerId);
                } else {
                    plugin.getLogManager().logDebug("普通方块 " + block.getType() + "，不触发立即检测", player.getName());
                }
            } catch (Exception e) {
                plugin.getLogger().warning("处理挖矿事件时发生错误: " + e.getMessage());
                plugin.getLogManager().logDebug("处理挖矿事件时发生错误: " + e.getMessage(), player.getName());
            }
        });
    }
    
    /**
     * 检查是否应该监控该方块类型
     */
    private boolean shouldMonitorBlock(Material blockType) {
        // 监控所有矿物和石头类方块
        return monitoredOres.contains(blockType) || 
               blockType == Material.STONE || 
               blockType == Material.DEEPSLATE ||
               blockType == Material.COBBLESTONE ||
               blockType == Material.COBBLED_DEEPSLATE ||
               blockType == Material.NETHERRACK ||
               blockType == Material.END_STONE;
    }
    
    /**
     * 检查世界是否在监控列表中
     */
    private boolean isWorldMonitored(String worldName) {
        List<String> monitoredWorlds = plugin.getConfigManager().getStringList("worlds.monitored");
        
        // 如果列表为空，监控所有世界
        if (monitoredWorlds.isEmpty()) {
            return true;
        }
        
        return monitoredWorlds.contains(worldName);
    }
    
    /**
     * 检查玩家是否被限制挖矿
     */
    private boolean isPlayerRestricted(Player player, Block block) {
        UUID playerId = player.getUniqueId();
        
        // 检查是否有活跃的挖矿限制处罚
        List<PunishmentRecord> activePunishments = plugin.getPunishmentSystem().getActivePunishments(playerId);
        
        for (PunishmentRecord punishment : activePunishments) {
            if (punishment.getType() == PunishmentRecord.PunishmentType.RESTRICTION) {
                // 限制在特定深度挖矿
                if (block.getY() >= 5 && block.getY() <= 15 && monitoredOres.contains(block.getType())) {
                    return true;
                }
            } else if (punishment.getType() == PunishmentRecord.PunishmentType.SEVERE_RESTRICTION) {
                // 严重限制：禁止挖掘任何矿物
                if (monitoredOres.contains(block.getType())) {
                    return true;
                }
            }
        }
        
        return false;
    }
    
    /**
     * 发送限制消息
     */
    private void sendRestrictionMessage(Player player, Material blockType) {
        String message = plugin.getConfigManager().getString("messages.mining_restricted", 
            "§c您当前被限制挖掘该类型的方块！");
        
        // 创建临时挖矿事件以获取中文名称
        MiningEvent tempEvent = new MiningEvent(
            player.getUniqueId(),
            player.getLocation(),
            blockType,
            System.currentTimeMillis(),
            player.getLocation(),
            0, 0, null, 0, false
        );
        
        player.sendMessage(message);
        player.sendMessage("§7方块类型: " + tempEvent.getOreChineseName());
        player.sendMessage("§7如有疑问请联系管理员");
        
        // 播放限制音效
        player.playSound(player.getLocation(), "ENTITY_VILLAGER_NO", 1.0f, 1.0f);
    }
    

    
    /**
     * 执行立即检测
     */
    private void performImmediateDetection(UUID playerId) {
        // 获取最近的挖矿事件数量
        int recentEventCount = plugin.getDataManager().getRecentMiningEvents(playerId, 10).size();
        
        // 如果最近事件足够多，触发检测
        if (recentEventCount >= 5) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                try {
                    plugin.getDetectionEngine().analyzePlayer(playerId);
                } catch (Exception e) {
                    plugin.getLogger().warning("执行玩家检测时发生错误: " + e.getMessage());
                }
            });
        }
    }
    
    /**
     * 添加限制玩家
     */
    public void addRestrictedPlayer(UUID playerId) {
        restrictedPlayers.add(playerId);
    }
    
    /**
     * 移除限制玩家
     */
    public void removeRestrictedPlayer(UUID playerId) {
        restrictedPlayers.remove(playerId);
    }
    
    /**
     * 检查玩家是否被限制
     */
    public boolean isPlayerRestricted(UUID playerId) {
        return restrictedPlayers.contains(playerId);
    }
    
    /**
     * 检查是否为监控矿物
     */
    public boolean isMonitoredOre(Material material) {
        return monitoredOres.contains(material);
    }
    
    /**
     * 检查是否为常见方块
     */
    public boolean isCommonBlock(Material material) {
        return commonBlocks.contains(material);
    }
    
    /**
     * 获取监控的矿物类型
     */
    public Set<Material> getMonitoredOres() {
        return monitoredOres;
    }
    
    /**
     * 添加监控的矿物类型
     */
    public void addMonitoredOre(Material ore) {
        monitoredOres.add(ore);
        plugin.getLogger().info("添加监控矿物: " + ore.name());
    }
    
    /**
     * 移除监控的矿物类型
     */
    public void removeMonitoredOre(Material ore) {
        monitoredOres.remove(ore);
        plugin.getLogger().info("移除监控矿物: " + ore.name());
    }
    
    /**
     * 清理缓存数据
     */
    public void cleanupCache() {
        long currentTime = System.currentTimeMillis();
        long expireTime = 300000; // 5分钟
        
        lastMiningTime.entrySet().removeIf(entry -> 
            (currentTime - entry.getValue()) > expireTime);
    }
    
    /**
     * 获取统计信息
     */
    public String getStatistics() {
        return String.format(
            "监听器统计:\n" +
            "- 监控矿物类型: %d\n" +
            "- 限制玩家数量: %d\n" +
            "- 缓存的挖矿记录: %d",
            monitoredOres.size(),
            restrictedPlayers.size(),
            lastMiningTime.size()
        );
    }
}