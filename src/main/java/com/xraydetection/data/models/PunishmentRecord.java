package com.xraydetection.data.models;

import java.util.UUID;

/**
 * 处罚记录数据模型
 * 记录对玩家的处罚信息
 */
public class PunishmentRecord {
    
    private final UUID playerId;
    private final String playerName;
    private final PunishmentType type;
    private final String reason;
    private final long timestamp;
    private final long duration; // 处罚持续时间（毫秒），0表示永久
    private final String adminName;
    private final double riskScore; // 触发处罚时的风险评分
    private boolean active; // 处罚是否仍然有效
    private long expireTime; // 处罚到期时间
    
    public PunishmentRecord(UUID playerId, String playerName, PunishmentType type, 
                           String reason, long duration, String adminName, double riskScore) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.type = type;
        this.reason = reason;
        this.timestamp = System.currentTimeMillis();
        this.duration = duration;
        this.adminName = adminName;
        this.riskScore = riskScore;
        this.active = true;
        
        // 计算到期时间
        if (duration > 0) {
            this.expireTime = timestamp + duration;
        } else {
            this.expireTime = 0; // 永久处罚
        }
    }
    
    /**
     * 检查处罚是否已过期
     */
    public boolean isExpired() {
        if (duration == 0) {
            return false; // 永久处罚不会过期
        }
        return System.currentTimeMillis() > expireTime;
    }
    
    /**
     * 检查处罚是否仍然有效
     */
    public boolean isActive() {
        return active && !isExpired();
    }
    
    /**
     * 手动设置处罚为无效（例如管理员撤销）
     */
    public void setInactive() {
        this.active = false;
    }
    
    /**
     * 获取剩余处罚时间（毫秒）
     */
    public long getRemainingTime() {
        if (!isActive()) {
            return 0;
        }
        if (duration == 0) {
            return Long.MAX_VALUE; // 永久处罚
        }
        return Math.max(0, expireTime - System.currentTimeMillis());
    }
    
    /**
     * 获取处罚严重程度等级
     */
    public int getSeverityLevel() {
        switch (type) {
            case WARNING:
                return 1;
            case RESTRICTION:
                return 2;
            case SEVERE_RESTRICTION:
                return 3;
            case TEMP_BAN:
                return 4;
            case PERMANENT_BAN:
                return 5;
            default:
                return 0;
        }
    }
    
    /**
     * 获取处罚描述
     */
    public String getDescription() {
        StringBuilder desc = new StringBuilder();
        desc.append(type.getDisplayName());
        
        if (duration > 0) {
            long hours = duration / (1000 * 60 * 60);
            long days = hours / 24;
            
            if (days > 0) {
                desc.append(" (持续 ").append(days).append(" 天)");
            } else if (hours > 0) {
                desc.append(" (持续 ").append(hours).append(" 小时)");
            } else {
                long minutes = duration / (1000 * 60);
                desc.append(" (持续 ").append(minutes).append(" 分钟)");
            }
        } else {
            desc.append(" (永久)");
        }
        
        return desc.toString();
    }
    
    /**
     * 转换为JSON字符串（用于存储）
     */
    public String toJson() {
        return String.format(
            "{\"playerId\":\"%s\",\"playerName\":\"%s\",\"type\":\"%s\"," +
            "\"reason\":\"%s\",\"timestamp\":%d,\"duration\":%d," +
            "\"adminName\":\"%s\",\"riskScore\":%.2f,\"active\":%b,\"expireTime\":%d}",
            playerId.toString(), playerName, type.name(), reason.replace("\"", "\\\""),
            timestamp, duration, adminName, riskScore, active, expireTime
        );
    }
    
    // Getter 方法
    public UUID getPlayerId() {
        return playerId;
    }
    
    public String getPlayerName() {
        return playerName;
    }
    
    public PunishmentType getType() {
        return type;
    }
    
    public String getReason() {
        return reason;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public long getDuration() {
        return duration;
    }
    
    public String getAdminName() {
        return adminName;
    }
    
    public double getRiskScore() {
        return riskScore;
    }
    
    public long getExpireTime() {
        return expireTime;
    }
    
    @Override
    public String toString() {
        return String.format(
            "PunishmentRecord{player=%s, type=%s, reason='%s', timestamp=%d, duration=%d, admin=%s, riskScore=%.2f, active=%b}",
            playerName, type, reason, timestamp, duration, adminName, riskScore, active
        );
    }
    
    /**
     * 处罚类型枚举
     */
    public enum PunishmentType {
        WARNING("警告", "给予玩家警告，记录在案"),
        RESTRICTION("限制挖矿", "限制玩家在特定深度挖矿"),
        SEVERE_RESTRICTION("严重限制", "严重限制玩家挖矿行为"),
        TEMP_BAN("临时封禁", "临时封禁玩家"),
        PERMANENT_BAN("永久封禁", "永久封禁玩家");
        
        private final String displayName;
        private final String description;
        
        PunishmentType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getDescription() {
            return description;
        }
        
        /**
         * 根据风险评分推荐处罚类型
         */
        public static PunishmentType recommendByRiskScore(double riskScore, int previousPunishments) {
            if (riskScore < 30) {
                return WARNING;
            } else if (riskScore < 50) {
                return previousPunishments > 2 ? RESTRICTION : WARNING;
            } else if (riskScore < 70) {
                return previousPunishments > 1 ? SEVERE_RESTRICTION : RESTRICTION;
            } else if (riskScore < 90) {
                return previousPunishments > 0 ? TEMP_BAN : SEVERE_RESTRICTION;
            } else {
                return previousPunishments > 0 ? PERMANENT_BAN : TEMP_BAN;
            }
        }
        
        /**
         * 获取推荐的处罚持续时间（毫秒）
         */
        public long getRecommendedDuration(int previousPunishments) {
            switch (this) {
                case WARNING:
                    return 0; // 警告无持续时间
                case RESTRICTION:
                    return (1 + previousPunishments) * 60 * 60 * 1000L; // 1-4小时
                case SEVERE_RESTRICTION:
                    return (6 + previousPunishments * 6) * 60 * 60 * 1000L; // 6-24小时
                case TEMP_BAN:
                    return (1 + previousPunishments) * 24 * 60 * 60 * 1000L; // 1-7天
                case PERMANENT_BAN:
                    return 0; // 永久
                default:
                    return 60 * 60 * 1000L; // 默认1小时
            }
        }
    }
}