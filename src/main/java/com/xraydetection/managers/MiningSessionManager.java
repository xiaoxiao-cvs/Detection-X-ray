package com.xraydetection.managers;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.MiningEvent;
// 移除错误的导入
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 挖矿会话管理器
 * 管理所有玩家的挖矿会话，自动创建、更新和结束会话
 */
public class MiningSessionManager {
    
    private final XRayDetectionPlugin plugin;
    private final Map<UUID, MiningSession> activeSessions;
    private final List<MiningSession> completedSessions;
    private final int maxCompletedSessions = 100; // 最多保存100个已完成的会话
    
    // 会话检查任务
    private BukkitRunnable sessionCheckTask;
    
    public MiningSessionManager(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.activeSessions = new ConcurrentHashMap<>();
        this.completedSessions = new ArrayList<>();
        
        startSessionCheckTask();
    }
    
    /**
     * 处理挖矿事件
     */
    public void handleMiningEvent(MiningEvent event) {
        UUID playerId = event.getPlayerId();
        
        // 获取或创建会话
        MiningSession session = activeSessions.get(playerId);
        if (session == null) {
            session = new MiningSession(playerId);
            activeSessions.put(playerId, session);
            
            plugin.getLogger().info("为玩家 " + getPlayerName(playerId) + " 创建新的挖矿会话");
        }
        
        // 添加挖矿事件到会话
        session.addMiningEvent(event);
    }
    
    /**
     * 获取玩家当前的活跃会话
     */
    public MiningSession getActiveSession(UUID playerId) {
        return activeSessions.get(playerId);
    }
    
    /**
     * 获取玩家的历史会话
     */
    public List<MiningSession> getPlayerSessions(UUID playerId) {
        List<MiningSession> playerSessions = new ArrayList<>();
        
        // 添加活跃会话
        MiningSession activeSession = activeSessions.get(playerId);
        if (activeSession != null) {
            playerSessions.add(activeSession);
        }
        
        // 添加已完成的会话
        synchronized (completedSessions) {
            for (MiningSession session : completedSessions) {
                if (session.getPlayerId().equals(playerId)) {
                    playerSessions.add(session);
                }
            }
        }
        
        // 按时间排序（最新的在前）
        playerSessions.sort((s1, s2) -> Long.compare(s2.getStartTime(), s1.getStartTime()));
        
        return playerSessions;
    }
    
    /**
     * 手动结束玩家的会话
     */
    public void endPlayerSession(UUID playerId) {
        MiningSession session = activeSessions.remove(playerId);
        if (session != null) {
            session.endSession();
            addCompletedSession(session);
            
            plugin.getLogger().info("手动结束玩家 " + getPlayerName(playerId) + " 的挖矿会话");
        }
    }
    
    /**
     * 获取会话统计信息
     */
    public String getSessionStats() {
        StringBuilder stats = new StringBuilder();
        stats.append("=== 挖矿会话统计 ===").append("\n");
        stats.append("活跃会话数: ").append(activeSessions.size()).append("\n");
        stats.append("已完成会话数: ").append(completedSessions.size()).append("\n");
        
        if (!activeSessions.isEmpty()) {
            stats.append("\n=== 当前活跃会话 ===").append("\n");
            for (MiningSession session : activeSessions.values()) {
                stats.append("玩家: ").append(getPlayerName(session.getPlayerId()))
                     .append(", 挖掘方块: ").append(session.getTotalBlocksMined())
                     .append(", 矿物: ").append(session.getTotalOresMined())
                     .append(", 持续时间: ").append(session.getSessionDuration() / 1000).append("秒\n");
            }
        }
        
        return stats.toString();
    }
    
    /**
     * 获取玩家详细的挖矿报告
     */
    public String getPlayerMiningReport(UUID playerId) {
        List<MiningSession> sessions = getPlayerSessions(playerId);
        if (sessions.isEmpty()) {
            return "玩家 " + getPlayerName(playerId) + " 没有挖矿记录";
        }
        
        StringBuilder report = new StringBuilder();
        report.append("=== ").append(getPlayerName(playerId)).append(" 的挖矿报告 ===").append("\n");
        report.append("总会话数: ").append(sessions.size()).append("\n\n");
        
        for (int i = 0; i < Math.min(sessions.size(), 5); i++) { // 显示最近5个会话
            MiningSession session = sessions.get(i);
            report.append("--- 会话 ").append(i + 1).append(" ---\n");
            report.append(session.generateSummary()).append("\n");
        }
        
        return report.toString();
    }
    
    /**
     * 启动会话检查任务
     */
    private void startSessionCheckTask() {
        sessionCheckTask = new BukkitRunnable() {
            @Override
            public void run() {
                checkAndEndExpiredSessions();
            }
        };
        
        // 每30秒检查一次过期会话
        sessionCheckTask.runTaskTimer(plugin, 20L * 30, 20L * 30);
    }
    
    /**
     * 检查并结束过期的会话
     */
    private void checkAndEndExpiredSessions() {
        long currentTime = System.currentTimeMillis();
        List<UUID> expiredSessions = new ArrayList<>();
        
        for (Map.Entry<UUID, MiningSession> entry : activeSessions.entrySet()) {
            MiningSession session = entry.getValue();
            // 30分钟无活动则结束会话
            if (session.isExpired(30 * 60 * 1000)) {
                expiredSessions.add(entry.getKey());
            }
        }
        
        // 结束过期的会话
        for (UUID playerId : expiredSessions) {
            MiningSession session = activeSessions.remove(playerId);
            if (session != null) {
                session.endSession();
                addCompletedSession(session);
                
                plugin.getLogger().info("自动结束玩家 " + getPlayerName(playerId) + " 的过期挖矿会话");
            }
        }
    }
    
    /**
     * 添加已完成的会话
     */
    private void addCompletedSession(MiningSession session) {
        synchronized (completedSessions) {
            completedSessions.add(session);
            
            // 如果超过最大数量，移除最旧的会话
            if (completedSessions.size() > maxCompletedSessions) {
                completedSessions.sort((s1, s2) -> Long.compare(s1.getStartTime(), s2.getStartTime()));
                completedSessions.remove(0);
            }
        }
    }
    
    /**
     * 获取玩家名称
     */
    private String getPlayerName(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        return player != null ? player.getName() : playerId.toString();
    }
    
    /**
     * 关闭管理器
     */
    public void shutdown() {
        if (sessionCheckTask != null) {
            sessionCheckTask.cancel();
        }
        
        // 结束所有活跃会话
        for (MiningSession session : activeSessions.values()) {
            session.endSession();
            addCompletedSession(session);
        }
        activeSessions.clear();
    }
    
    /**
     * 清理玩家的所有会话数据
     */
    public void clearPlayerData(UUID playerId) {
        activeSessions.remove(playerId);
        
        synchronized (completedSessions) {
            completedSessions.removeIf(session -> session.getPlayerId().equals(playerId));
        }
    }
    
    /**
     * 获取所有活跃会话
     */
    public Collection<MiningSession> getActiveSessions() {
        return new ArrayList<>(activeSessions.values());
    }
    
    /**
     * 获取所有已完成的会话
     */
    public List<MiningSession> getCompletedSessions() {
        synchronized (completedSessions) {
            return new ArrayList<>(completedSessions);
        }
    }
}