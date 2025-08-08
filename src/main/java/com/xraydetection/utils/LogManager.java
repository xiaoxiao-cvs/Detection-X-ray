package com.xraydetection.utils;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.detection.DetectionResult;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 日志管理器
 * 负责记录检测事件、系统状态和调试信息
 */
public class LogManager {
    
    private final XRayDetectionPlugin plugin;
    private final Logger logger;
    private final SimpleDateFormat dateFormat;
    private final File logDir;
    private final File detectionLogFile;
    private final File systemLogFile;
    private final ConcurrentLinkedQueue<String> logQueue;
    private final boolean enableFileLogging;
    private boolean enableDebugMode;
    private String debugPlayer; // 当前调试的玩家名称
    
    public LogManager(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        this.logQueue = new ConcurrentLinkedQueue<>();
        
        // 从配置读取设置
        this.enableFileLogging = plugin.getConfigManager().getBoolean("logging.enable_file_logging", true);
        this.enableDebugMode = plugin.getConfigManager().getBoolean("logging.debug_mode", false);
        this.debugPlayer = null;
        
        // 创建日志目录
        this.logDir = new File(plugin.getDataFolder(), "logs");
        if (!logDir.exists()) {
            logDir.mkdirs();
        }
        
        // 创建日志文件
        this.detectionLogFile = new File(logDir, "detection.log");
        this.systemLogFile = new File(logDir, "system.log");
        
        // 启动异步日志写入任务
        if (enableFileLogging) {
            startLogWriterTask();
        }
        
        logInfo("日志管理器已初始化");
    }
    
    /**
     * 记录检测事件
     */
    public void logDetection(Player player, DetectionResult result) {
        String message = String.format("[检测] 玩家: %s, 风险评分: %.2f, 等级: %s, 原因: %s",
            player.getName(), result.getRiskScore(), result.getRiskLevel(), result.getReason());
        
        // 控制台日志
        if (result.getRiskScore() >= 60) {
            logger.warning(message);
        } else if (result.getRiskScore() >= 40) {
            logger.info(message);
        } else if (enableDebugMode) {
            logger.info("[DEBUG] " + message);
        }
        
        // 文件日志
        if (enableFileLogging) {
            String logEntry = String.format("[%s] %s", dateFormat.format(new Date()), message);
            logQueue.offer("DETECTION:" + logEntry);
        }
    }
    
    /**
     * 记录处罚事件
     */
    public void logPunishment(String playerName, String punishmentType, String reason, String admin) {
        String message = String.format("[处罚] 玩家: %s, 类型: %s, 原因: %s, 管理员: %s",
            playerName, punishmentType, reason, admin);
        
        logger.warning(message);
        
        if (enableFileLogging) {
            String logEntry = String.format("[%s] %s", dateFormat.format(new Date()), message);
            logQueue.offer("DETECTION:" + logEntry);
        }
    }
    
    /**
     * 记录系统信息
     */
    public void logInfo(String message) {
        logger.info(message);
        
        if (enableFileLogging) {
            String logEntry = String.format("[%s] [INFO] %s", dateFormat.format(new Date()), message);
            logQueue.offer("SYSTEM:" + logEntry);
        }
    }
    
    /**
     * 记录警告信息
     */
    public void logWarning(String message) {
        logger.warning(message);
        
        if (enableFileLogging) {
            String logEntry = String.format("[%s] [WARNING] %s", dateFormat.format(new Date()), message);
            logQueue.offer("SYSTEM:" + logEntry);
        }
    }
    
    /**
     * 记录错误信息
     */
    public void logError(String message, Throwable throwable) {
        logger.log(Level.SEVERE, message, throwable);
        
        if (enableFileLogging) {
            String logEntry = String.format("[%s] [ERROR] %s", dateFormat.format(new Date()), message);
            if (throwable != null) {
                logEntry += " - " + throwable.getMessage();
            }
            logQueue.offer("SYSTEM:" + logEntry);
        }
    }
    
    /**
     * 记录调试信息
     */
    public void logDebug(String message) {
        if (enableDebugMode) {
            logger.info("[DEBUG] " + message);
            
            if (enableFileLogging) {
                String logEntry = String.format("[%s] [DEBUG] %s", dateFormat.format(new Date()), message);
                logQueue.offer("SYSTEM:" + logEntry);
            }
        }
    }
    
    /**
     * 记录数据库操作
     */
    public void logDatabase(String operation, boolean success, String details) {
        String message = String.format("[数据库] 操作: %s, 状态: %s, 详情: %s",
            operation, success ? "成功" : "失败", details);
        
        if (success) {
            logDebug(message);
        } else {
            logWarning(message);
        }
    }
    
    /**
     * 记录性能统计
     */
    public void logPerformance(String operation, long executionTime) {
        if (enableDebugMode) {
            String message = String.format("[性能] 操作: %s, 耗时: %dms", operation, executionTime);
            logDebug(message);
        }
    }
    
    /**
     * 记录配置变更
     */
    public void logConfigChange(String key, Object oldValue, Object newValue, String admin) {
        String message = String.format("[配置] 键: %s, 旧值: %s, 新值: %s, 操作者: %s",
            key, oldValue, newValue, admin);
        logInfo(message);
    }
    
    /**
     * 设置调试模式
     */
    public void setDebugMode(boolean enabled) {
        this.enableDebugMode = enabled;
        logInfo("调试模式已" + (enabled ? "开启" : "关闭"));
    }
    
