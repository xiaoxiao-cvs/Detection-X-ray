package com.xraydetection.data.models;

import org.bukkit.Material;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家挖矿统计数据模型
 * 记录玩家的挖矿历史和统计信息
 */
public class PlayerMiningStats {
    
    private final UUID playerId;
    private final String playerName;
    private long firstMiningTime;
    private long lastMiningTime;
    
    // 基础统计
    private int totalBlocksBroken;
    private int totalOresFound;
    private long totalMiningTime;
    
    // 按矿物类型统计
    private final Map<Material, Integer> oreCount;
    private final Map<Material, Long> oreFirstFound;
    private final Map<Material, Long> oreLastFound;
    
    // 按深度统计
    private final Map<Integer, Integer> depthStatistics;
    
    // 风险评分历史
    private final List<RiskScore> riskHistory;
    private double currentRiskScore;
    private double maxRiskScore;
    
    // 处罚历史
    private final List<PunishmentRecord> punishmentHistory;
    private int warningCount;
    private int restrictionCount;
    private int banCount;
    
    // 挖矿效率统计
    private double averageOreRatio;
    private double bestOreRatio;
    private long averageMiningInterval;
    
    public PlayerMiningStats(UUID playerId, String playerName) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.firstMiningTime = System.currentTimeMillis();
        this.lastMiningTime = System.currentTimeMillis();
        
        this.oreCount = new ConcurrentHashMap<>();
        this.oreFirstFound = new ConcurrentHashMap<>();
        this.oreLastFound = new ConcurrentHashMap<>();
        this.depthStatistics = new ConcurrentHashMap<>();
        this.riskHistory = new ArrayList<>();
        this.punishmentHistory = new ArrayList<>();
        
