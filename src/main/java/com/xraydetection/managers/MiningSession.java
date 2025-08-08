package com.xraydetection.managers;

import com.xraydetection.data.models.MiningEvent;
import org.bukkit.Location;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 挖矿会话类
 * 管理单个玩家的挖矿会话数据
 */
public class MiningSession {
    
    private final UUID sessionId;
    private final UUID playerId;
    private final long startTime;
    private long endTime;
    private boolean active;
    
    // 挖矿事件列表
    private final List<MiningEvent> miningEvents;
    
    // 统计数据
    private final Map<String, Integer> oreStatistics;
    private final Map<String, Integer> blockStatistics;
    private int totalBlocksMined;
    private int totalOresMined;
    
    // 位置数据
    private Location startLocation;
    private Location endLocation;
    private double totalDistance;
    
    // 挖矿效率
    private double miningEfficiency;
    private long averageTimeBetweenOres;
    
    public MiningSession(UUID playerId) {
        this.sessionId = UUID.randomUUID();
        this.playerId = playerId;
        this.startTime = System.currentTimeMillis();
        this.endTime = 0;
        this.active = true;
        
        this.miningEvents = new ArrayList<>();
        this.oreStatistics = new ConcurrentHashMap<>();
        this.blockStatistics = new ConcurrentHashMap<>();
        this.totalBlocksMined = 0;
        this.totalOresMined = 0;
        this.totalDistance = 0.0;
        this.miningEfficiency = 0.0;
        this.averageTimeBetweenOres = 0;
    }
    
    /**
     * 添加挖矿事件
     */
    public synchronized void addMiningEvent(MiningEvent event) {
        if (!active) {
            return;
        }
        
        miningEvents.add(event);
        
        // 更新统计数据
        String materialName = event.getBlockType().name();
        blockStatistics.merge(materialName, 1, Integer::sum);
        totalBlocksMined++;
        
        // 如果是矿物，更新矿物统计
        if (event.isMonitoredOre()) {
            oreStatistics.merge(materialName, 1, Integer::sum);
            totalOresMined++;
        }
        
        // 更新位置数据
        if (startLocation == null) {
            startLocation = event.getBlockLocation().clone();
        }
        endLocation = event.getBlockLocation().clone();
        
        // 计算总距离
        if (miningEvents.size() > 1) {
            MiningEvent previousEvent = miningEvents.get(miningEvents.size() - 2);
            double distance = event.getBlockLocation().distance(previousEvent.getBlockLocation());
            totalDistance += distance;
        }
        
        // 更新挖矿效率
        updateMiningEfficiency();
    }
    
    /**
     * 结束会话
     */
    public synchronized void endSession() {
        if (!active) {
            return;
        }
        
        this.active = false;
        this.endTime = System.currentTimeMillis();
        
        // 最终计算统计数据
        calculateFinalStatistics();
    }
    
    /**
     * 更新挖矿效率
     */
    private void updateMiningEfficiency() {
        if (totalBlocksMined == 0) {
            miningEfficiency = 0.0;
            return;
        }
        
        long sessionDuration = System.currentTimeMillis() - startTime;
        if (sessionDuration > 0) {
            // 每分钟挖掘的方块数
            miningEfficiency = (double) totalBlocksMined / (sessionDuration / 60000.0);
        }
        
        // 计算矿物间平均时间
        if (totalOresMined > 1) {
            List<MiningEvent> oreEvents = miningEvents.stream()
                .filter(MiningEvent::isMonitoredOre)
                .collect(Collectors.toList());
            
            if (oreEvents.size() > 1) {
                long totalTimeBetweenOres = 0;
                for (int i = 1; i < oreEvents.size(); i++) {
                    totalTimeBetweenOres += oreEvents.get(i).getTimestamp() - oreEvents.get(i - 1).getTimestamp();
                }
                averageTimeBetweenOres = totalTimeBetweenOres / (oreEvents.size() - 1);
            }
        }
    }
    
    /**
     * 计算最终统计数据
     */
    private void calculateFinalStatistics() {
        updateMiningEfficiency();
        
        // 可以在这里添加更多的最终计算逻辑
    }
    
    /**
     * 生成会话摘要
     */
    public String generateSummary() {
        long duration = (active ? System.currentTimeMillis() : endTime) - startTime;
        long minutes = duration / 60000;
        long seconds = (duration % 60000) / 1000;
        
        return String.format("时长: %d分%d秒, 总方块: %d, 矿物: %d, 效率: %.1f方块/分钟",
            minutes, seconds, totalBlocksMined, totalOresMined, miningEfficiency);
    }
    
    /**
     * 获取矿物发现率
     */
    public double getOreDiscoveryRate() {
        if (totalBlocksMined == 0) {
            return 0.0;
        }
        return (double) totalOresMined / totalBlocksMined * 100;
    }
    
    /**
     * 获取会话持续时间（毫秒）
     */
    public long getSessionDuration() {
        return (active ? System.currentTimeMillis() : endTime) - startTime;
    }
    
    /**
     * 检查会话是否过期
     */
    public boolean isExpired(long maxIdleTime) {
        if (!active || miningEvents.isEmpty()) {
            return false;
        }
        
        long lastEventTime = miningEvents.get(miningEvents.size() - 1).getTimestamp();
        return (System.currentTimeMillis() - lastEventTime) > maxIdleTime;
    }
    
    // Getters
    public UUID getSessionId() {
        return sessionId;
    }
    
    public UUID getPlayerId() {
        return playerId;
    }
    
    public long getStartTime() {
        return startTime;
    }
    
    public long getEndTime() {
        return endTime;
    }
    
    public boolean isActive() {
        return active;
    }
    
    public List<MiningEvent> getMiningEvents() {
        return new ArrayList<>(miningEvents);
    }
    
    public Map<String, Integer> getOreStatistics() {
        return new HashMap<>(oreStatistics);
    }
    
    public Map<String, Integer> getBlockStatistics() {
        return new HashMap<>(blockStatistics);
    }
    
    public int getTotalBlocksMined() {
        return totalBlocksMined;
    }
    
    public int getTotalOresMined() {
        return totalOresMined;
    }
    
    public Location getStartLocation() {
        return startLocation != null ? startLocation.clone() : null;
    }
    
    public Location getEndLocation() {
        return endLocation != null ? endLocation.clone() : null;
    }
    
    public double getTotalDistance() {
        return totalDistance;
    }
    
    public double getMiningEfficiency() {
        return miningEfficiency;
    }
    
    public long getAverageTimeBetweenOres() {
        return averageTimeBetweenOres;
    }
    
    public int getEventCount() {
        return miningEvents.size();
    }
}