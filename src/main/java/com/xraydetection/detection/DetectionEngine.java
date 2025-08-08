package com.xraydetection.detection;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.MiningEvent;
import com.xraydetection.data.models.PlayerMiningStats;
import org.bukkit.Material;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * X-Ray检测引擎
 * 实现核心的检测算法和风险评分系统
 */
public class DetectionEngine {
    
    private final XRayDetectionPlugin plugin;
    
    // 检测配置
    private final double pathStraightnessThreshold;
    private final double oreRatioThreshold;
    private final int minEventsForAnalysis;
    private final long analysisTimeWindow;
    private final double maxReasonableOreDistance;
    private final long maxOreFindInterval;
    private final double optimalDepthRatioThreshold;
    
    // 动态阈值
    private final Map<UUID, DynamicThreshold> playerThresholds;
    
    // 检测结果缓存
    private final Map<UUID, DetectionResult> lastResults;
    
    public DetectionEngine(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        
        // 从配置文件读取参数 (使用新的高级配置)
        this.pathStraightnessThreshold = plugin.getConfigManager().getDouble("detection.advanced.path_straightness_threshold", 0.75);
        this.oreRatioThreshold = plugin.getConfigManager().getDouble("detection.advanced.ore_ratio_threshold", 0.12);
        this.minEventsForAnalysis = plugin.getConfigManager().getInt("detection.advanced.min_events_for_analysis", 15);
        this.analysisTimeWindow = plugin.getConfigManager().getLong("detection.analysis_time_window", 1800000); // 30分钟
        this.maxReasonableOreDistance = plugin.getConfigManager().getDouble("detection.advanced.max_reasonable_ore_distance", 8.0);
        this.maxOreFindInterval = plugin.getConfigManager().getLong("detection.advanced.max_ore_find_interval", 3000);
        this.optimalDepthRatioThreshold = plugin.getConfigManager().getDouble("detection.advanced.optimal_depth_ratio_threshold", 0.75);
        
        this.playerThresholds = new ConcurrentHashMap<>();
        this.lastResults = new ConcurrentHashMap<>();
        
        startPeriodicAnalysis();
    }
    
