package com.xraydetection.data.models;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * 挖矿事件数据模型
 * 记录单次挖矿行为的所有相关信息
 */
public class MiningEvent {
    
    private final UUID playerId;
    private final Location blockLocation;
    private final Material blockType;
    private final long timestamp;
    private final Location playerLocation;
    private final float playerYaw;
    private final float playerPitch;
    private final ItemStack tool;
    private final int lightLevel;
    private final boolean hasNightVision;
    private final String worldName;
    private final boolean isExposed; // 矿物是否裸露（暴露在空气中或水中）
    private final int exposedFaces; // 暴露面数量
    
    // 构造函数
    public MiningEvent(UUID playerId, Location blockLocation, Material blockType, 
                      long timestamp, Location playerLocation, ItemStack tool) {
        this.playerId = playerId;
        this.blockLocation = blockLocation.clone();
        this.blockType = blockType;
        this.timestamp = timestamp;
        this.playerLocation = playerLocation.clone();
        this.playerYaw = playerLocation.getYaw();
        this.playerPitch = playerLocation.getPitch();
        this.tool = tool != null ? tool.clone() : null;
        this.lightLevel = blockLocation.getBlock().getLightLevel();
        this.hasNightVision = false; // 需要通过药水效果检测
        this.worldName = blockLocation.getWorld().getName();
        
        // 检测矿物是否裸露
        int[] exposureData = calculateExposure(blockLocation);
        this.exposedFaces = exposureData[0];
        this.isExposed = exposureData[1] > 0; // 如果有任何面暴露则认为是裸露的
    }
    
    // 完整构造函数
    public MiningEvent(UUID playerId, Location blockLocation, Material blockType, 
                      long timestamp, Location playerLocation, float yaw, float pitch,
                      ItemStack tool, int lightLevel, boolean hasNightVision) {
        this.playerId = playerId;
        this.blockLocation = blockLocation.clone();
        this.blockType = blockType;
        this.timestamp = timestamp;
        this.playerLocation = playerLocation.clone();
        this.playerYaw = yaw;
        this.playerPitch = pitch;
        this.tool = tool != null ? tool.clone() : null;
        this.lightLevel = lightLevel;
        this.hasNightVision = hasNightVision;
        this.worldName = blockLocation.getWorld().getName();
        
        // 检测矿物是否裸露
        int[] exposureData = calculateExposure(blockLocation);
        this.exposedFaces = exposureData[0];
        this.isExposed = exposureData[1] > 0; // 如果有任何面暴露则认为是裸露的
    }
    
    // Getter 方法
    public UUID getPlayerId() {
        return playerId;
    }
    
    public Location getBlockLocation() {
        return blockLocation.clone();
    }
    
