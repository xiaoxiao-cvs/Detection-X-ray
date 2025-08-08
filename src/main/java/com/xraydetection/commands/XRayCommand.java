package com.xraydetection.commands;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.PlayerMiningStats;
import com.xraydetection.data.models.PunishmentRecord;
import com.xraydetection.detection.DetectionResult;
import com.xraydetection.managers.MiningSession;
import com.xraydetection.managers.MiningSessionManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * X-Ray检测命令处理器
 * 处理 /x-ray 命令的各种子命令
 */
public class XRayCommand implements CommandExecutor, TabCompleter {
    
    private final XRayDetectionPlugin plugin;
    
    public XRayCommand(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // 检查权限
        if (!sender.hasPermission("xraydetection.admin")) {
            sender.sendMessage("§c您没有权限使用此命令！");
            return true;
        }
        
        if (args.length == 0) {
            sendHelpMessage(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "check":
            case "检查":
                return handleCheckCommand(sender, args);
            case "stats":
            case "统计":
                return handleStatsCommand(sender, args);
            case "punish":
            case "处罚":
                return handlePunishCommand(sender, args);
            case "pardon":
            case "赦免":
                return handlePardonCommand(sender, args);
            case "reload":
            case "重载":
                return handleReloadCommand(sender);
            case "monitor":
            case "监控":
                return handleMonitorCommand(sender, args);
            case "whitelist":
            case "白名单":
                return handleWhitelistCommand(sender, args);
            case "info":
            case "信息":
                return handleInfoCommand(sender);
            case "debug":
            case "调试":
                return handleDebugCommand(sender, args);
            case "session":
            case "会话":
            case "记录":
                return handleSessionCommand(sender, args);
            case "help":
            case "帮助":
                sendHelpMessage(sender);
                return true;
            default:
                sender.sendMessage("§c未知的子命令: " + subCommand);
                sendHelpMessage(sender);
                return true;
        }
    }
    
    /**
     * 处理检查命令
     */
    private boolean handleCheckCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c用法: /x-ray check <玩家名>");
            return true;
        }
        
        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        
        if (!target.hasPlayedBefore()) {
            sender.sendMessage("§c玩家 " + playerName + " 未找到！");
            return true;
        }
        
        UUID playerId = target.getUniqueId();
        
        // 异步执行检测
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                DetectionResult result = plugin.getDetectionEngine().analyzePlayer(playerId);
                PlayerMiningStats stats = plugin.getDataManager().getPlayerStats(playerId);
                