    /**
     * 分析玩家的挖矿行为
     */
    public DetectionResult analyzePlayer(UUID playerId) {
        String playerName = plugin.getServer().getOfflinePlayer(playerId).getName();
        
        plugin.getLogManager().logDebug("开始分析玩家: " + playerName + " (" + playerId + ")", playerName);
        
        PlayerMiningStats stats = plugin.getDataManager().getPlayerStats(playerId);
        if (stats == null) {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 无挖矿数据", playerName);
            return new DetectionResult(playerId, 0.0, "无挖矿数据");
        }
        
        // 获取最近的挖矿事件
        List<MiningEvent> recentEvents = plugin.getDataManager()
            .getRecentMiningEvents(playerId, 100);
        
        plugin.getLogManager().logDebug("获取到 " + recentEvents.size() + " 个最近挖矿事件", playerName);
        
        if (recentEvents.size() < minEventsForAnalysis) {
            plugin.getLogManager().logDebug("挖矿事件不足，需要至少 " + minEventsForAnalysis + " 个事件", playerName);
            return new DetectionResult(playerId, 0.0, "挖矿事件不足");
        }
        
        // 执行多维度分析
        plugin.getLogManager().logDebug("开始多维度分析...", playerName);
        
        double pathScore = analyzePathPattern(recentEvents);
        plugin.getLogManager().logDebug("路径模式分析完成，得分: " + String.format("%.2f", pathScore), playerName);
        
        double efficiencyScore = analyzeEfficiency(recentEvents, stats);
        plugin.getLogManager().logDebug("效率分析完成，得分: " + String.format("%.2f", efficiencyScore), playerName);
        
        double behaviorScore = analyzeBehaviorPattern(recentEvents);
        plugin.getLogManager().logDebug("行为模式分析完成，得分: " + String.format("%.2f", behaviorScore), playerName);
        
        double depthScore = analyzeDepthPattern(recentEvents);
        plugin.getLogManager().logDebug("深度模式分析完成，得分: " + String.format("%.2f", depthScore), playerName);
        
        double timeScore = analyzeTimePattern(recentEvents);
        plugin.getLogManager().logDebug("时间模式分析完成，得分: " + String.format("%.2f", timeScore), playerName);
        
        // 计算综合风险评分
        double totalScore = calculateTotalRiskScore(
            pathScore, efficiencyScore, behaviorScore, depthScore, timeScore);
        
        plugin.getLogManager().logDebug("初始综合风险评分: " + String.format("%.2f", totalScore), playerName);
        
        // 应用动态阈值调整
        double originalScore = totalScore;
        totalScore = applyDynamicThreshold(playerId, totalScore, stats);
        
        if (Math.abs(totalScore - originalScore) > 0.01) {
            plugin.getLogManager().logDebug("动态阈值调整: " + String.format("%.2f", originalScore) + " -> " + String.format("%.2f", totalScore), playerName);
        }
        
        // 生成检测结果
        DetectionResult result = new DetectionResult(playerId, totalScore, 
            generateAnalysisReport(pathScore, efficiencyScore, behaviorScore, depthScore, timeScore));
        
        plugin.getLogManager().logDebug("最终检测结果 - 风险评分: " + String.format("%.2f", totalScore) + ", 风险等级: " + result.getRiskLevel(), playerName);
        
        // 缓存结果
        lastResults.put(playerId, result);
        
        // 更新玩家统计
        stats.addRiskScore(totalScore, result.getReason());
        
        plugin.getLogManager().logDebug("玩家 " + playerName + " 分析完成", playerName);
        
        return result;
    }
    
    /**
     * 分析挖矿路径模式
     */
    private double analyzePathPattern(List<MiningEvent> events) {
        if (events.size() < 3) return 0.0;
        
        double totalStraightness = 0.0;
        int pathSegments = 0;
        
        // 分析连续的挖矿路径
        for (int i = 0; i < events.size() - 2; i++) {
            MiningEvent e1 = events.get(i);
            MiningEvent e2 = events.get(i + 1);
            MiningEvent e3 = events.get(i + 2);
            
            // 计算路径直线度
            double straightness = calculatePathStraightness(e1, e2, e3);
            totalStraightness += straightness;
            pathSegments++;
        }
        
        double averageStraightness = totalStraightness / pathSegments;
        
        // 检测"蜂窝式"挖矿模式
        double honeycombScore = detectHoneycombPattern(events);
        
        // 检测直线挖矿
        double linearScore = detectLinearMining(events);
        
        // 检测矿物间距异常
        double distanceScore = analyzeOreDistances(events);
        
        // 综合评分
        double pathScore = 0.0;
        if (averageStraightness > pathStraightnessThreshold) {
            pathScore += (averageStraightness - pathStraightnessThreshold) * 50;
        }
        pathScore += honeycombScore * 30;
        pathScore += linearScore * 40;
        pathScore += distanceScore * 1.5; // 矿物间距异常权重较高
        
        return Math.min(pathScore, 100.0);
    }
    
