package com.xraydetection.detection;

import java.util.UUID;

/**
 * 检测结果数据模型
 * 封装X-Ray检测的结果信息
 */
public class DetectionResult {
    
    private final UUID playerId;
    private final double riskScore;
    private final String reason;
    private final long timestamp;
    private final RiskLevel riskLevel;
    private final boolean requiresAction;
    
    public DetectionResult(UUID playerId, double riskScore, String reason) {
        this.playerId = playerId;
        this.riskScore = Math.max(0.0, Math.min(100.0, riskScore)); // 限制在0-100范围内
        this.reason = reason != null ? reason : "未知原因";
        this.timestamp = System.currentTimeMillis();
        this.riskLevel = calculateRiskLevel(this.riskScore);
        this.requiresAction = this.riskScore >= 30.0; // 风险评分超过30需要采取行动
    }
    
    /**
     * 根据风险评分计算风险等级
     */
    private RiskLevel calculateRiskLevel(double score) {
        if (score < 20) {
            return RiskLevel.LOW;
        } else if (score < 40) {
            return RiskLevel.MEDIUM;
        } else if (score < 60) {
            return RiskLevel.HIGH;
        } else if (score < 80) {
            return RiskLevel.VERY_HIGH;
        } else {
            return RiskLevel.CRITICAL;
        }
    }
    
    /**
     * 获取风险等级的颜色代码（用于显示）
     */
    public String getRiskLevelColor() {
        switch (riskLevel) {
            case LOW:
                return "§a"; // 绿色
            case MEDIUM:
                return "§e"; // 黄色
            case HIGH:
                return "§6"; // 橙色
            case VERY_HIGH:
                return "§c"; // 红色
            case CRITICAL:
                return "§4"; // 深红色
            default:
                return "§f"; // 白色
        }
    }
    
    /**
     * 获取风险等级的显示名称
     */
    public String getRiskLevelDisplayName() {
        switch (riskLevel) {
            case LOW:
                return "低风险";
            case MEDIUM:
                return "中等风险";
            case HIGH:
                return "高风险";
            case VERY_HIGH:
                return "极高风险";
            case CRITICAL:
                return "严重风险";
            default:
                return "未知";
        }
    }
    
    /**
     * 获取推荐的处理建议
     */
    public String getRecommendedAction() {
        switch (riskLevel) {
            case LOW:
                return "继续监控";
            case MEDIUM:
                return "加强监控";
            case HIGH:
                return "发出警告";
            case VERY_HIGH:
                return "限制挖矿";
            case CRITICAL:
                return "临时封禁";
            default:
                return "无建议";
        }
    }
    
    /**
     * 检查是否需要立即处理
     */
    public boolean needsImmediateAction() {
        return riskLevel == RiskLevel.CRITICAL || riskScore >= 80.0;
    }
    
    /**
     * 检查是否需要管理员通知
     */
    public boolean needsAdminNotification() {
        return riskLevel.ordinal() >= RiskLevel.HIGH.ordinal();
    }
    
    /**
     * 获取详细的分析报告
     */
    public String getDetailedReport() {
        StringBuilder report = new StringBuilder();
        
        report.append("=== X-Ray检测报告 ===\n");
        report.append("玩家ID: ").append(playerId.toString()).append("\n");
        report.append("检测时间: ").append(new java.util.Date(timestamp)).append("\n");
        report.append("风险评分: ").append(String.format("%.2f", riskScore)).append("/100\n");
        report.append("风险等级: ").append(getRiskLevelColor()).append(getRiskLevelDisplayName()).append("§r\n");
        report.append("检测原因: ").append(reason).append("\n");
        report.append("推荐行动: ").append(getRecommendedAction()).append("\n");
        
        if (needsImmediateAction()) {
            report.append("§c⚠ 需要立即处理！§r\n");
        }
        
        if (needsAdminNotification()) {
            report.append("§e📢 建议通知管理员§r\n");
        }
        
        return report.toString();
    }
    