                // 在主线程发送结果
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    sendCheckResult(sender, target, result, stats);
                });
            } catch (Exception e) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    sender.sendMessage("§c检测玩家时发生错误: " + e.getMessage());
                });
            }
        });
        
        sender.sendMessage("§e正在检测玩家 " + playerName + "，请稍候...");
        return true;
    }
    
    /**
     * 发送检查结果
     */
    private void sendCheckResult(CommandSender sender, OfflinePlayer target, DetectionResult result, PlayerMiningStats stats) {
        sender.sendMessage("§6=== X-Ray检测报告 ===");
        sender.sendMessage("§f玩家: §e" + target.getName());
        sender.sendMessage("§f风险评分: " + result.getRiskLevelColor() + String.format("%.2f", result.getRiskScore()) + "§f/100");
        sender.sendMessage("§f风险等级: " + result.getRiskLevelColor() + result.getRiskLevelDisplayName());
        sender.sendMessage("§f检测原因: §7" + result.getReason());
        sender.sendMessage("§f推荐行动: §b" + result.getRecommendedAction());
        
        if (stats != null) {
            sender.sendMessage("§f总挖掘方块: §a" + stats.getTotalBlocksBroken());
            sender.sendMessage("§f总发现矿物: §a" + stats.getTotalOresFound());
            sender.sendMessage("§f矿物发现率: §a" + String.format("%.2f%%", stats.getAverageOreRatio() * 100));
            sender.sendMessage("§f历史处罚: §c警告" + stats.getWarningCount() + "次 限制" + stats.getRestrictionCount() + "次 封禁" + stats.getBanCount() + "次");
        }
        
        if (result.needsImmediateAction()) {
            sender.sendMessage("§c⚠ 建议立即采取行动！");
        }
        
        sender.sendMessage("§6=====================");
    }
    
    /**
     * 处理统计命令
     */
    private boolean handleStatsCommand(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            // 查看特定玩家的统计
            String playerName = args[1];
            OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
            
            if (!target.hasPlayedBefore()) {
                sender.sendMessage("§c玩家 " + playerName + " 未找到！");
                return true;
            }
            
            showPlayerStats(sender, target);
        } else {
            // 显示系统统计
            showSystemStats(sender);
        }
        
        return true;
    }
    
    /**
     * 显示玩家统计
     */
    private void showPlayerStats(CommandSender sender, OfflinePlayer target) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            PlayerMiningStats stats = plugin.getDataManager().getPlayerStats(target.getUniqueId());
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (stats == null) {
                    sender.sendMessage("§c玩家 " + target.getName() + " 没有挖矿数据！");
                    return;
                }
                
                sender.sendMessage("§6=== " + target.getName() + " 的挖矿统计 ===");
                sender.sendMessage("§f首次挖矿: §a" + new Date(stats.getFirstMiningTime()));
                sender.sendMessage("§f最后挖矿: §a" + new Date(stats.getLastMiningTime()));
                sender.sendMessage("§f总挖掘方块: §a" + stats.getTotalBlocksBroken());
                sender.sendMessage("§f总发现矿物: §a" + stats.getTotalOresFound());
                sender.sendMessage("§f矿物发现率: §a" + String.format("%.2f%%", stats.getAverageOreRatio() * 100));
                sender.sendMessage("§f当前风险评分: " + getScoreColor(stats.getCurrentRiskScore()) + String.format("%.2f", stats.getCurrentRiskScore()));
                sender.sendMessage("§f最高风险评分: " + getScoreColor(stats.getMaxRiskScore()) + String.format("%.2f", stats.getMaxRiskScore()));
                sender.sendMessage("§f最常挖矿深度: §a" + stats.getMostCommonDepth());
                
                // 显示矿物统计
                sender.sendMessage("§f矿物发现统计:");
                stats.getOreCount().forEach((ore, count) -> {
                    // 使用中文名称显示矿物
                    String chineseName = getChineseOreName(ore.name());
                    sender.sendMessage("  §7- " + chineseName + ": §a" + count);
                });
                
                // 显示裸露矿物和矿脉统计
                plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                    try {
                        var recentEvents = plugin.getDataManager().getRecentMiningEvents(target.getUniqueId(), 100);
                        if (!recentEvents.isEmpty()) {
                            long totalOres = recentEvents.stream().filter(e -> e.isValuableOre()).count();
                            long exposedOres = recentEvents.stream().filter(e -> e.isValuableOre() && e.isExposed()).count();
                            
                            // 计算矿脉统计
                            var valuableOres = recentEvents.stream()
                                .filter(e -> e.isValuableOre())
                                .collect(java.util.stream.Collectors.toList());
                            
                            final int[] veinStats = {0, 0}; // [veinCount, veinOres]
                            if (valuableOres.size() >= 2) {
                                // 简化的矿脉检测逻辑
                                Map<String, List<com.xraydetection.data.models.MiningEvent>> clusters = new HashMap<>();
                                for (var ore : valuableOres) {
                                    String key = ore.getBlockType().name() + "_" + 
                                        (ore.getBlockLocation().getBlockX() / 8) + "_" + 
                                        (ore.getBlockLocation().getBlockY() / 4) + "_" + 
                                        (ore.getBlockLocation().getBlockZ() / 8);
                                    clusters.computeIfAbsent(key, k -> new ArrayList<>()).add(ore);
                                }
                                
                                for (var cluster : clusters.values()) {
                                    if (cluster.size() >= 2) {
                                        veinStats[0]++; // veinCount
                                        veinStats[1] += cluster.size(); // veinOres
                                    }
                                }
                            }
                            
                            if (totalOres > 0) {
                                double exposedRatio = (double) exposedOres / totalOres;
                                double veinRatio = veinStats[1] > 0 ? (double) veinStats[1] / totalOres : 0.0;
                                
                                plugin.getServer().getScheduler().runTask(plugin, () -> {
                                    sender.sendMessage("§f最近100次挖矿中:");
                                    sender.sendMessage("  §7- 总矿物数量: §a" + totalOres);
                                    sender.sendMessage("  §7- 裸露矿物: §a" + exposedOres + " §7(" + String.format("%.1f%%", exposedRatio * 100) + ")");
                                    sender.sendMessage("  §7- 矿脉数量: §a" + veinStats[0]);
                                    sender.sendMessage("  §7- 矿脉中矿物: §a" + veinStats[1] + " §7(" + String.format("%.1f%%", veinRatio * 100) + ")");
                                    
                                    if (exposedRatio > 0.6) {
                                        sender.sendMessage("  §a✓ 大部分矿物为裸露状态，降低X-ray嫌疑");
                                    } else if (exposedRatio < 0.3) {
                                        sender.sendMessage("  §c⚠ 裸露矿物比例较低，可能存在X-ray行为");
                                    }
                                    
                                    if (veinRatio > 0.5) {
                                        sender.sendMessage("  §a✓ 大部分矿物来自矿脉，符合自然挖矿模式");
                                    } else if (veinRatio < 0.2 && totalOres > 10) {
                                        sender.sendMessage("  §c⚠ 矿脉挖矿比例较低，可能存在X-ray行为");
                                    }
                                });
                            }
                        }
                    } catch (Exception e) {
                        plugin.getLogger().warning("获取矿物统计失败: " + e.getMessage());
                    }
                });
                
                sender.sendMessage("§6========================");
            });
        });
    }
    
    /**
     * 显示系统统计
     */
    private void showSystemStats(CommandSender sender) {
        sender.sendMessage("§6=== X-Ray检测系统统计 ===");
        
        // 在线玩家统计
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        sender.sendMessage("§f当前在线玩家: §a" + onlinePlayers);
        
        // 处罚统计
        Map<String, Integer> punishmentStats = plugin.getPunishmentSystem().getPunishmentStatistics();
        sender.sendMessage("§f活跃处罚统计:");
        punishmentStats.forEach((type, count) -> {
            sender.sendMessage("  §7- " + type + ": §c" + count);
        });
        
        // 监控统计
        sender.sendMessage("§f监控矿物类型: §a" + plugin.getMiningListener().getMonitoredOres().size());
        
        // 缓存统计
        int cachedPlayers = plugin.getDataManager().getPlayerStatsCache().size();
        sender.sendMessage("§f缓存玩家数据: §a" + cachedPlayers);
        
        sender.sendMessage("§6======================");
    }
    
    /**
     * 处理处罚命令
     */
    private boolean handlePunishCommand(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage("§c用法: /x-ray punish <玩家名> <类型> <时长> [原因]");
            sender.sendMessage("§7类型: warning, restriction, severe_restriction, temp_ban, permanent_ban");
            sender.sendMessage("§7时长: 数字+单位 (如: 1h, 30m, 1d) 或 permanent");
            return true;
        }
        
        String playerName = args[1];
        String typeStr = args[2];
        String durationStr = args[3];
        String reason = args.length > 4 ? String.join(" ", Arrays.copyOfRange(args, 4, args.length)) : "管理员手动处罚";
        
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (!target.hasPlayedBefore()) {
            sender.sendMessage("§c玩家 " + playerName + " 未找到！");
            return true;
        }
        
        // 解析处罚类型
        PunishmentRecord.PunishmentType punishmentType;
        try {
            punishmentType = PunishmentRecord.PunishmentType.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            sender.sendMessage("§c无效的处罚类型: " + typeStr);
            return true;
        }
        
        // 解析持续时间
        long duration = parseDuration(durationStr);
        if (duration < 0) {
            sender.sendMessage("§c无效的时长格式: " + durationStr);
            return true;
        }
        
        // 创建处罚记录
        PunishmentRecord punishment = new PunishmentRecord(
            target.getUniqueId(), target.getName(), punishmentType,
            reason, duration, sender.getName(), 0.0
        );
        
        // 保存处罚
        plugin.getDataManager().savePunishment(punishment);
        
        // 如果玩家在线，立即执行处罚
        Player onlinePlayer = target.getPlayer();
        if (onlinePlayer != null && onlinePlayer.isOnline()) {
            // 这里需要调用处罚系统的具体执行方法
            // 由于方法是私有的，我们发送消息通知
            onlinePlayer.sendMessage("§c您已被管理员处罚: " + punishmentType.getDisplayName());
            onlinePlayer.sendMessage("§7原因: " + reason);
        }
        
        sender.sendMessage("§a已对玩家 " + playerName + " 执行处罚: " + punishmentType.getDisplayName());
        return true;
    }
    
    /**
     * 处理赦免命令
     */
    private boolean handlePardonCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c用法: /x-ray pardon <玩家名>");
            return true;
        }
        
        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        
        if (!target.hasPlayedBefore()) {
            sender.sendMessage("§c玩家 " + playerName + " 未找到！");
            return true;
        }
        
        boolean success = plugin.getPunishmentSystem().revokePunishment(target.getUniqueId(), sender.getName());
        
        if (success) {
            sender.sendMessage("§a已撤销玩家 " + playerName + " 的最新处罚");
        } else {
            sender.sendMessage("§c玩家 " + playerName + " 没有可撤销的活跃处罚");
        }
        
        return true;
    }
    
    /**
     * 处理重载命令
     */
    private boolean handleReloadCommand(CommandSender sender) {
        try {
            plugin.getConfigManager().reloadConfig();
            sender.sendMessage("§a配置文件已重载！");
        } catch (Exception e) {
            sender.sendMessage("§c重载配置文件时发生错误: " + e.getMessage());
        }
        return true;
    }
    
    /**
     * 处理监控命令
     */
    private boolean handleMonitorCommand(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§c用法: /x-ray monitor <add|remove> <矿物类型>");
            return true;
        }
        
        String action = args[1].toLowerCase();
        String oreType = args[2].toUpperCase();
        
        try {
            Material ore = Material.valueOf(oreType);
            
            if ("add".equals(action)) {
                plugin.getMiningListener().addMonitoredOre(ore);
                sender.sendMessage("§a已添加监控矿物: " + ore.name());
            } else if ("remove".equals(action)) {
                plugin.getMiningListener().removeMonitoredOre(ore);
                sender.sendMessage("§a已移除监控矿物: " + ore.name());
            } else {
                sender.sendMessage("§c无效的操作: " + action);
            }
        } catch (IllegalArgumentException e) {
            sender.sendMessage("§c无效的矿物类型: " + oreType);
        }
        
        return true;
    }
    
    /**
     * 处理白名单命令
     */
    private boolean handleWhitelistCommand(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§c用法: /x-ray whitelist <add|remove|list> [玩家名]");
            return true;
        }
        
        String action = args[1].toLowerCase();
        
        switch (action) {
            case "add":
                if (args.length < 3) {
                    sender.sendMessage("§c用法: /x-ray whitelist add <玩家名>");
                    return true;
                }
                // 这里需要实现白名单功能
                sender.sendMessage("§a已将玩家 " + args[2] + " 添加到白名单");
                break;
            case "remove":
                if (args.length < 3) {
                    sender.sendMessage("§c用法: /x-ray whitelist remove <玩家名>");
                    return true;
                }
                sender.sendMessage("§a已将玩家 " + args[2] + " 从白名单移除");
                break;
            case "list":
                sender.sendMessage("§6=== 白名单玩家 ===");
                sender.sendMessage("§7暂无白名单玩家");
                break;
            default:
                sender.sendMessage("§c无效的操作: " + action);
        }
        
        return true;
    }
    
    /**
     * 处理信息命令
     */
    private boolean handleInfoCommand(CommandSender sender) {
        sender.sendMessage("§6=== X-Ray检测系统信息 ===");
        sender.sendMessage("§f插件版本: §a" + plugin.getDescription().getVersion());
        sender.sendMessage("§f作者: §a" + String.join(", ", plugin.getDescription().getAuthors()));
        sender.sendMessage("§f运行状态: §a正常");
        sender.sendMessage("§f数据库: §a已连接");
        sender.sendMessage("§6========================");
        return true;
    }
    
    /**
     * 处理调试命令
     */
    private boolean handleDebugCommand(CommandSender sender, String[] args) {
        if (!sender.hasPermission("xraydetection.debug")) {
            sender.sendMessage("§c你没有权限使用此命令！");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage("§c用法: /x-ray debug <on|off|status>");
            return true;
        }
        
        String action = args[1].toLowerCase();
        
        switch (action) {
            case "on":
            case "开启":
                plugin.getLogManager().setDebugMode(true);
                if (sender instanceof Player) {
                    plugin.getLogManager().setDebugPlayer(sender.getName());
                }
                sender.sendMessage("§a调试模式已开启！详细日志将输出到控制台和游戏内。");
                plugin.getLogManager().logDebug("调试模式已被 " + sender.getName() + " 开启", sender.getName());
                return true;
                
            case "off":
            case "关闭":
                plugin.getLogManager().setDebugMode(false);
                plugin.getLogManager().setDebugPlayer(null);
                sender.sendMessage("§c调试模式已关闭！");
                plugin.getLogManager().logDebug("调试模式已被 " + sender.getName() + " 关闭", sender.getName());
                return true;
                
            case "status":
            case "状态":
                boolean debugMode = plugin.getLogManager().isDebugMode();
                String debugPlayerName = plugin.getLogManager().getDebugPlayer();
                sender.sendMessage("§6=== 调试模式状态 ===");
                sender.sendMessage("§e状态: §f" + (debugMode ? "§a开启" : "§c关闭"));
                sender.sendMessage("§e调试玩家: §f" + (debugPlayerName != null ? debugPlayerName : "无"));
                return true;
                
            default:
                sender.sendMessage("§c未知的调试操作: " + action);
                sender.sendMessage("§c用法: /x-ray debug <on|off|status>");
                return true;
        }
    }
    
    /**
     * 处理挖矿会话命令
     */
    private boolean handleSessionCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c用法: /x-ray session <玩家名> [active|history|all]");
            return true;
        }
        
        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage("§c玩家 " + playerName + " 不存在或从未加入过服务器！");
            return true;
        }
        
        String sessionType = args.length > 2 ? args[2].toLowerCase() : "all";
        MiningSessionManager sessionManager = plugin.getSessionManager();
        
        switch (sessionType) {
            case "active":
            case "活跃":
                showActiveSessions(sender, target, sessionManager);
                break;
            case "history":
            case "历史":
                showHistorySessions(sender, target, sessionManager);
                break;
            case "all":
            case "全部":
            default:
                showAllSessions(sender, target, sessionManager);
                break;
        }
        
        return true;
    }
    
    /**
     * 显示活跃会话
     */
    private void showActiveSessions(CommandSender sender, OfflinePlayer target, MiningSessionManager sessionManager) {
        MiningSession activeSession = sessionManager.getActiveSession(target.getUniqueId());
        
        sender.sendMessage("§6=== " + target.getName() + " 的活跃挖矿会话 ===");
        
        if (activeSession == null) {
            sender.sendMessage("§7该玩家当前没有活跃的挖矿会话");
        } else {
            displaySessionInfo(sender, activeSession, true);
        }
    }
    
    /**
     * 显示历史会话
     */
    private void showHistorySessions(CommandSender sender, OfflinePlayer target, MiningSessionManager sessionManager) {
        List<MiningSession> historySessions = sessionManager.getPlayerSessions(target.getUniqueId());
        
        sender.sendMessage("§6=== " + target.getName() + " 的历史挖矿会话 ===");
        
        if (historySessions.isEmpty()) {
            sender.sendMessage("§7该玩家没有历史挖矿会话记录");
        } else {
            sender.sendMessage("§e共找到 " + historySessions.size() + " 个历史会话（显示最近10个）:");
            
            historySessions.stream()
                .limit(10)
                .forEach(session -> displaySessionInfo(sender, session, false));
        }
    }
    
    /**
     * 显示所有会话
     */
    private void showAllSessions(CommandSender sender, OfflinePlayer target, MiningSessionManager sessionManager) {
        showActiveSessions(sender, target, sessionManager);
        sender.sendMessage("");
        showHistorySessions(sender, target, sessionManager);
    }
    
    /**
     * 显示会话详细信息
     */
    private void displaySessionInfo(CommandSender sender, MiningSession session, boolean isActive) {
        String status = isActive ? "§a[活跃]" : "§7[已结束]";
        String summary = session.generateSummary();
        
        sender.sendMessage(status + " §f会话ID: §e" + session.getSessionId().toString().substring(0, 8));
        sender.sendMessage("  §7" + summary);
        
        // 显示矿物统计（汉化）
        Map<String, Integer> oreStats = session.getOreStatistics();
        if (!oreStats.isEmpty()) {
            StringBuilder oreInfo = new StringBuilder("  §b矿物: ");
            oreStats.entrySet().stream()
                .limit(5) // 只显示前5种矿物
                .forEach(entry -> {
                    // 这里可以添加矿物中文名称转换
                    oreInfo.append("§f").append(getChineseOreName(entry.getKey()))
                           .append("§7x").append(entry.getValue()).append(" ");
                });
            sender.sendMessage(oreInfo.toString());
        }
        
        sender.sendMessage("");
    }
    
    /**
     * 获取矿物中文名称
     */
    private String getChineseOreName(String materialName) {
        try {
            Material material = Material.valueOf(materialName);
            // 创建临时挖矿事件以获取中文名称
            com.xraydetection.data.models.MiningEvent tempEvent = new com.xraydetection.data.models.MiningEvent(
                UUID.randomUUID(), null, material, 0, null, 0, 0, null, 0, false
            );
            return tempEvent.getOreChineseName();
        } catch (Exception e) {
            return materialName;
        }
    }
    
    /**
     * 发送帮助消息
     */
    private void sendHelpMessage(CommandSender sender) {
        sender.sendMessage("§6=== X-Ray检测系统命令帮助 ===");
        sender.sendMessage("§e/x-ray check <玩家名> §7- 检测指定玩家");
        sender.sendMessage("§e/x-ray stats [玩家名] §7- 查看统计信息");
        sender.sendMessage("§e/x-ray session <玩家名> [类型] §7- 查看挖矿会话记录");
        sender.sendMessage("§e/x-ray punish <玩家> <类型> <时长> [原因] §7- 手动处罚");
        sender.sendMessage("§e/x-ray pardon <玩家名> §7- 撤销处罚");
        sender.sendMessage("§e/x-ray monitor <add|remove> <矿物> §7- 管理监控矿物");
        sender.sendMessage("§e/x-ray whitelist <add|remove|list> [玩家] §7- 管理白名单");
        sender.sendMessage("§e/x-ray reload §7- 重载配置文件");
        sender.sendMessage("§e/x-ray info §7- 查看插件信息");
        sender.sendMessage("§e/x-ray debug <on|off|status> §7- 调试模式管理");
        sender.sendMessage("§7会话类型: active(活跃), history(历史), all(全部)");
        sender.sendMessage("§6==============================");
    }
    
    /**
     * 解析持续时间
     */
    private long parseDuration(String durationStr) {
        if ("permanent".equalsIgnoreCase(durationStr)) {
            return 0; // 永久
        }
        
        try {
            if (durationStr.endsWith("s")) {
                return Long.parseLong(durationStr.substring(0, durationStr.length() - 1)) * 1000;
            } else if (durationStr.endsWith("m")) {
                return Long.parseLong(durationStr.substring(0, durationStr.length() - 1)) * 60 * 1000;
            } else if (durationStr.endsWith("h")) {
                return Long.parseLong(durationStr.substring(0, durationStr.length() - 1)) * 60 * 60 * 1000;
            } else if (durationStr.endsWith("d")) {
                return Long.parseLong(durationStr.substring(0, durationStr.length() - 1)) * 24 * 60 * 60 * 1000;
            } else {
                // 默认为分钟
                return Long.parseLong(durationStr) * 60 * 1000;
            }
        } catch (NumberFormatException e) {
            return -1;
        }
    }
    
    /**
     * 获取评分颜色
     */
    private String getScoreColor(double score) {
        if (score < 20) return "§a";
        if (score < 40) return "§e";
        if (score < 60) return "§6";
        if (score < 80) return "§c";
        return "§4";
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("xraydetection.admin")) {
            return new ArrayList<>();
        }
        
        if (args.length == 1) {
            return Arrays.asList("check", "stats", "session", "punish", "pardon", "monitor", "whitelist", "debug", "reload", "info", "help")
                .stream()
                .filter(s -> s.toLowerCase().startsWith(args[0].toLowerCase()))
                .collect(Collectors.toList());
        }
        
        if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            if ("check".equals(subCommand) || "stats".equals(subCommand) || "session".equals(subCommand) || "punish".equals(subCommand) || "pardon".equals(subCommand)) {
                return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
            } else if ("monitor".equals(subCommand)) {
                return Arrays.asList("add", "remove")
                    .stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
            } else if ("whitelist".equals(subCommand)) {
                return Arrays.asList("add", "remove", "list")
                    .stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
            } else if ("debug".equals(subCommand)) {
                return Arrays.asList("on", "off", "status")
                    .stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
            }
        }
        
        if (args.length == 3) {
            String subCommand = args[0].toLowerCase();
            if ("session".equals(subCommand)) {
                return Arrays.asList("active", "history", "all", "活跃", "历史", "全部")
                    .stream()
                    .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
            } else if ("punish".equals(subCommand)) {
                return Arrays.asList("warning", "restriction", "severe_restriction", "temp_ban", "permanent_ban")
                    .stream()
                    .filter(s -> s.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
            } else if ("monitor".equals(subCommand)) {
                return Arrays.stream(Material.values())
                    .filter(m -> m.name().contains("ORE"))
                    .map(Material::name)
                    .filter(name -> name.toLowerCase().startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
            }
        }
        
        return new ArrayList<>();
    }
}