    /**
     * 计算三点路径的直线度
     */
    private double calculatePathStraightness(MiningEvent e1, MiningEvent e2, MiningEvent e3) {
        // 计算向量
        double dx1 = e2.getBlockLocation().getBlockX() - e1.getBlockLocation().getBlockX();
        double dy1 = e2.getBlockLocation().getBlockY() - e1.getBlockLocation().getBlockY();
        double dz1 = e2.getBlockLocation().getBlockZ() - e1.getBlockLocation().getBlockZ();
        
        double dx2 = e3.getBlockLocation().getBlockX() - e2.getBlockLocation().getBlockX();
        double dy2 = e3.getBlockLocation().getBlockY() - e2.getBlockLocation().getBlockY();
        double dz2 = e3.getBlockLocation().getBlockZ() - e2.getBlockLocation().getBlockZ();
        
        // 计算向量长度
        double len1 = Math.sqrt(dx1*dx1 + dy1*dy1 + dz1*dz1);
        double len2 = Math.sqrt(dx2*dx2 + dy2*dy2 + dz2*dz2);
        
        if (len1 == 0 || len2 == 0) return 0.0;
        
        // 计算夹角余弦值
        double dotProduct = dx1*dx2 + dy1*dy2 + dz1*dz2;
        double cosAngle = dotProduct / (len1 * len2);
        
        // 余弦值越接近1，路径越直
        return Math.abs(cosAngle);
    }
    