        this.currentRiskScore = 0.0;
        this.maxRiskScore = 0.0;
        this.warningCount = 0;
        this.restrictionCount = 0;
        this.banCount = 0;
    }
    
    /**
     * 添加挖矿事件到统计中
     */
    public void addMiningEvent(MiningEvent event) {
        totalBlocksBroken++;
        lastMiningTime = event.getTimestamp();
        
        // 如果是矿物，更新矿物统计
        if (event.isMonitoredOre()) {
            totalOresFound++;
            Material oreType = event.getBlockType();
            
            // 更新矿物数量
            oreCount.put(oreType, oreCount.getOrDefault(oreType, 0) + 1);
            
            // 更新首次和最后发现时间
            if (!oreFirstFound.containsKey(oreType)) {
                oreFirstFound.put(oreType, event.getTimestamp());
            }
            oreLastFound.put(oreType, event.getTimestamp());
        }
        
        // 更新深度统计
        int depth = event.getBlockY();
        depthStatistics.put(depth, depthStatistics.getOrDefault(depth, 0) + 1);
        
        // 更新挖矿时间
        if (firstMiningTime == 0 || event.getTimestamp() < firstMiningTime) {
            firstMiningTime = event.getTimestamp();
        }
        
        // 重新计算统计数据
        recalculateStatistics();
    }
    
    /**
     * 添加风险评分记录
     */
    public void addRiskScore(double score, String reason) {
        RiskScore riskScore = new RiskScore(System.currentTimeMillis(), score, reason);
        riskHistory.add(riskScore);
        
        // 保持历史记录在合理范围内
        if (riskHistory.size() > 100) {
            riskHistory.remove(0);
        }
        
        this.currentRiskScore = score;
        if (score > maxRiskScore) {
            maxRiskScore = score;
        }
    }
    
    /**
     * 添加处罚记录
     */
    public void addPunishment(PunishmentRecord punishment) {
        punishmentHistory.add(punishment);
        
        switch (punishment.getType()) {
            case WARNING:
                warningCount++;
                break;
            case RESTRICTION:
            case SEVERE_RESTRICTION:
                restrictionCount++;
                break;
            case TEMP_BAN:
            case PERMANENT_BAN:
                banCount++;
                break;
        }
    }
    
    /**
     * 重新计算统计数据
     */
    private void recalculateStatistics() {
        // 计算矿物发现率
        if (totalBlocksBroken > 0) {
            averageOreRatio = (double) totalOresFound / totalBlocksBroken;
        }
        
        // 计算总挖矿时间
        if (firstMiningTime > 0 && lastMiningTime > firstMiningTime) {
            totalMiningTime = lastMiningTime - firstMiningTime;
        }
        
        // 计算平均挖矿间隔
        if (totalBlocksBroken > 1 && totalMiningTime > 0) {
            averageMiningInterval = totalMiningTime / (totalBlocksBroken - 1);
        }
    }
    
    /**
     * 获取特定矿物的发现数量
     */
    public int getOreCount(Material oreType) {
        return oreCount.getOrDefault(oreType, 0);
    }
    
    /**
     * 获取最常挖矿的深度
     */
    public int getMostCommonDepth() {
        return depthStatistics.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(0);
    }
    
    /**
     * 获取在特定深度范围内的挖矿次数
     */
    public int getMiningCountInDepthRange(int minDepth, int maxDepth) {
        return depthStatistics.entrySet().stream()
                .filter(entry -> entry.getKey() >= minDepth && entry.getKey() <= maxDepth)
                .mapToInt(Map.Entry::getValue)
                .sum();
    }
    
    /**
     * 获取最近的风险评分
     */
    public List<RiskScore> getRecentRiskScores(int count) {
        int size = riskHistory.size();
        int start = Math.max(0, size - count);
        return new ArrayList<>(riskHistory.subList(start, size));
    }
    
    /**
     * 获取平均风险评分
     */
    public double getAverageRiskScore() {
        if (riskHistory.isEmpty()) return 0.0;
        
        return riskHistory.stream()
                .mapToDouble(RiskScore::getScore)
                .average()
                .orElse(0.0);
    }
    
    /**
     * 检查是否为新玩家
     */
    public boolean isNewPlayer() {
        return totalBlocksBroken < 100 || 
               (System.currentTimeMillis() - firstMiningTime) < 3600000; // 1小时
    }
    
    /**
     * 检查是否为活跃玩家
     */
    public boolean isActivePlayer() {
        long oneWeek = 7 * 24 * 60 * 60 * 1000L;
        return (System.currentTimeMillis() - lastMiningTime) < oneWeek;
    }
    
    // Getter 和 Setter 方法
    public UUID getPlayerId() {
        return playerId;
    }
    
    public String getPlayerName() {
        return playerName;
    }
    
    public long getFirstMiningTime() {
        return firstMiningTime;
    }
    
    public long getLastMiningTime() {
        return lastMiningTime;
    }
    
    public int getTotalBlocksBroken() {
        return totalBlocksBroken;
    }
    
    public int getTotalOresFound() {
        return totalOresFound;
    }
    
    public long getTotalMiningTime() {
        return totalMiningTime;
    }
    
    public Map<Material, Integer> getOreCount() {
        return new HashMap<>(oreCount);
    }
    
    public Map<Integer, Integer> getDepthStatistics() {
        return new HashMap<>(depthStatistics);
    }
    
    public double getCurrentRiskScore() {
        return currentRiskScore;
    }
    
    public double getMaxRiskScore() {
        return maxRiskScore;
    }
    
    public List<PunishmentRecord> getPunishmentHistory() {
        return new ArrayList<>(punishmentHistory);
    }
    
    public int getWarningCount() {
        return warningCount;
    }
    
    public int getRestrictionCount() {
        return restrictionCount;
    }
    
    public int getBanCount() {
        return banCount;
    }
    
    public double getAverageOreRatio() {
        return averageOreRatio;
    }
    
    public double getBestOreRatio() {
        return bestOreRatio;
    }
    
    public long getAverageMiningInterval() {
        return averageMiningInterval;
    }
    
    /**
     * 风险评分记录内部类
     */
    public static class RiskScore {
        private final long timestamp;
        private final double score;
        private final String reason;
        
        public RiskScore(long timestamp, double score, String reason) {
            this.timestamp = timestamp;
            this.score = score;
            this.reason = reason;
        }
        
        public long getTimestamp() {
            return timestamp;
        }
        
        public double getScore() {
            return score;
        }
        
        public String getReason() {
            return reason;
        }
    }
}