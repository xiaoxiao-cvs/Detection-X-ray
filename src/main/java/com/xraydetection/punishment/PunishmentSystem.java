package com.xraydetection.punishment;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.PlayerMiningStats;
import com.xraydetection.data.models.PunishmentRecord;
import com.xraydetection.detection.DetectionResult;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * 处罚系统
 * 负责根据检测结果对玩家执行相应的处罚措施
 */
public class PunishmentSystem {
    
    private final XRayDetectionPlugin plugin;
    
    // 活跃处罚缓存
    private final Map<UUID, List<PunishmentRecord>> activePunishments;
    
    // 处罚配置
    private final double warningThreshold;
    private final double restrictionThreshold;
    private final double severeRestrictionThreshold;
    private final double tempBanThreshold;
    private final double permanentBanThreshold;
    
    // 处罚冷却时间
    private final Map<UUID, Long> lastPunishmentTime;
    private final long punishmentCooldown;
    
    public PunishmentSystem(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.activePunishments = new ConcurrentHashMap<>();
        this.lastPunishmentTime = new ConcurrentHashMap<>();
        
        // 从配置文件读取阈值
        this.warningThreshold = plugin.getConfigManager().getDouble("punishment.thresholds.warning", 30.0);
        this.restrictionThreshold = plugin.getConfigManager().getDouble("punishment.thresholds.restriction", 50.0);
        this.severeRestrictionThreshold = plugin.getConfigManager().getDouble("punishment.thresholds.severe_restriction", 65.0);
        this.tempBanThreshold = plugin.getConfigManager().getDouble("punishment.thresholds.temp_ban", 80.0);
        this.permanentBanThreshold = plugin.getConfigManager().getDouble("punishment.thresholds.permanent_ban", 95.0);
        
        this.punishmentCooldown = plugin.getConfigManager().getLong("punishment.cooldown", 300000); // 5分钟
        
        startPunishmentCleanupTask();
    }
    
    /**
     * 处理可疑玩家
     */
    public void handleSuspiciousPlayer(UUID playerId, DetectionResult result) {
        String playerName = Bukkit.getOfflinePlayer(playerId).getName();
        
        plugin.getLogManager().logDebug("开始处理可疑玩家: " + playerName + ", 风险评分: " + String.format("%.2f", result.getRiskScore()), playerName);
        
        // 检查处罚冷却时间
        if (isInCooldown(playerId)) {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 在处罚冷却时间内，跳过处罚", playerName);
            return;
        }
        
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 不在线，跳过处罚", playerName);
            return;
        }
        
        // 检查玩家是否有绕过权限
        if (player.hasPermission("xraydetection.bypass")) {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 拥有绕过权限，跳过处罚", playerName);
            return;
        }
        
        // 获取玩家统计数据
        PlayerMiningStats stats = plugin.getDataManager().getPlayerStats(playerId);
        if (stats == null) {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 无统计数据，跳过处罚", playerName);
            return;
        }
        
        plugin.getLogManager().logDebug("玩家 " + playerName + " 历史处罚记录 - 警告: " + stats.getWarningCount() + 
            ", 限制: " + stats.getRestrictionCount() + ", 封禁: " + stats.getBanCount(), playerName);
        
        // 确定处罚类型
        PunishmentRecord.PunishmentType punishmentType = determinePunishmentType(result, stats);
        