    /**
     * 检测蜂窝式挖矿模式
     */
    private double detectHoneycombPattern(List<MiningEvent> events) {
        Map<String, Integer> positionCounts = new HashMap<>();
        
        for (MiningEvent event : events) {
            if (event.isValuableOre()) {
                // 检查周围8个方向的挖矿
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        
                        String pos = (event.getBlockLocation().getBlockX() + dx) + "," + 
                                   event.getBlockLocation().getBlockY() + "," + 
                                   (event.getBlockLocation().getBlockZ() + dz);
                        positionCounts.put(pos, positionCounts.getOrDefault(pos, 0) + 1);
                    }
                }
            }
        }
        
        // 计算蜂窝模式评分
        long honeycombPatterns = positionCounts.values().stream()
            .filter(count -> count >= 3)
            .count();
        
        return Math.min(honeycombPatterns * 10.0, 100.0);
    }
    
    /**
     * 分析矿物间距异常 - 关键的X-ray检测逻辑
     */
    private double analyzeOreDistances(List<MiningEvent> events) {
        if (events.size() < 2) {
            return 0.0;
        }
        
        // 只分析贵重矿物
         List<MiningEvent> valuableOres = events.stream()
             .filter(event -> event.isValuableOre())
             .collect(java.util.stream.Collectors.toList());
            
        if (valuableOres.size() < 2) {
            return 0.0;
        }
        
        // 检测矿脉
        List<OreVein> oreVeins = detectOreVeins(valuableOres);
        
        double totalDistanceScore = 0.0;
        int suspiciousDistances = 0;
        int totalDistances = 0;
        
        // 分析连续矿物间的距离
        for (int i = 0; i < valuableOres.size() - 1; i++) {
            MiningEvent current = valuableOres.get(i);
            MiningEvent next = valuableOres.get(i + 1);
            
            double distance = current.getBlockLocation().distance(next.getBlockLocation());
            long timeDiff = next.getTimestamp() - current.getTimestamp();
            
            totalDistances++;
            
            // 检查是否在同一矿脉中
            boolean inSameVein = isInSameOreVein(current, next, oreVeins);
            
            // 检测异常：距离过远但时间间隔很短（直线挖矿到矿物）
            if (distance > maxReasonableOreDistance && timeDiff < maxOreFindInterval) {
                suspiciousDistances++;
                // 距离越远，时间越短，分数越高
                double distanceAnomalyScore = (distance / maxReasonableOreDistance) * 
                                            (maxOreFindInterval / Math.max(timeDiff, 100));
                
                // 矿脉检测：如果在同一矿脉中，大幅降低可疑度
                if (inSameVein) {
                    distanceAnomalyScore *= 0.3; // 同一矿脉中的挖矿降低70%可疑度
                    plugin.getLogManager().logDebug("检测到同一矿脉挖矿，可疑度降低70%", 
                        plugin.getServer().getOfflinePlayer(next.getPlayerId()).getName());
                }
                
                // 裸露矿物检测：如果目标矿物是裸露的，降低可疑度
                if (next.isExposed()) {
                    // 根据暴露面数量调整分数，暴露面越多越不可疑
                    double exposureReduction = Math.min(next.getExposedFaces() * 0.3, 0.8);
                    distanceAnomalyScore *= (1.0 - exposureReduction);
                    plugin.getLogManager().logDebug("检测到裸露矿物，暴露面数: " + next.getExposedFaces() + 
                        ", 可疑度降低: " + String.format("%.1f%%", exposureReduction * 100), 
                        plugin.getServer().getOfflinePlayer(next.getPlayerId()).getName());
                }
                
                totalDistanceScore += Math.min(distanceAnomalyScore * 10, 30.0);
            }
            
            // 检测异常：连续发现多个远距离矿物
            if (distance > maxReasonableOreDistance * 0.7) {
                double suspiciousScore = 5.0;
                
                // 矿脉检测：如果在同一矿脉中，降低可疑度
                if (inSameVein) {
                    suspiciousScore *= 0.4; // 同一矿脉中的远距离发现降低60%可疑度
                }
                
                // 如果是裸露矿物，降低可疑度
                if (next.isExposed()) {
                    suspiciousScore *= 0.5; // 裸露矿物的远距离发现不那么可疑
                }
                totalDistanceScore += suspiciousScore;
            }
        }
        
        // 如果大部分矿物间距都异常，大幅提高分数
        if (totalDistances > 0) {
            double suspiciousRatio = (double) suspiciousDistances / totalDistances;
            if (suspiciousRatio > 0.5) {
                totalDistanceScore *= (1.0 + suspiciousRatio);
            }
        }
        
        return Math.min(totalDistanceScore, 50.0);
    }
    
    /**
     * 检测直线挖矿
     */
    private double detectLinearMining(List<MiningEvent> events) {
        int maxLinearSequence = 0;
        int currentSequence = 0;
        
        for (int i = 1; i < events.size(); i++) {
            MiningEvent prev = events.get(i - 1);
            MiningEvent curr = events.get(i);
            
            // 检查是否在同一条线上
            if (isLinearMovement(prev, curr)) {
                currentSequence++;
            } else {
                maxLinearSequence = Math.max(maxLinearSequence, currentSequence);
                currentSequence = 0;
            }
        }
        maxLinearSequence = Math.max(maxLinearSequence, currentSequence);
        
        // 连续直线挖矿超过10个方块认为可疑
        if (maxLinearSequence > 10) {
            return Math.min((maxLinearSequence - 10) * 5.0, 100.0);
        }
        
        return 0.0;
    }
    
    /**
     * 检查是否为直线移动
     */
    private boolean isLinearMovement(MiningEvent e1, MiningEvent e2) {
        int dx = Math.abs(e2.getBlockLocation().getBlockX() - e1.getBlockLocation().getBlockX());
        int dy = Math.abs(e2.getBlockLocation().getBlockY() - e1.getBlockLocation().getBlockY());
        int dz = Math.abs(e2.getBlockLocation().getBlockZ() - e1.getBlockLocation().getBlockZ());
        
        // 只有一个方向有移动，或者是对角线移动
        return (dx == 1 && dy == 0 && dz == 0) ||
               (dx == 0 && dy == 1 && dz == 0) ||
               (dx == 0 && dy == 0 && dz == 1) ||
               (dx == 1 && dy == 1 && dz == 0) ||
               (dx == 1 && dy == 0 && dz == 1) ||
               (dx == 0 && dy == 1 && dz == 1) ||
               (dx == 1 && dy == 1 && dz == 1);
    }
    
    /**
     * 分析挖矿效率
     */
    private double analyzeEfficiency(List<MiningEvent> events, PlayerMiningStats stats) {
        // 计算矿物发现率
        long oreEvents = events.stream()
            .filter(MiningEvent::isValuableOre)
            .count();
        
        double currentOreRatio = (double) oreEvents / events.size();
        
        double efficiencyScore = 0.0;
        
        // 矿物发现率异常
        if (currentOreRatio > oreRatioThreshold) {
            double oreRatioScore = (currentOreRatio - oreRatioThreshold) * 200;
            
            // 检查裸露矿物比例，如果大部分矿物都是裸露的，降低可疑度
            long exposedOreCount = events.stream()
                .filter(MiningEvent::isValuableOre)
                .filter(MiningEvent::isExposed)
                .count();
            
            if (oreEvents > 0) {
                double exposedRatio = (double) exposedOreCount / oreEvents;
                if (exposedRatio > 0.6) { // 如果60%以上的矿物都是裸露的
                    oreRatioScore *= (1.0 - exposedRatio * 0.5); // 最多降低50%的可疑度
                    plugin.getLogManager().logDebug("检测到大量裸露矿物，裸露比例: " + 
                        String.format("%.1f%%", exposedRatio * 100) + ", 效率可疑度降低", 
                        plugin.getServer().getOfflinePlayer(events.get(0).getPlayerId()).getName());
                }
            }
            
            efficiencyScore += oreRatioScore;
        }
        
        // 挖矿速度异常（过快）
        double averageInterval = calculateAverageInterval(events);
        if (averageInterval < 500) { // 小于0.5秒
            efficiencyScore += (500 - averageInterval) / 10;
        }
        
        // 深度选择异常（总是在最佳深度）
        long optimalDepthCount = events.stream()
            .filter(e -> e.getBlockLocation().getBlockY() >= 5 && e.getBlockLocation().getBlockY() <= 12)
            .count();
        
        double optimalDepthRatio = (double) optimalDepthCount / events.size();
        if (optimalDepthRatio > 0.8) {
            efficiencyScore += (optimalDepthRatio - 0.8) * 100;
        }
        
        return Math.min(efficiencyScore, 100.0);
    }
    
    /**
     * 计算平均挖矿间隔
     */
    private double calculateAverageInterval(List<MiningEvent> events) {
        if (events.size() < 2) return 0.0;
        
        long totalInterval = 0;
        for (int i = 1; i < events.size(); i++) {
            totalInterval += events.get(i).getTimestamp() - events.get(i - 1).getTimestamp();
        }
        
        return (double) totalInterval / (events.size() - 1);
    }
    
    /**
     * 分析行为模式
     */
    private double analyzeBehaviorPattern(List<MiningEvent> events) {
        double behaviorScore = 0.0;
        
        // 检测夜视状态异常
        long nightVisionCount = events.stream()
            .filter(MiningEvent::hasNightVision)
            .count();
        
        double nightVisionRatio = (double) nightVisionCount / events.size();
        if (nightVisionRatio > 0.9) {
            behaviorScore += 20; // 总是有夜视效果可疑
        }
        
        // 检测光照等级异常
        long darkMiningCount = events.stream()
            .filter(e -> e.getLightLevel() < 8)
            .count();
        
        double darkMiningRatio = (double) darkMiningCount / events.size();
        if (darkMiningRatio > 0.7) {
            behaviorScore += 25; // 总是在黑暗中挖矿可疑
        }
        
        // 检测工具使用异常
        long noToolCount = events.stream()
            .filter(e -> e.getTool() == null || e.getTool().getType() == null)
            .count();
        
        if (noToolCount > events.size() * 0.1) {
            behaviorScore += 15; // 经常不用工具挖矿
        }
        
        return Math.min(behaviorScore, 100.0);
    }
    
    /**
     * 分析深度模式
     */
    private double analyzeDepthPattern(List<MiningEvent> events) {
        Map<Integer, Integer> depthCounts = new HashMap<>();
        
        for (MiningEvent event : events) {
            if (event.isValuableOre()) {
                depthCounts.put(event.getBlockLocation().getBlockY(), 
                    depthCounts.getOrDefault(event.getBlockLocation().getBlockY(), 0) + 1);
            }
        }
        
        // 检查是否过度集中在特定深度
        int maxCount = depthCounts.values().stream()
            .mapToInt(Integer::intValue)
            .max()
            .orElse(0);
        
        double concentration = (double) maxCount / Math.max(1, depthCounts.values().stream().mapToInt(Integer::intValue).sum());
        
        if (concentration > 0.6) {
            return (concentration - 0.6) * 100;
        }
        
        return 0.0;
    }
    
    /**
     * 分析时间模式
     */
    private double analyzeTimePattern(List<MiningEvent> events) {
        // 检测"瞬间定位"行为
        int instantFindCount = 0;
        
        for (int i = 1; i < events.size(); i++) {
            MiningEvent prev = events.get(i - 1);
            MiningEvent curr = events.get(i);
            
            // 如果在很短时间内从一个矿物直接挖到另一个矿物
            if (curr.isValuableOre() && prev.isValuableOre()) {
                long timeDiff = curr.getTimestamp() - prev.getTimestamp();
                double distance = calculateDistance(prev, curr);
                
                if (timeDiff < 2000 && distance > 10) { // 2秒内移动超过10格
                    instantFindCount++;
                }
            }
        }
        
        if (instantFindCount > 3) {
            return Math.min(instantFindCount * 15.0, 100.0);
        }
        
        return 0.0;
    }
    
    /**
     * 计算两个事件之间的距离
     */
    private double calculateDistance(MiningEvent e1, MiningEvent e2) {
        double dx = e2.getBlockLocation().getBlockX() - e1.getBlockLocation().getBlockX();
        double dy = e2.getBlockLocation().getBlockY() - e1.getBlockLocation().getBlockY();
        double dz = e2.getBlockLocation().getBlockZ() - e1.getBlockLocation().getBlockZ();
        
        return Math.sqrt(dx*dx + dy*dy + dz*dz);
    }
    
    /**
     * 计算总风险评分
     */
    private double calculateTotalRiskScore(double pathScore, double efficiencyScore, 
                                         double behaviorScore, double depthScore, double timeScore) {
        // 权重配置
        double pathWeight = 0.3;
        double efficiencyWeight = 0.25;
        double behaviorWeight = 0.2;
        double depthWeight = 0.15;
        double timeWeight = 0.1;
        
        return pathScore * pathWeight + 
               efficiencyScore * efficiencyWeight + 
               behaviorScore * behaviorWeight + 
               depthScore * depthWeight + 
               timeScore * timeWeight;
    }
    
    /**
     * 应用动态阈值调整
     */
    private double applyDynamicThreshold(UUID playerId, double score, PlayerMiningStats stats) {
        DynamicThreshold threshold = playerThresholds.computeIfAbsent(playerId, 
            k -> new DynamicThreshold());
        
        // 新玩家降低阈值
        if (stats.isNewPlayer()) {
            score *= 0.7;
        }
        
        // 根据历史行为调整
        double avgRiskScore = stats.getAverageRiskScore();
        if (avgRiskScore < 10) {
            score *= 0.8; // 历史良好的玩家
        } else if (avgRiskScore > 50) {
            score *= 1.2; // 历史可疑的玩家
        }
        
        threshold.updateThreshold(score);
        return score;
    }
    
    /**
     * 生成分析报告
     */
    private String generateAnalysisReport(double pathScore, double efficiencyScore, 
                                        double behaviorScore, double depthScore, double timeScore) {
        StringBuilder report = new StringBuilder();
        
        if (pathScore > 20) {
            report.append("路径异常(评分:").append(String.format("%.1f", pathScore)).append(") ");
        }
        if (efficiencyScore > 20) {
            report.append("效率异常(评分:").append(String.format("%.1f", efficiencyScore)).append(") ");
        }
        if (behaviorScore > 20) {
            report.append("行为异常(评分:").append(String.format("%.1f", behaviorScore)).append(") ");
        }
        if (depthScore > 20) {
            report.append("深度异常(评分:").append(String.format("%.1f", depthScore)).append(") ");
        }
        if (timeScore > 20) {
            report.append("时间异常(评分:").append(String.format("%.1f", timeScore)).append(") ");
        }
        
        if (report.length() == 0) {
            report.append("行为正常");
        }
        
        return report.toString().trim();
    }
    
    /**
     * 启动定期分析任务
     */
    private void startPeriodicAnalysis() {
        new BukkitRunnable() {
            @Override
            public void run() {
                performPeriodicAnalysis();
            }
        }.runTaskTimerAsynchronously(plugin, 1200L, 1200L); // 每分钟执行一次
    }
    
    /**
     * 执行定期分析
     */
    private void performPeriodicAnalysis() {
        try {
            // 分析所有在线玩家
            plugin.getServer().getOnlinePlayers().forEach(player -> {
                DetectionResult result = analyzePlayer(player.getUniqueId());
                
                // 如果风险评分过高，触发处罚系统
                if (result.getRiskScore() > 60) {
                    plugin.getPunishmentSystem().handleSuspiciousPlayer(player.getUniqueId(), result);
                }
            });
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "定期分析执行失败", e);
        }
    }
    
    /**
     * 获取最后的检测结果
     */
    public DetectionResult getLastResult(UUID playerId) {
        return lastResults.get(playerId);
    }
    
    /**
     * 关闭检测引擎
     */
    public void shutdown() {
        plugin.getLogger().info("正在关闭检测引擎...");
        
        // 清理缓存数据
        playerThresholds.clear();
        lastResults.clear();
        
        plugin.getLogger().info("检测引擎已关闭");
    }
    
    /**
     * 动态阈值内部类
     */
    private static class DynamicThreshold {
        private double baseThreshold = 50.0;
        private final List<Double> recentScores = new ArrayList<>();
        
        public void updateThreshold(double score) {
            recentScores.add(score);
            
            // 保持最近20个评分
            if (recentScores.size() > 20) {
                recentScores.remove(0);
            }
            
            // 根据最近评分调整基础阈值
            if (recentScores.size() >= 10) {
                double avgScore = recentScores.stream()
                    .mapToDouble(Double::doubleValue)
                    .average()
                    .orElse(50.0);
                
                // 动态调整阈值
                if (avgScore < 20) {
                    baseThreshold = Math.max(30, baseThreshold - 1);
                } else if (avgScore > 70) {
                    baseThreshold = Math.min(80, baseThreshold + 1);
                }
            }
        }
        
        public double getThreshold() {
            return baseThreshold;
        }
    }
    
    /**
     * 矿脉数据结构
     */
    private static class OreVein {
        private final List<MiningEvent> ores;
        private final Material oreType;
        private final double centerX, centerY, centerZ;
        private final double radius;
        private final long timeSpan;
        
        public OreVein(List<MiningEvent> ores) {
            this.ores = new ArrayList<>(ores);
            this.oreType = ores.get(0).getBlockType();
            
            // 计算矿脉中心点
            double sumX = 0, sumY = 0, sumZ = 0;
            for (MiningEvent ore : ores) {
                sumX += ore.getBlockLocation().getX();
                sumY += ore.getBlockLocation().getY();
                sumZ += ore.getBlockLocation().getZ();
            }
            this.centerX = sumX / ores.size();
            this.centerY = sumY / ores.size();
            this.centerZ = sumZ / ores.size();
            
            // 计算矿脉半径（最远矿物到中心的距离）
            double maxDistance = 0;
            for (MiningEvent ore : ores) {
                double distance = Math.sqrt(
                    Math.pow(ore.getBlockLocation().getX() - centerX, 2) +
                    Math.pow(ore.getBlockLocation().getY() - centerY, 2) +
                    Math.pow(ore.getBlockLocation().getZ() - centerZ, 2)
                );
                maxDistance = Math.max(maxDistance, distance);
            }
            this.radius = maxDistance;
            
            // 计算时间跨度
            long minTime = ores.stream().mapToLong(MiningEvent::getTimestamp).min().orElse(0);
            long maxTime = ores.stream().mapToLong(MiningEvent::getTimestamp).max().orElse(0);
            this.timeSpan = maxTime - minTime;
        }
        
        public boolean contains(MiningEvent ore) {
            if (ore.getBlockType() != oreType) {
                return false;
            }
            
            double distance = Math.sqrt(
                Math.pow(ore.getBlockLocation().getX() - centerX, 2) +
                Math.pow(ore.getBlockLocation().getY() - centerY, 2) +
                Math.pow(ore.getBlockLocation().getZ() - centerZ, 2)
            );
            
            // 矿脉半径内且时间合理
            return distance <= radius + 3.0; // 允许3格的扩展
        }
        
        public List<MiningEvent> getOres() { return ores; }
        public Material getOreType() { return oreType; }
        public double getRadius() { return radius; }
        public long getTimeSpan() { return timeSpan; }
    }
    
    /**
     * 检测矿脉
     */
    private List<OreVein> detectOreVeins(List<MiningEvent> valuableOres) {
        List<OreVein> veins = new ArrayList<>();
        Map<Material, List<MiningEvent>> oresByType = new HashMap<>();
        
        // 按矿物类型分组
        for (MiningEvent ore : valuableOres) {
            oresByType.computeIfAbsent(ore.getBlockType(), k -> new ArrayList<>()).add(ore);
        }
        
        // 为每种矿物类型检测矿脉
        for (Map.Entry<Material, List<MiningEvent>> entry : oresByType.entrySet()) {
            List<MiningEvent> ores = entry.getValue();
            if (ores.size() < 2) continue;
            
            // 使用聚类算法检测矿脉
            List<List<MiningEvent>> clusters = clusterOres(ores);
            
            for (List<MiningEvent> cluster : clusters) {
                if (cluster.size() >= 2) {
                    veins.add(new OreVein(cluster));
                }
            }
        }
        
        return veins;
    }
    
    /**
     * 矿物聚类算法
     */
    private List<List<MiningEvent>> clusterOres(List<MiningEvent> ores) {
        List<List<MiningEvent>> clusters = new ArrayList<>();
        boolean[] visited = new boolean[ores.size()];
        
        for (int i = 0; i < ores.size(); i++) {
            if (visited[i]) continue;
            
            List<MiningEvent> cluster = new ArrayList<>();
            Queue<Integer> queue = new LinkedList<>();
            queue.offer(i);
            visited[i] = true;
            
            while (!queue.isEmpty()) {
                int current = queue.poll();
                cluster.add(ores.get(current));
                
                // 查找邻近的矿物
                for (int j = 0; j < ores.size(); j++) {
                    if (visited[j]) continue;
                    
                    double distance = ores.get(current).getBlockLocation().distance(
                        ores.get(j).getBlockLocation());
                    long timeDiff = Math.abs(ores.get(current).getTimestamp() - 
                        ores.get(j).getTimestamp());
                    
                    // 距离近且时间相近的矿物属于同一矿脉
                    if (distance <= 8.0 && timeDiff <= 300000) { // 8格内，5分钟内
                        visited[j] = true;
                        queue.offer(j);
                    }
                }
            }
            
            if (cluster.size() >= 2) {
                clusters.add(cluster);
            }
        }
        
        return clusters;
    }
    
    /**
     * 检查两个矿物是否在同一矿脉中
     */
    private boolean isInSameOreVein(MiningEvent ore1, MiningEvent ore2, List<OreVein> veins) {
        for (OreVein vein : veins) {
            if (vein.contains(ore1) && vein.contains(ore2)) {
                return true;
            }
        }
        return false;
    }
}