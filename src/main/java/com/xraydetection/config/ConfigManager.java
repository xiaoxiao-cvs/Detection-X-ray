package com.xraydetection.config;

import com.xraydetection.XRayDetectionPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 配置管理器
 * 负责加载、保存和管理插件配置
 */
public class ConfigManager {
    
    private final XRayDetectionPlugin plugin;
    private FileConfiguration config;
    private File configFile;
    
    // 配置项缓存
    private DetectionConfig detectionConfig;
    private PunishmentConfig punishmentConfig;
    private DatabaseConfig databaseConfig;
    
    public ConfigManager(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "config.yml");
    }
    
    /**
     * 加载配置文件
     */
    public void loadConfig() {
        // 创建数据文件夹
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        
        // 如果配置文件不存在，创建默认配置
        if (!configFile.exists()) {
            plugin.saveDefaultConfig();
        }
        
        // 加载配置
        config = YamlConfiguration.loadConfiguration(configFile);
        
        // 检查配置版本并更新
        checkConfigVersion();
        
        // 加载各个配置部分
        loadDetectionConfig();
        loadPunishmentConfig();
        loadDatabaseConfig();
        
        plugin.getLogger().info("配置文件加载完成");
    }
    
    /**
     * 保存配置文件
     */
    public void saveConfig() {
        try {
            config.save(configFile);
            plugin.getLogger().info("配置文件保存成功");
        } catch (IOException e) {
            plugin.getLogger().severe("保存配置文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 重新加载配置
     */
    public void reloadConfig() {
        config = YamlConfiguration.loadConfiguration(configFile);
        loadDetectionConfig();
        loadPunishmentConfig();
        loadDatabaseConfig();
        plugin.getLogger().info("配置文件重新加载完成");
    }
    
    /**
     * 检查配置版本
     */
    private void checkConfigVersion() {
        String currentVersion = plugin.getDescription().getVersion();
        String configVersion = config.getString("config-version", "1.0.0");
        
        if (!currentVersion.equals(configVersion)) {
            plugin.getLogger().warning("配置文件版本不匹配，当前: " + configVersion + ", 需要: " + currentVersion);
            plugin.getLogger().warning("建议备份配置后删除config.yml重新生成");
        }
    }
    
    /**
     * 加载检测配置
     */
    private void loadDetectionConfig() {
        detectionConfig = new DetectionConfig();
        
        // 基础检测设置
        detectionConfig.enabled = config.getBoolean("detection.enabled", true);
        detectionConfig.minEventsForAnalysis = config.getInt("detection.min-events-for-analysis", 20);
        detectionConfig.analysisInterval = config.getInt("detection.analysis-interval", 30);
        
        // 检测阈值
        detectionConfig.pathAnomalyThreshold = config.getDouble("detection.thresholds.path-anomaly", 0.7);
        detectionConfig.efficiencyAnomalyThreshold = config.getDouble("detection.thresholds.efficiency-anomaly", 0.6);
        detectionConfig.timeAnomalyThreshold = config.getDouble("detection.thresholds.time-anomaly", 0.5);
        detectionConfig.overallRiskThreshold = config.getDouble("detection.thresholds.overall-risk", 0.65);
        
        // 监控的矿物类型
        List<String> oreNames = config.getStringList("detection.monitored-ores");
        if (oreNames.isEmpty()) {
            // 默认监控的矿物
            oreNames = Arrays.asList(
                "DIAMOND_ORE", "DEEPSLATE_DIAMOND_ORE",
                "EMERALD_ORE", "DEEPSLATE_EMERALD_ORE",
                "GOLD_ORE", "DEEPSLATE_GOLD_ORE",
                "IRON_ORE", "DEEPSLATE_IRON_ORE",
                "ANCIENT_DEBRIS", "NETHER_QUARTZ_ORE"
            );
        }
        
        detectionConfig.monitoredOres = new HashSet<>();
        for (String oreName : oreNames) {
            try {
                Material ore = Material.valueOf(oreName.toUpperCase());
                detectionConfig.monitoredOres.add(ore);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("未知的矿物类型: " + oreName);
            }
        }
        
        // 权重配置
        detectionConfig.pathWeight = config.getDouble("detection.weights.path", 0.4);
        detectionConfig.efficiencyWeight = config.getDouble("detection.weights.efficiency", 0.4);
        detectionConfig.timeWeight = config.getDouble("detection.weights.time", 0.2);
    }
    
    /**
     * 加载处罚配置
     */
    private void loadPunishmentConfig() {
        punishmentConfig = new PunishmentConfig();
        
        // 处罚等级阈值
        punishmentConfig.warningThreshold = config.getDouble("punishment.thresholds.warning", 0.5);
        punishmentConfig.restrictionThreshold = config.getDouble("punishment.thresholds.restriction", 0.7);
        punishmentConfig.severeRestrictionThreshold = config.getDouble("punishment.thresholds.severe-restriction", 0.85);
        punishmentConfig.banThreshold = config.getDouble("punishment.thresholds.ban", 0.95);
        
        // 处罚持续时间（秒）
        punishmentConfig.restrictionDuration = config.getInt("punishment.durations.restriction", 1800); // 30分钟
        punishmentConfig.severeRestrictionDuration = config.getInt("punishment.durations.severe-restriction", 3600); // 1小时
        punishmentConfig.tempBanDuration = config.getInt("punishment.durations.temp-ban", 86400); // 24小时
        
        // 处罚消息
        punishmentConfig.warningMessage = config.getString("punishment.messages.warning", 
            "&e[X-Ray检测] &c警告: 检测到异常挖矿行为，请注意您的挖矿方式！");
        punishmentConfig.restrictionMessage = config.getString("punishment.messages.restriction", 
            "&e[X-Ray检测] &c您的挖矿速度已被限制，原因: 疑似使用矿透");
        punishmentConfig.banMessage = config.getString("punishment.messages.ban", 
            "&e[X-Ray检测] &c您已被临时封禁，原因: 使用矿透作弊");
        
        // 管理员通知
        punishmentConfig.notifyAdmins = config.getBoolean("punishment.notify-admins", true);
        punishmentConfig.adminNotificationThreshold = config.getDouble("punishment.admin-notification-threshold", 0.7);
    }
    
    /**
     * 加载数据库配置
     */
    private void loadDatabaseConfig() {
        databaseConfig = new DatabaseConfig();
        
        databaseConfig.type = config.getString("database.type", "H2").toUpperCase();
        databaseConfig.host = config.getString("database.host", "localhost");
        databaseConfig.port = config.getInt("database.port", 3306);
        databaseConfig.database = config.getString("database.database", "xraydetection");
        databaseConfig.username = config.getString("database.username", "root");
        databaseConfig.password = config.getString("database.password", "");
        
        // 数据保留时间（天）
        databaseConfig.dataRetentionDays = config.getInt("database.data-retention-days", 7);
        
        // 连接池设置
        databaseConfig.maxConnections = config.getInt("database.max-connections", 10);
        databaseConfig.connectionTimeout = config.getInt("database.connection-timeout", 30000);
    }
    
    // Getter 方法
    public FileConfiguration getConfig() {
        return config;
    }
    
    public DetectionConfig getDetectionConfig() {
        return detectionConfig;
    }
    
    public PunishmentConfig getPunishmentConfig() {
        return punishmentConfig;
    }
    
    public DatabaseConfig getDatabaseConfig() {
        return databaseConfig;
    }
    
    public String getString(String path, String defaultValue) {
        return config.getString(path, defaultValue);
    }
    
    public String getString(String path) {
        return config.getString(path);
    }
    
    public boolean getBoolean(String path, boolean defaultValue) {
        return config.getBoolean(path, defaultValue);
    }
    
    public boolean getBoolean(String path) {
        return config.getBoolean(path);
    }
    
    public int getInt(String path, int defaultValue) {
        return config.getInt(path, defaultValue);
    }
    
    public int getInt(String path) {
        return config.getInt(path);
    }
    
    public double getDouble(String path, double defaultValue) {
        return config.getDouble(path, defaultValue);
    }
    
    public double getDouble(String path) {
        return config.getDouble(path);
    }
    
    public long getLong(String path, int defaultValue) {
        return config.getLong(path, defaultValue);
    }
    
    public long getLong(String path) {
        return config.getLong(path);
    }
    
    public List<String> getStringList(String path) {
        return config.getStringList(path);
    }
    
    /**
     * 检测配置类
     */
    public static class DetectionConfig {
        public boolean enabled;
        public int minEventsForAnalysis;
        public int analysisInterval;
        
        public double pathAnomalyThreshold;
        public double efficiencyAnomalyThreshold;
        public double timeAnomalyThreshold;
        public double overallRiskThreshold;
        
        public Set<Material> monitoredOres;
        
        public double pathWeight;
        public double efficiencyWeight;
        public double timeWeight;
    }
    
    /**
     * 处罚配置类
     */
    public static class PunishmentConfig {
        public double warningThreshold;
        public double restrictionThreshold;
        public double severeRestrictionThreshold;
        public double banThreshold;
        
        public int restrictionDuration;
        public int severeRestrictionDuration;
        public int tempBanDuration;
        
        public String warningMessage;
        public String restrictionMessage;
        public String banMessage;
        
        public boolean notifyAdmins;
        public double adminNotificationThreshold;
    }
    
    /**
     * 数据库配置类
     */
    public static class DatabaseConfig {
        public String type;
        public String host;
        public int port;
        public String database;
        public String username;
        public String password;
        
        public int dataRetentionDays;
        public int maxConnections;
        public int connectionTimeout;
    }
}