        if (punishmentType != null) {
            plugin.getLogManager().logDebug("确定处罚类型: " + punishmentType.name() + " 对玩家 " + playerName, playerName);
            executePunishment(player, punishmentType, result, stats);
        } else {
            plugin.getLogManager().logDebug("玩家 " + playerName + " 风险评分未达到处罚阈值，无需处罚", playerName);
        }
    }
    
    /**
     * 确定处罚类型
     */
    private PunishmentRecord.PunishmentType determinePunishmentType(DetectionResult result, PlayerMiningStats stats) {
        double riskScore = result.getRiskScore();
        int previousPunishments = stats.getWarningCount() + stats.getRestrictionCount() + stats.getBanCount();
        
        // 根据风险评分和历史处罚记录确定处罚类型
        if (riskScore >= permanentBanThreshold) {
            return PunishmentRecord.PunishmentType.PERMANENT_BAN;
        } else if (riskScore >= tempBanThreshold) {
            return previousPunishments > 2 ? PunishmentRecord.PunishmentType.PERMANENT_BAN : PunishmentRecord.PunishmentType.TEMP_BAN;
        } else if (riskScore >= severeRestrictionThreshold) {
            return previousPunishments > 1 ? PunishmentRecord.PunishmentType.TEMP_BAN : PunishmentRecord.PunishmentType.SEVERE_RESTRICTION;
        } else if (riskScore >= restrictionThreshold) {
            return previousPunishments > 0 ? PunishmentRecord.PunishmentType.SEVERE_RESTRICTION : PunishmentRecord.PunishmentType.RESTRICTION;
        } else if (riskScore >= warningThreshold) {
            return PunishmentRecord.PunishmentType.WARNING;
        }
        
        return null;
    }
    
    /**
     * 执行处罚
     */
    private void executePunishment(Player player, PunishmentRecord.PunishmentType type, 
                                 DetectionResult result, PlayerMiningStats stats) {
        
        UUID playerId = player.getUniqueId();
        String playerName = player.getName();
        
        plugin.getLogManager().logDebug("开始执行处罚 - 玩家: " + playerName + ", 类型: " + type.name(), playerName);
        
        // 计算处罚持续时间
        int previousPunishments = stats.getWarningCount() + stats.getRestrictionCount() + stats.getBanCount();
        long duration = type.getRecommendedDuration(previousPunishments);
        
        plugin.getLogManager().logDebug("处罚持续时间: " + formatDuration(duration) + " (基于 " + previousPunishments + " 次历史处罚)", playerName);
        
        // 创建处罚记录
        PunishmentRecord punishment = new PunishmentRecord(
            playerId, playerName, type, result.getReason(), 
            duration, "系统", result.getRiskScore()
        );
        
        plugin.getLogManager().logDebug("创建处罚记录 - 类型: " + punishment.getType().getDisplayName() + ", 原因: " + result.getReason(), playerName);
        
        // 执行具体的处罚措施
        plugin.getLogManager().logDebug("执行具体处罚措施: " + type.name(), playerName);
        
        switch (type) {
            case WARNING:
                executeWarning(player, punishment);
                break;
            case RESTRICTION:
                executeRestriction(player, punishment);
                break;
            case SEVERE_RESTRICTION:
                executeSevereRestriction(player, punishment);
                break;
            case TEMP_BAN:
                executeTempBan(player, punishment);
                break;
            case PERMANENT_BAN:
                executePermanentBan(player, punishment);
                break;
        }
        
        plugin.getLogManager().logDebug("处罚措施执行完成，开始保存数据", playerName);
        
        // 保存处罚记录
        plugin.getDataManager().savePunishment(punishment);
        stats.addPunishment(punishment);
        
        // 添加到活跃处罚列表
        addActivePunishment(playerId, punishment);
        
        // 更新最后处罚时间
        lastPunishmentTime.put(playerId, System.currentTimeMillis());
        
        plugin.getLogManager().logDebug("处罚执行完成 - 玩家: " + playerName + ", 类型: " + type.name() + ", 持续时间: " + formatDuration(duration), playerName);
        
        // 通知管理员
        notifyAdmins(punishment, result);
        
        // 记录日志
        plugin.getLogger().info(String.format(
            "对玩家 %s 执行处罚: %s (风险评分: %.2f, 原因: %s)",
            playerName, type.getDisplayName(), result.getRiskScore(), result.getReason()
        ));
    }
    
    /**
     * 执行警告
     */
    private void executeWarning(Player player, PunishmentRecord punishment) {
        String message = plugin.getConfigManager().getString("messages.warning", 
            "§e⚠ 警告: 检测到可疑的挖矿行为，请注意您的游戏方式！");
        
        player.sendMessage("§c=== X-Ray检测系统 ===");
        player.sendMessage(message);
        player.sendMessage("§7原因: " + punishment.getReason());
        player.sendMessage("§7如有疑问，请联系管理员");
        player.sendMessage("§c=====================");
        
        // 播放警告音效
        player.playSound(player.getLocation(), "ENTITY_VILLAGER_NO", 1.0f, 1.0f);
    }
    
    /**
     * 执行挖矿限制
     */
    private void executeRestriction(Player player, PunishmentRecord punishment) {
        String message = plugin.getConfigManager().getString("messages.restriction", 
            "§c您的挖矿行为已被限制，限制时间: %duration%");
        
        message = message.replace("%duration%", formatDuration(punishment.getDuration()));
        
        player.sendMessage("§c=== 挖矿限制 ===");
        player.sendMessage(message);
        player.sendMessage("§7原因: " + punishment.getReason());
        player.sendMessage("§7限制期间您无法在Y=5-15层挖矿");
        player.sendMessage("§c===============");
        
        // 播放限制音效
        player.playSound(player.getLocation(), "BLOCK_ANVIL_LAND", 1.0f, 0.5f);
    }
    
    /**
     * 执行严重限制
     */
    private void executeSevereRestriction(Player player, PunishmentRecord punishment) {
        String message = plugin.getConfigManager().getString("messages.severe_restriction", 
            "§4您的挖矿行为已被严重限制，限制时间: %duration%");
        
        message = message.replace("%duration%", formatDuration(punishment.getDuration()));
        
        player.sendMessage("§4=== 严重挖矿限制 ===");
        player.sendMessage(message);
        player.sendMessage("§7原因: " + punishment.getReason());
        player.sendMessage("§7限制期间您无法挖掘任何矿物");
        player.sendMessage("§4==================");
        
        // 播放严重限制音效
        player.playSound(player.getLocation(), "ENTITY_WITHER_SPAWN", 1.0f, 0.5f);
    }
    
    /**
     * 执行临时封禁
     */
    private void executeTempBan(Player player, PunishmentRecord punishment) {
        String reason = String.format(
            "X-Ray检测: %s\n风险评分: %.2f\n封禁时长: %s\n申诉请联系管理员",
            punishment.getReason(), punishment.getRiskScore(), formatDuration(punishment.getDuration())
        );
        
        // 延迟执行封禁，确保消息发送
        new BukkitRunnable() {
            @Override
            public void run() {
                player.kickPlayer(reason);
            }
        }.runTaskLater(plugin, 20L); // 1秒后执行
        
        player.sendMessage("§4=== 临时封禁 ===");
        player.sendMessage("§c您因使用X-Ray被临时封禁");
        player.sendMessage("§7原因: " + punishment.getReason());
        player.sendMessage("§7封禁时长: " + formatDuration(punishment.getDuration()));
        player.sendMessage("§4==============");
    }
    
    /**
     * 执行永久封禁
     */
    private void executePermanentBan(Player player, PunishmentRecord punishment) {
        String reason = String.format(
            "X-Ray检测: %s\n风险评分: %.2f\n永久封禁\n申诉请联系管理员",
            punishment.getReason(), punishment.getRiskScore()
        );
        
        // 延迟执行封禁
        new BukkitRunnable() {
            @Override
            public void run() {
                Bukkit.getBanList(org.bukkit.BanList.Type.NAME)
                    .addBan(player.getName(), reason, null, "X-Ray检测系统");
                player.kickPlayer(reason);
            }
        }.runTaskLater(plugin, 20L);
        
        player.sendMessage("§4=== 永久封禁 ===");
        player.sendMessage("§c您因使用X-Ray被永久封禁");
        player.sendMessage("§7原因: " + punishment.getReason());
        player.sendMessage("§7如有异议请联系管理员申诉");
        player.sendMessage("§4==============");
    }
    
    /**
     * 检查玩家是否在处罚冷却时间内
     */
    private boolean isInCooldown(UUID playerId) {
        Long lastTime = lastPunishmentTime.get(playerId);
        if (lastTime == null) {
            return false;
        }
        
        return (System.currentTimeMillis() - lastTime) < punishmentCooldown;
    }
    
    /**
     * 添加活跃处罚
     */
    private void addActivePunishment(UUID playerId, PunishmentRecord punishment) {
        List<PunishmentRecord> punishments = activePunishments.computeIfAbsent(playerId, 
            k -> new ArrayList<>());
        punishments.add(punishment);
    }
    
    /**
     * 检查玩家是否有活跃的处罚
     */
    public boolean hasActivePunishment(UUID playerId, PunishmentRecord.PunishmentType type) {
        List<PunishmentRecord> punishments = activePunishments.get(playerId);
        if (punishments == null) {
            return false;
        }
        
        return punishments.stream()
            .anyMatch(p -> p.getType() == type && p.isActive());
    }
    
    /**
     * 获取玩家的活跃处罚
     */
    public List<PunishmentRecord> getActivePunishments(UUID playerId) {
        List<PunishmentRecord> punishments = activePunishments.get(playerId);
        if (punishments == null) {
            return new ArrayList<>();
        }
        
        return punishments.stream()
            .filter(PunishmentRecord::isActive)
            .collect(java.util.stream.Collectors.toList());
    }
    
    /**
     * 通知管理员
     */
    private void notifyAdmins(PunishmentRecord punishment, DetectionResult result) {
        if (!plugin.getConfigManager().getBoolean("punishment.notify_admins", true)) {
            return;
        }
        
        String message = String.format(
            "§c[X-Ray检测] §f玩家 §e%s §f被处罚: §c%s §f(评分: §6%.1f§f)",
            punishment.getPlayerName(), punishment.getType().getDisplayName(), result.getRiskScore()
        );
        
        // 通知所有有权限的在线管理员
        Bukkit.getOnlinePlayers().stream()
            .filter(p -> p.hasPermission("xraydetection.admin"))
            .forEach(admin -> {
                admin.sendMessage(message);
                admin.sendMessage("§7原因: " + result.getReason());
            });
        
        // 记录到控制台
        plugin.getLogger().info(String.format(
            "X-Ray检测处罚: %s - %s (评分: %.2f)",
            punishment.getPlayerName(), punishment.getType().getDisplayName(), result.getRiskScore()
        ));
    }
    
    /**
     * 格式化持续时间
     */
    private String formatDuration(long duration) {
        if (duration == 0) {
            return "永久";
        }
        
        long seconds = duration / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;
        
        if (days > 0) {
            return days + "天" + (hours % 24) + "小时";
        } else if (hours > 0) {
            return hours + "小时" + (minutes % 60) + "分钟";
        } else if (minutes > 0) {
            return minutes + "分钟";
        } else {
            return seconds + "秒";
        }
    }
    
    /**
     * 启动处罚清理任务
     */
    private void startPunishmentCleanupTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupExpiredPunishments();
            }
        }.runTaskTimerAsynchronously(plugin, 1200L, 1200L); // 每分钟执行一次
    }
    
    /**
     * 清理过期的处罚
     */
    private void cleanupExpiredPunishments() {
        activePunishments.forEach((playerId, punishments) -> {
            punishments.removeIf(punishment -> !punishment.isActive());
        });
        
        // 移除空的处罚列表
        activePunishments.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }
    
    /**
     * 手动撤销处罚
     */
    public boolean revokePunishment(UUID playerId, String adminName) {
        List<PunishmentRecord> punishments = activePunishments.get(playerId);
        if (punishments == null || punishments.isEmpty()) {
            return false;
        }
        
        // 撤销最新的活跃处罚
        Optional<PunishmentRecord> latestPunishment = punishments.stream()
            .filter(PunishmentRecord::isActive)
            .max(Comparator.comparing(PunishmentRecord::getTimestamp));
        
        if (latestPunishment.isPresent()) {
            PunishmentRecord punishment = latestPunishment.get();
            punishment.setInactive();
            
            // 通知相关人员
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.sendMessage("§a您的处罚已被管理员 " + adminName + " 撤销");
            }
            
            plugin.getLogger().info(String.format(
                "管理员 %s 撤销了玩家 %s 的处罚: %s",
                adminName, punishment.getPlayerName(), punishment.getType().getDisplayName()
            ));
            
            return true;
        }
        
        return false;
    }
    
    /**
     * 获取处罚统计信息
     */
    public Map<String, Integer> getPunishmentStatistics() {
        Map<String, Integer> stats = new HashMap<>();
        
        activePunishments.values().stream()
            .flatMap(List::stream)
            .filter(PunishmentRecord::isActive)
            .forEach(punishment -> {
                String type = punishment.getType().name();
                stats.put(type, stats.getOrDefault(type, 0) + 1);
            });
        
        return stats;
    }
    
    /**
     * 关闭处罚系统
     */
    public void shutdown() {
        plugin.getLogger().info("正在关闭处罚系统...");
        
        // 保存所有活跃的处罚记录
        activePunishments.values().stream()
            .flatMap(List::stream)
            .filter(PunishmentRecord::isActive)
            .forEach(punishment -> {
                plugin.getDataManager().savePunishment(punishment);
            });
        
        activePunishments.clear();
        lastPunishmentTime.clear();
        
        plugin.getLogger().info("处罚系统已关闭");
    }
}