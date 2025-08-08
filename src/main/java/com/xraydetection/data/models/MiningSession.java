package com.xraydetection.data.models;

import org.bukkit.Location;
import org.bukkit.Material;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 挖矿会话数据模型
 * 记录玩家从开始挖矿到结束后5分钟的完整挖矿周期
 */
public class MiningSession {
    
    private final UUID playerId;
    private final long sessionStartTime;
    private long sessionEndTime;
    private long lastActivityTime;
    private boolean isActive;
    
    // 挖矿事件列表
    private final List<MiningEvent> miningEvents;
    
    // 统计数据
    private final Map<Material, Integer> oreCount;
    private final Map<Material, Integer> blockCount;
    private int totalBlocksMined;
    private int totalOresMined;
    
    // 位置数据
    private Location startLocation;
    private Location endLocation;
    private final Set<String> visitedChunks;
    
    // 效率数据
    private double averageMiningSpeed; // 每分钟挖掘方块数
    private double oreDiscoveryRate;   // 矿物发现率
    private double pathEfficiency;     // 路径效率
    
    // 会话结束后的等待时间（5分钟）
    private static final long SESSION_TIMEOUT = 5 * 60 * 1000; // 5分钟
    
    public MiningSession(UUID playerId, MiningEvent firstEvent) {
        this.playerId = playerId;
        this.sessionStartTime = firstEvent.getTimestamp();
        this.lastActivityTime = firstEvent.getTimestamp();
        this.isActive = true;
        
        this.miningEvents = new ArrayList<>();
        this.oreCount = new ConcurrentHashMap<>();
        this.blockCount = new ConcurrentHashMap<>();
        this.visitedChunks = new HashSet<>();
        
        this.startLocation = firstEvent.getBlockLocation().clone();
        
        // 添加第一个事件
        addMiningEvent(firstEvent);
    }
    
    /**
     * 添加挖矿事件到会话中
     */
    public void addMiningEvent(MiningEvent event) {
        miningEvents.add(event);
        lastActivityTime = event.getTimestamp();
        
        Material blockType = event.getBlockType();
        
        // 更新方块统计
        blockCount.merge(blockType, 1, Integer::sum);
        totalBlocksMined++;
        
        // 更新矿物统计
        if (event.isMonitoredOre()) {
            oreCount.merge(blockType, 1, Integer::sum);
            totalOresMined++;
        }
        
        // 更新访问的区块
        Location loc = event.getBlockLocation();
        String chunkKey = loc.getWorld().getName() + "_" + (loc.getBlockX() >> 4) + "_" + (loc.getBlockZ() >> 4);
        visitedChunks.add(chunkKey);
        
        // 更新结束位置
        endLocation = event.getBlockLocation().clone();
        
        // 重新计算统计数据
        calculateStatistics();
    }
    
    /**
     * 检查会话是否应该结束
     */
    public boolean shouldEndSession(long currentTime) {
        return isActive && (currentTime - lastActivityTime) > SESSION_TIMEOUT;
    }
    
    /**
     * 结束会话
     */
    public void endSession() {
        this.isActive = false;
        this.sessionEndTime = System.currentTimeMillis();
        calculateStatistics();
    }
    
    /**
     * 计算会话统计数据
     */
    private void calculateStatistics() {
        if (miningEvents.isEmpty()) {
            return;
        }
        
        long sessionDuration = (isActive ? lastActivityTime : sessionEndTime) - sessionStartTime;
        double sessionMinutes = sessionDuration / (1000.0 * 60.0);
        
        // 计算挖矿速度（每分钟方块数）
        this.averageMiningSpeed = sessionMinutes > 0 ? totalBlocksMined / sessionMinutes : 0;
        
        // 计算矿物发现率
        this.oreDiscoveryRate = totalBlocksMined > 0 ? (double) totalOresMined / totalBlocksMined : 0;
        
        // 计算路径效率（直线距离 / 实际移动距离）
        if (startLocation != null && endLocation != null && miningEvents.size() > 1) {
            double straightDistance = startLocation.distance(endLocation);
            double totalDistance = 0;
            
            for (int i = 1; i < miningEvents.size(); i++) {
                Location prev = miningEvents.get(i - 1).getBlockLocation();
                Location curr = miningEvents.get(i).getBlockLocation();
                totalDistance += prev.distance(curr);
            }
            
            this.pathEfficiency = totalDistance > 0 ? straightDistance / totalDistance : 0;
        }
    }
    