    /**
     * 获取调试模式状态
     */
    public boolean isDebugMode() {
        return enableDebugMode;
    }
    
    /**
     * 设置调试玩家
     */
    public void setDebugPlayer(String playerName) {
        this.debugPlayer = playerName;
        if (playerName != null) {
            logInfo("开始调试玩家: " + playerName);
        } else {
            logInfo("停止调试玩家");
        }
    }
    
    /**
     * 获取当前调试的玩家
     */
    public String getDebugPlayer() {
        return debugPlayer;
    }
    
    /**
     * 记录调试信息（增强版，支持玩家公屏输出）
     */
    public void logDebug(String message, String playerName) {
        if (enableDebugMode) {
            String formattedMessage = String.format("[%s] [调试] %s", dateFormat.format(new Date()), message);
            logger.info(formattedMessage);
            
            // 如果指定了调试玩家且该玩家在线，发送到玩家公屏
            if (debugPlayer != null && debugPlayer.equals(playerName)) {
                Player player = plugin.getServer().getPlayer(playerName);
                if (player != null && player.isOnline()) {
                    player.sendMessage("§e[X-Ray调试] §f" + message);
                }
            }
            
            if (enableFileLogging) {
                logQueue.offer(formattedMessage);
            }
        }
    }
    
    /**
     * 启动异步日志写入任务
     */
    private void startLogWriterTask() {
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            try {
                writeQueuedLogs();
            } catch (Exception e) {
                logger.severe("写入日志文件时发生错误: " + e.getMessage());
            }
        }, 20L, 100L); // 每5秒执行一次
    }
    
    /**
     * 写入队列中的日志
     */
    private void writeQueuedLogs() {
        if (logQueue.isEmpty()) {
            return;
        }
        
        try (FileWriter detectionWriter = new FileWriter(detectionLogFile, true);
             FileWriter systemWriter = new FileWriter(systemLogFile, true)) {
            
            String logEntry;
            while ((logEntry = logQueue.poll()) != null) {
                if (logEntry.startsWith("DETECTION:")) {
                    detectionWriter.write(logEntry.substring(10) + "\n");
                } else if (logEntry.startsWith("SYSTEM:")) {
                    systemWriter.write(logEntry.substring(7) + "\n");
                }
            }
            
            detectionWriter.flush();
            systemWriter.flush();
            
        } catch (IOException e) {
            logger.severe("写入日志文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 清理旧日志文件
     */
    public void cleanupOldLogs() {
        if (!enableFileLogging) {
            return;
        }
        
        int maxLogDays = plugin.getConfigManager().getInt("logging.max_log_days", 30);
        long cutoffTime = System.currentTimeMillis() - (maxLogDays * 24 * 60 * 60 * 1000L);
        
        File[] logFiles = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        if (logFiles != null) {
            for (File logFile : logFiles) {
                if (logFile.lastModified() < cutoffTime) {
                    if (logFile.delete()) {
                        logInfo("已删除过期日志文件: " + logFile.getName());
                    }
                }
            }
        }
    }
    
    /**
     * 获取日志统计信息
     */
    public LogStatistics getLogStatistics() {
        return new LogStatistics(
            detectionLogFile.exists() ? detectionLogFile.length() : 0,
            systemLogFile.exists() ? systemLogFile.length() : 0,
            logQueue.size(),
            enableFileLogging,
            enableDebugMode
        );
    }
    
    /**
     * 关闭日志管理器
     */
    public void shutdown() {
        logInfo("正在关闭日志管理器...");
        
        // 写入剩余的日志
        if (enableFileLogging) {
            writeQueuedLogs();
        }
        
        logInfo("日志管理器已关闭");
    }
    
    /**
     * 日志统计信息类
     */
    public static class LogStatistics {
        private final long detectionLogSize;
        private final long systemLogSize;
        private final int queueSize;
        private final boolean fileLoggingEnabled;
        private final boolean debugModeEnabled;
        
        public LogStatistics(long detectionLogSize, long systemLogSize, int queueSize,
                           boolean fileLoggingEnabled, boolean debugModeEnabled) {
            this.detectionLogSize = detectionLogSize;
            this.systemLogSize = systemLogSize;
            this.queueSize = queueSize;
            this.fileLoggingEnabled = fileLoggingEnabled;
            this.debugModeEnabled = debugModeEnabled;
        }
        
        public long getDetectionLogSize() { return detectionLogSize; }
        public long getSystemLogSize() { return systemLogSize; }
        public int getQueueSize() { return queueSize; }
        public boolean isFileLoggingEnabled() { return fileLoggingEnabled; }
        public boolean isDebugModeEnabled() { return debugModeEnabled; }
        
        public String getFormattedDetectionLogSize() {
            return formatFileSize(detectionLogSize);
        }
        
        public String getFormattedSystemLogSize() {
            return formatFileSize(systemLogSize);
        }
        
        private String formatFileSize(long size) {
            if (size < 1024) return size + " B";
            if (size < 1024 * 1024) return String.format("%.1f KB", size / 1024.0);
            if (size < 1024 * 1024 * 1024) return String.format("%.1f MB", size / (1024.0 * 1024.0));
            return String.format("%.1f GB", size / (1024.0 * 1024.0 * 1024.0));
        }
    }
}