    /**
     * 获取简短的摘要信息
     */
    public String getSummary() {
        return String.format("%s风险评分: %.1f - %s", 
            getRiskLevelColor(), riskScore, getRiskLevelDisplayName());
    }
    
    /**
     * 转换为JSON字符串（用于存储或传输）
     */
    public String toJson() {
        return String.format(
            "{\"playerId\":\"%s\",\"riskScore\":%.2f,\"reason\":\"%s\"," +
            "\"timestamp\":%d,\"riskLevel\":\"%s\",\"requiresAction\":%b}",
            playerId.toString(), riskScore, reason.replace("\"", "\\\""),
            timestamp, riskLevel.name(), requiresAction
        );
    }
    
    /**
     * 比较两个检测结果的风险等级
     */
    public int compareRiskLevel(DetectionResult other) {
        return Integer.compare(this.riskLevel.ordinal(), other.riskLevel.ordinal());
    }
    
    /**
     * 检查风险评分是否有显著变化
     */
    public boolean hasSignificantChange(DetectionResult previous) {
        if (previous == null) return true;
        
        double scoreDiff = Math.abs(this.riskScore - previous.riskScore);
        return scoreDiff > 15.0 || this.riskLevel != previous.riskLevel;
    }
    
    /**
     * 获取风险趋势
     */
    public RiskTrend getRiskTrend(DetectionResult previous) {
        if (previous == null) {
            return RiskTrend.STABLE;
        }
        
        double scoreDiff = this.riskScore - previous.riskScore;
        
        if (scoreDiff > 10) {
            return RiskTrend.INCREASING;
        } else if (scoreDiff < -10) {
            return RiskTrend.DECREASING;
        } else {
            return RiskTrend.STABLE;
        }
    }
    
    // Getter 方法
    public UUID getPlayerId() {
        return playerId;
    }
    
    public double getRiskScore() {
        return riskScore;
    }
    
    public String getReason() {
        return reason;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public RiskLevel getRiskLevel() {
        return riskLevel;
    }
    
    public boolean isRequiresAction() {
        return requiresAction;
    }
    
    @Override
    public String toString() {
        return String.format(
            "DetectionResult{playerId=%s, riskScore=%.2f, riskLevel=%s, reason='%s', timestamp=%d}",
            playerId, riskScore, riskLevel, reason, timestamp
        );
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        
        DetectionResult that = (DetectionResult) obj;
        return Double.compare(that.riskScore, riskScore) == 0 &&
               timestamp == that.timestamp &&
               requiresAction == that.requiresAction &&
               playerId.equals(that.playerId) &&
               reason.equals(that.reason) &&
               riskLevel == that.riskLevel;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(playerId, riskScore, reason, timestamp, riskLevel, requiresAction);
    }
    
    /**
     * 风险等级枚举
     */
    public enum RiskLevel {
        LOW("低风险", 0),
        MEDIUM("中等风险", 1),
        HIGH("高风险", 2),
        VERY_HIGH("极高风险", 3),
        CRITICAL("严重风险", 4);
        
        private final String displayName;
        private final int severity;
        
        RiskLevel(String displayName, int severity) {
            this.displayName = displayName;
            this.severity = severity;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public int getSeverity() {
            return severity;
        }
        
        /**
         * 根据风险评分获取风险等级
         */
        public static RiskLevel fromScore(double score) {
            if (score < 20) return LOW;
            if (score < 40) return MEDIUM;
            if (score < 60) return HIGH;
            if (score < 80) return VERY_HIGH;
            return CRITICAL;
        }
    }
    
    /**
     * 风险趋势枚举
     */
    public enum RiskTrend {
        DECREASING("下降", "§a↓"),
        STABLE("稳定", "§e→"),
        INCREASING("上升", "§c↑");
        
        private final String displayName;
        private final String symbol;
        
        RiskTrend(String displayName, String symbol) {
            this.displayName = displayName;
            this.symbol = symbol;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getSymbol() {
            return symbol;
        }
    }
}

// 需要导入Objects类
class Objects {
    public static int hash(Object... values) {
        return java.util.Arrays.hashCode(values);
    }
}