    public Material getBlockType() {
        return blockType;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public Location getPlayerLocation() {
        return playerLocation.clone();
    }
    
    public float getPlayerYaw() {
        return playerYaw;
    }
    
    public float getPlayerPitch() {
        return playerPitch;
    }
    
    public ItemStack getTool() {
        return tool != null ? tool.clone() : null;
    }
    
    public int getLightLevel() {
        return lightLevel;
    }
    
    public boolean hasNightVision() {
        return hasNightVision;
    }
    
    public boolean isExposed() {
        return isExposed;
    }
    
    public int getExposedFaces() {
        return exposedFaces;
    }
    
    public String getWorldName() {
        return worldName;
    }
    
    /**
     * 计算玩家与方块的距离
     */
    public double getDistanceToBlock() {
        return playerLocation.distance(blockLocation);
    }
    
    /**
     * 获取方块的Y坐标（深度）
     */
    public int getBlockY() {
        return blockLocation.getBlockY();
    }
    
    /**
     * 判断是否为贵重矿物
     */
    public boolean isValuableOre() {
        return blockType == Material.DIAMOND_ORE || 
               blockType == Material.DEEPSLATE_DIAMOND_ORE ||
               blockType == Material.EMERALD_ORE ||
               blockType == Material.DEEPSLATE_EMERALD_ORE ||
               blockType == Material.ANCIENT_DEBRIS ||
               blockType == Material.GOLD_ORE ||
               blockType == Material.DEEPSLATE_GOLD_ORE;
    }
    
    /**
     * 判断是否为监控的矿物（现在包含所有矿物类型）
     */
    public boolean isMonitoredOre() {
        switch (blockType) {
            // 贵重矿物
            case DIAMOND_ORE:
            case DEEPSLATE_DIAMOND_ORE:
            case EMERALD_ORE:
            case DEEPSLATE_EMERALD_ORE:
            case GOLD_ORE:
            case DEEPSLATE_GOLD_ORE:
            case ANCIENT_DEBRIS:
            
            // 常见矿物
            case IRON_ORE:
            case DEEPSLATE_IRON_ORE:
            case COPPER_ORE:
            case DEEPSLATE_COPPER_ORE:
            case COAL_ORE:
            case DEEPSLATE_COAL_ORE:
            
            // 功能性矿物
            case REDSTONE_ORE:
            case DEEPSLATE_REDSTONE_ORE:
            case LAPIS_ORE:
            case DEEPSLATE_LAPIS_ORE:
            case NETHER_QUARTZ_ORE:
            case NETHER_GOLD_ORE:
                return true;
            default:
                return false;
        }
    }
    
    /**
     * 获取矿物的稀有度等级
     * 1 = 常见, 2 = 不常见, 3 = 稀有, 4 = 极稀有
     */
    public int getOreRarity() {
        switch (blockType) {
            case COAL_ORE:
            case DEEPSLATE_COAL_ORE:
                return 1;
            case IRON_ORE:
            case DEEPSLATE_IRON_ORE:
            case COPPER_ORE:
            case DEEPSLATE_COPPER_ORE:
                return 2;
            case GOLD_ORE:
            case DEEPSLATE_GOLD_ORE:
            case NETHER_GOLD_ORE:
            case LAPIS_ORE:
            case DEEPSLATE_LAPIS_ORE:
            case REDSTONE_ORE:
            case DEEPSLATE_REDSTONE_ORE:
            case NETHER_QUARTZ_ORE:
                return 3;
            case DIAMOND_ORE:
            case DEEPSLATE_DIAMOND_ORE:
            case EMERALD_ORE:
            case DEEPSLATE_EMERALD_ORE:
            case ANCIENT_DEBRIS:
                return 4;
            default:
                return 0;
        }
    }
    
    /**
     * 获取矿物的中文名称
     */
    public String getOreChineseName() {
        switch (blockType) {
            case DIAMOND_ORE:
            case DEEPSLATE_DIAMOND_ORE:
                return "钻石矿";
            case EMERALD_ORE:
            case DEEPSLATE_EMERALD_ORE:
                return "绿宝石矿";
            case GOLD_ORE:
            case DEEPSLATE_GOLD_ORE:
                return "金矿";
            case NETHER_GOLD_ORE:
                return "下界金矿";
            case IRON_ORE:
            case DEEPSLATE_IRON_ORE:
                return "铁矿";
            case COPPER_ORE:
            case DEEPSLATE_COPPER_ORE:
                return "铜矿";
            case COAL_ORE:
            case DEEPSLATE_COAL_ORE:
                return "煤矿";
            case LAPIS_ORE:
            case DEEPSLATE_LAPIS_ORE:
                return "青金石矿";
            case REDSTONE_ORE:
            case DEEPSLATE_REDSTONE_ORE:
                return "红石矿";
            case NETHER_QUARTZ_ORE:
                return "下界石英矿";
            case ANCIENT_DEBRIS:
                return "远古残骸";
            default:
                return blockType.name();
        }
    }
    
    /**
     * 获取稀有度的中文描述
     */
    public String getRarityChineseName() {
        switch (getOreRarity()) {
            case 1:
                return "常见";
            case 2:
                return "不常见";
            case 3:
                return "稀有";
            case 4:
                return "极稀有";
            default:
                return "未知";
        }
    }
    
    @Override
    public String toString() {
        return String.format("MiningEvent{player=%s, block=%s at %s, time=%d}", 
                playerId, blockType, blockLocation, timestamp);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        
        MiningEvent that = (MiningEvent) obj;
        return timestamp == that.timestamp &&
               playerId.equals(that.playerId) &&
               blockLocation.equals(that.blockLocation) &&
               blockType == that.blockType;
    }
    
    @Override
    public int hashCode() {
        int result = playerId.hashCode();
        result = 31 * result + blockLocation.hashCode();
        result = 31 * result + blockType.hashCode();
        result = 31 * result + Long.hashCode(timestamp);
        return result;
    }
    
    /**
     * 计算矿物的暴露情况
     * @param location 矿物位置
     * @return int数组，[0]为暴露面数量，[1]为是否暴露(1=是，0=否)
     */
    private int[] calculateExposure(Location location) {
        if (location == null || location.getWorld() == null) {
            return new int[]{0, 0};
        }
        
        int exposedFaces = 0;
        
        // 检查6个面（上下东西南北）
        int[][] directions = {
            {0, 1, 0},   // 上
            {0, -1, 0},  // 下
            {1, 0, 0},   // 东
            {-1, 0, 0},  // 西
            {0, 0, 1},   // 南
            {0, 0, -1}   // 北
        };
        
        for (int[] dir : directions) {
            Location adjacentLoc = location.clone().add(dir[0], dir[1], dir[2]);
            Material adjacentMaterial = adjacentLoc.getBlock().getType();
            
            // 如果相邻方块是空气、水、岩浆或其他透明方块，则认为该面暴露
            if (isTransparentBlock(adjacentMaterial)) {
                exposedFaces++;
            }
        }
        
        return new int[]{exposedFaces, exposedFaces > 0 ? 1 : 0};
    }
    
    /**
     * 判断方块是否为透明方块（空气、水等）
     */
    private boolean isTransparentBlock(Material material) {
        return material == Material.AIR || 
               material == Material.WATER || 
               material == Material.LAVA || 
               material == Material.CAVE_AIR || 
               material == Material.VOID_AIR ||
               material.name().contains("LEAVES") ||
               material.name().contains("GLASS") ||
               material == Material.COBWEB ||
               material == Material.TALL_GRASS ||
               material == Material.GRASS ||
               material == Material.FERN ||
               material == Material.DEAD_BUSH ||
               material == Material.VINE ||
               material == Material.SNOW;
    }
}