    /**
     * 获取会话摘要信息
     */
    public String getSessionSummary() {
        StringBuilder summary = new StringBuilder();
        summary.append("=== 挖矿会话摘要 ===").append("\n");
        summary.append("玩家: ").append(playerId).append("\n");
        summary.append("开始时间: ").append(new Date(sessionStartTime)).append("\n");
        
        if (!isActive) {
            summary.append("结束时间: ").append(new Date(sessionEndTime)).append("\n");
            long duration = sessionEndTime - sessionStartTime;
            summary.append("持续时间: ").append(duration / 1000).append("秒\n");
        }
        
        summary.append("总挖掘方块: ").append(totalBlocksMined).append("\n");
        summary.append("总矿物数量: ").append(totalOresMined).append("\n");
        summary.append("矿物发现率: ").append(String.format("%.2f%%", oreDiscoveryRate * 100)).append("\n");
        summary.append("挖矿速度: ").append(String.format("%.1f", averageMiningSpeed)).append(" 方块/分钟\n");
        summary.append("路径效率: ").append(String.format("%.2f%%", pathEfficiency * 100)).append("\n");
        summary.append("访问区块数: ").append(visitedChunks.size()).append("\n");
        
        summary.append("\n=== 矿物详情 ===").append("\n");
        for (Map.Entry<Material, Integer> entry : oreCount.entrySet()) {
            MiningEvent dummyEvent = new MiningEvent(playerId, startLocation, entry.getKey(), 
                sessionStartTime, startLocation, null);
            summary.append(dummyEvent.getOreChineseName()).append(": ")
                   .append(entry.getValue()).append(" (")
                   .append(dummyEvent.getRarityChineseName()).append(")\n");
        }
        
        return summary.toString();
    }
    
    // Getters
    public UUID getPlayerId() { return playerId; }
    public long getSessionStartTime() { return sessionStartTime; }
    public long getSessionEndTime() { return sessionEndTime; }
    public long getLastActivityTime() { return lastActivityTime; }
    public boolean isActive() { return isActive; }
    public List<MiningEvent> getMiningEvents() { return new ArrayList<>(miningEvents); }
    public Map<Material, Integer> getOreCount() { return new HashMap<>(oreCount); }
    public Map<Material, Integer> getBlockCount() { return new HashMap<>(blockCount); }
    public int getTotalBlocksMined() { return totalBlocksMined; }
    public int getTotalOresMined() { return totalOresMined; }
    public Location getStartLocation() { return startLocation; }
    public Location getEndLocation() { return endLocation; }
    public Set<String> getVisitedChunks() { return new HashSet<>(visitedChunks); }
    public double getAverageMiningSpeed() { return averageMiningSpeed; }
    public double getOreDiscoveryRate() { return oreDiscoveryRate; }
    public double getPathEfficiency() { return pathEfficiency; }
    
    /**
     * 获取会话持续时间（毫秒）
     */
    public long getSessionDuration() {
        return (isActive ? lastActivityTime : sessionEndTime) - sessionStartTime;
    }
    
    /**
     * 获取特定矿物的数量
     */
    public int getOreCount(Material ore) {
        return oreCount.getOrDefault(ore, 0);
    }
    
    /**
     * 获取最有价值的矿物发现
     */
    public List<MiningEvent> getValuableOreEvents() {
        return miningEvents.stream()
            .filter(MiningEvent::isValuableOre)
            .sorted((e1, e2) -> Integer.compare(e2.getOreRarity(), e1.getOreRarity()))
            .collect(java.util.stream.Collectors.toList());
    }
}