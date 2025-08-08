package com.xraydetection;

import com.xraydetection.commands.XRayCommand;
import com.xraydetection.config.ConfigManager;
import com.xraydetection.data.DataManager;
import com.xraydetection.detection.DetectionEngine;
import com.xraydetection.listeners.MiningListener;
import com.xraydetection.managers.MiningSessionManager;
import com.xraydetection.punishment.PunishmentSystem;
import com.xraydetection.utils.LogManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * X-Ray检测插件主类
 * 负责插件的初始化、启动和关闭
 */
public class XRayDetectionPlugin extends JavaPlugin {
    
    private static XRayDetectionPlugin instance;
    
    // 核心组件
    private ConfigManager configManager;
    private DataManager dataManager;
    private DetectionEngine detectionEngine;
    private PunishmentSystem punishmentSystem;
    private LogManager logManager;
    private MiningSessionManager sessionManager;
    private XRayCommand commandHandler;
    private MiningListener miningListener;
    
    @Override
    public void onEnable() {
        instance = this;
        
        try {
            // 初始化配置管理器
            this.configManager = new ConfigManager(this);
            configManager.loadConfig();
            
            // 初始化日志管理器
            this.logManager = new LogManager(this);
            logManager.logInfo("正在启动 X-Ray 检测插件...");
            

            
            // 初始化数据管理器
            this.dataManager = new DataManager(this);
            
            // 初始化检测引擎
            this.detectionEngine = new DetectionEngine(this);
            
            // 初始化挖矿会话管理器
            this.sessionManager = new MiningSessionManager(this);
            
            // 初始化处罚系统
            this.punishmentSystem = new PunishmentSystem(this);
            
            // 初始化监听器
            this.miningListener = new MiningListener(this);
            
            // 初始化命令处理器
            this.commandHandler = new XRayCommand(this);
            
            // 注册事件监听器
            registerListeners();
            
            // 注册命令
            registerCommands();
            
            // 启动定时任务
            startScheduledTasks();
            
            logManager.logInfo("X-Ray 检测插件启动成功！");
            logManager.logInfo("版本: " + getDescription().getVersion());
            logManager.logInfo("作者: " + getDescription().getAuthors());
            
        } catch (Exception e) {
            getLogger().severe("插件启动失败: " + e.getMessage());
            if (logManager != null) {
                logManager.logError("插件启动失败", e);
            }
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
        }
    }
    
    @Override
    public void onDisable() {
        logManager.logInfo("正在关闭 X-Ray 检测插件...");
        
        try {
            // 关闭检测引擎
            if (detectionEngine != null) {
                detectionEngine.shutdown();
            }
            
            // 关闭挖矿会话管理器
            if (sessionManager != null) {
                sessionManager.shutdown();
            }
            
            // 关闭处罚系统
            if (punishmentSystem != null) {
                punishmentSystem.shutdown();
            }
            
            // 保存数据
            if (dataManager != null) {
                // DataManager会自动保存数据
                dataManager.shutdown();
            }
            
            // 关闭日志管理器
            if (logManager != null) {
                logManager.shutdown();
            }
            
            logManager.logInfo("X-Ray 检测插件已安全关闭！");
            
        } catch (Exception e) {
            getLogger().severe("插件关闭时出现错误: " + e.getMessage());
            if (logManager != null) {
                logManager.logError("插件关闭时出现错误", e);
            }
            e.printStackTrace();
        }
    }
    
    /**
     * 注册事件监听器
     */
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(miningListener, this);
        logManager.logInfo("事件监听器注册完成");
    }
    
    /**
     * 注册命令
     */
    private void registerCommands() {
        getCommand("x-ray").setExecutor(commandHandler);
        getCommand("x-ray").setTabCompleter(commandHandler);
        logManager.logInfo("命令注册完成");
    }
    
    /**
     * 启动定时任务
     */
    private void startScheduledTasks() {
        // 数据清理任务 - 每5分钟执行一次
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (dataManager != null) {
                // 清理旧数据的任务
            }
        }, 6000L, 6000L); // 5分钟 = 6000 ticks
        
        // 统计更新任务 - 每分钟执行一次
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (detectionEngine != null) {
                // 检测引擎的定期分析已在其内部处理
            }
        }, 1200L, 1200L); // 1分钟 = 1200 ticks
        
        // 日志清理任务 - 每天执行一次
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (logManager != null) {
                logManager.cleanupOldLogs();
            }
        }, 20L * 60 * 60 * 24, 20L * 60 * 60 * 24); // 24小时后开始，每24小时执行
        
        logManager.logInfo("定时任务启动完成");
    }
    
    // Getter 方法
    public static XRayDetectionPlugin getInstance() {
        return instance;
    }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public DataManager getDataManager() {
        return dataManager;
    }
    
    public DetectionEngine getDetectionEngine() {
        return detectionEngine;
    }
    
    public PunishmentSystem getPunishmentSystem() {
        return punishmentSystem;
    }
    

    
    public LogManager getLogManager() {
        return logManager;
    }
    
    public MiningSessionManager getSessionManager() {
        return sessionManager;
    }
    
    public MiningListener getMiningListener() {
        return miningListener;
    }
}