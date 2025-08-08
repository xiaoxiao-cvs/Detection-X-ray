package com.xraydetection.data;

import com.xraydetection.XRayDetectionPlugin;
import com.xraydetection.data.models.MiningEvent;
import com.xraydetection.data.models.PlayerMiningStats;
import com.xraydetection.data.models.PunishmentRecord;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * 数据管理器
 * 负责数据的存储、检索和缓存管理
 */
public class DataManager {
    
    private final XRayDetectionPlugin plugin;
    private Connection connection;
    private final String databasePath;
    
    // 内存缓存
    private final Map<UUID, PlayerMiningStats> playerStatsCache;
    private final Map<UUID, List<MiningEvent>> recentEventsCache;
    private final Map<UUID, List<PunishmentRecord>> punishmentCache;
    
    // 缓存配置
    private final int maxCacheSize;
    private final long cacheExpireTime;
    
    public DataManager(XRayDetectionPlugin plugin) {
        this.plugin = plugin;
        this.databasePath = plugin.getDataFolder().getAbsolutePath() + "/xray_detection.db";
        this.playerStatsCache = new ConcurrentHashMap<>();
        this.recentEventsCache = new ConcurrentHashMap<>();
        this.punishmentCache = new ConcurrentHashMap<>();
        
        // 从配置文件读取缓存设置
        this.maxCacheSize = plugin.getConfigManager().getInt("performance.cache.max_size", 1000);
        this.cacheExpireTime = plugin.getConfigManager().getLong("performance.cache.expire_time", 300000); // 5分钟
        
        initializeDatabase();
        startCacheCleanupTask();
    }
    
    /**
     * 检查并确保数据库连接有效
     */
    private void ensureDatabaseConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            plugin.getLogger().warning("数据库连接无效，尝试重新连接...");
            initializeDatabase();
            if (connection == null) {
                throw new SQLException("无法建立数据库连接");
            }
        }
    }
    
    /**
     * 初始化数据库
     */
    private void initializeDatabase() {
        try {
            // 显式加载H2数据库驱动
            Class.forName("org.h2.Driver");
            
            // 创建数据文件夹
            plugin.getDataFolder().mkdirs();
            
            // 连接到H2数据库
            String url = "jdbc:h2:" + databasePath + ";AUTO_SERVER=TRUE;DB_CLOSE_DELAY=-1";
            connection = DriverManager.getConnection(url, "sa", "");
            
            // 创建表结构
            createTables();
            
            plugin.getLogger().info("数据库初始化完成: " + databasePath);
            
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "数据库初始化失败", e);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().log(Level.SEVERE, "H2数据库驱动加载失败", e);
        }
    }
    
    /**
     * 创建数据库表
     */
    private void createTables() throws SQLException {
        // 挖矿事件表
        String createMiningEventsTable = """
            CREATE TABLE IF NOT EXISTS mining_events (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                player_id VARCHAR(36) NOT NULL,
                player_name VARCHAR(16) NOT NULL,
                block_type VARCHAR(32) NOT NULL,
                block_x INT NOT NULL,
                block_y INT NOT NULL,
                block_z INT NOT NULL,
                player_x DOUBLE NOT NULL,
                player_y DOUBLE NOT NULL,
                player_z DOUBLE NOT NULL,
                player_yaw FLOAT NOT NULL,
                player_pitch FLOAT NOT NULL,
                tool_type VARCHAR(32),
                light_level INT NOT NULL,
                has_night_vision BOOLEAN NOT NULL,
                world_name VARCHAR(64) NOT NULL,
                timestamp BIGINT NOT NULL
            )
        """;
        
        // 玩家统计表
        String createPlayerStatsTable = """
            CREATE TABLE IF NOT EXISTS player_stats (
                player_id VARCHAR(36) PRIMARY KEY,
                player_name VARCHAR(16) NOT NULL,
                first_mining_time BIGINT NOT NULL,
                last_mining_time BIGINT NOT NULL,
                total_blocks_broken INT DEFAULT 0,
                total_ores_found INT DEFAULT 0,
                total_mining_time BIGINT DEFAULT 0,
                current_risk_score DOUBLE DEFAULT 0.0,
                max_risk_score DOUBLE DEFAULT 0.0,
                warning_count INT DEFAULT 0,
                restriction_count INT DEFAULT 0,
                ban_count INT DEFAULT 0,
                average_ore_ratio DOUBLE DEFAULT 0.0,
                average_mining_interval BIGINT DEFAULT 0,
                last_updated BIGINT NOT NULL
            )
        """;
        
        // 矿物统计表
        String createOreStatsTable = """
            CREATE TABLE IF NOT EXISTS ore_stats (
                player_id VARCHAR(36) NOT NULL,
                ore_type VARCHAR(32) NOT NULL,
                count INT DEFAULT 0,
                first_found BIGINT NOT NULL,
                last_found BIGINT NOT NULL,
                PRIMARY KEY (player_id, ore_type),
                FOREIGN KEY (player_id) REFERENCES player_stats(player_id) ON DELETE CASCADE
            )
        """;
        
        // 深度统计表
        String createDepthStatsTable = """
            CREATE TABLE IF NOT EXISTS depth_stats (
                player_id VARCHAR(36) NOT NULL,
                depth INT NOT NULL,
                count INT DEFAULT 0,
                PRIMARY KEY (player_id, depth),
                FOREIGN KEY (player_id) REFERENCES player_stats(player_id) ON DELETE CASCADE
            )
        """;
        
        // 风险评分历史表
        String createRiskHistoryTable = """
            CREATE TABLE IF NOT EXISTS risk_history (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                player_id VARCHAR(36) NOT NULL,
                score DOUBLE NOT NULL,
                reason TEXT,
                timestamp BIGINT NOT NULL
            )
        """;
        
        // 处罚记录表
        String createPunishmentTable = """
            CREATE TABLE IF NOT EXISTS punishments (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                player_id VARCHAR(36) NOT NULL,
                player_name VARCHAR(16) NOT NULL,
                punishment_type VARCHAR(32) NOT NULL,
                reason TEXT NOT NULL,
                timestamp BIGINT NOT NULL,
                duration BIGINT NOT NULL,
                expire_time BIGINT NOT NULL,
                admin_name VARCHAR(16) NOT NULL,
                risk_score DOUBLE NOT NULL,
                active BOOLEAN DEFAULT TRUE
            )
        """;
        
        // 执行创建表语句
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createMiningEventsTable);
            stmt.execute(createPlayerStatsTable);
            stmt.execute(createOreStatsTable);
            stmt.execute(createDepthStatsTable);
            stmt.execute(createRiskHistoryTable);
            stmt.execute(createPunishmentTable);
            
            // 创建索引
            createIndexes(stmt);
        }
    }
    
    /**
     * 创建数据库索引
     */
    private void createIndexes(Statement stmt) throws SQLException {
        // mining_events表的索引
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_player_time ON mining_events (player_id, timestamp)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
        
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_block_type ON mining_events (block_type)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
        
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_timestamp ON mining_events (timestamp)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
        
        // risk_history表的索引
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_risk_player_time ON risk_history (player_id, timestamp)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
        
        // punishments表的索引
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_player_active ON punishments (player_id, active)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
        
        try {
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_expire_time ON punishments (expire_time)");
        } catch (SQLException e) {
            // 索引可能已存在，忽略错误
        }
    }
    
    /**
     * 保存挖矿事件
     */
    public void saveMiningEvent(MiningEvent event) {
        // 异步保存到数据库
        new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    saveMiningEventToDatabase(event);
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "保存挖矿事件失败", e);
                }
            }
        }.runTaskAsynchronously(plugin);
        
        // 更新缓存
        updatePlayerStatsCache(event);
        updateRecentEventsCache(event);
    }
    
    /**
     * 保存挖矿事件到数据库
     */
    private void saveMiningEventToDatabase(MiningEvent event) throws SQLException {
        // 确保数据库连接有效
        ensureDatabaseConnection();
        
        String sql = """
            INSERT INTO mining_events 
            (player_id, player_name, block_type, block_x, block_y, block_z, 
             player_x, player_y, player_z, player_yaw, player_pitch, 
             tool_type, light_level, has_night_vision, world_name, timestamp)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, event.getPlayerId().toString());
            stmt.setString(2, plugin.getServer().getPlayer(event.getPlayerId()) != null ? 
                plugin.getServer().getPlayer(event.getPlayerId()).getName() : "Unknown");
            stmt.setString(3, event.getBlockType().name());
            stmt.setInt(4, event.getBlockLocation().getBlockX());
            stmt.setInt(5, event.getBlockLocation().getBlockY());
            stmt.setInt(6, event.getBlockLocation().getBlockZ());
            stmt.setDouble(7, event.getPlayerLocation().getX());
            stmt.setDouble(8, event.getPlayerLocation().getY());
            stmt.setDouble(9, event.getPlayerLocation().getZ());
            stmt.setFloat(10, event.getPlayerYaw());
            stmt.setFloat(11, event.getPlayerPitch());
            stmt.setString(12, event.getTool() != null ? event.getTool().getType().name() : null);
            stmt.setInt(13, event.getLightLevel());
            stmt.setBoolean(14, event.hasNightVision());
            stmt.setString(15, event.getWorldName());
            stmt.setLong(16, event.getTimestamp());
            
            stmt.executeUpdate();
        }
    }
    
    /**
     * 更新玩家统计缓存
     */
    private void updatePlayerStatsCache(MiningEvent event) {
        UUID playerId = event.getPlayerId();
        PlayerMiningStats stats = playerStatsCache.computeIfAbsent(playerId, 
            k -> loadPlayerStats(playerId));
        
        if (stats == null) {
            String playerName = plugin.getServer().getPlayer(playerId) != null ? 
                    plugin.getServer().getPlayer(playerId).getName() : "Unknown";
                stats = new PlayerMiningStats(playerId, playerName);
            playerStatsCache.put(playerId, stats);
        }
        
        stats.addMiningEvent(event);
    }
    
    /**
     * 更新最近事件缓存
     */
    private void updateRecentEventsCache(MiningEvent event) {
        UUID playerId = event.getPlayerId();
        List<MiningEvent> events = recentEventsCache.computeIfAbsent(playerId, 
            k -> new ArrayList<>());
        
        events.add(event);
        
        // 保持最近100个事件
        if (events.size() > 100) {
            events.remove(0);
        }
    }
    
    /**
     * 获取玩家统计数据
     */
    public PlayerMiningStats getPlayerStats(UUID playerId) {
        PlayerMiningStats stats = playerStatsCache.get(playerId);
        if (stats == null) {
            stats = loadPlayerStats(playerId);
            if (stats != null) {
                playerStatsCache.put(playerId, stats);
            }
        }
        return stats;
    }
    
    /**
     * 从数据库加载玩家统计数据
     */
    private PlayerMiningStats loadPlayerStats(UUID playerId) {
        try {
            String sql = "SELECT * FROM player_stats WHERE player_id = ?";
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setString(1, playerId.toString());
                ResultSet rs = stmt.executeQuery();
                
                if (rs.next()) {
                    PlayerMiningStats stats = new PlayerMiningStats(
                        playerId, rs.getString("player_name"));
                    
                    // 加载基础统计数据
                    // 这里需要从数据库重建统计对象
                    // 由于PlayerMiningStats的复杂性，这里简化处理
                    
                    return stats;
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "加载玩家统计失败: " + playerId, e);
        }
        return null;
    }
    
    /**
     * 保存处罚记录
     */
    public void savePunishment(PunishmentRecord punishment) {
        new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    savePunishmentToDatabase(punishment);
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "保存处罚记录失败", e);
                }
            }
        }.runTaskAsynchronously(plugin);
        
        // 更新缓存
        UUID playerId = punishment.getPlayerId();
        List<PunishmentRecord> punishments = punishmentCache.computeIfAbsent(playerId, 
            k -> new ArrayList<>());
        punishments.add(punishment);
    }
    
    /**
     * 保存处罚记录到数据库
     */
    private void savePunishmentToDatabase(PunishmentRecord punishment) throws SQLException {
        // 确保数据库连接有效
        ensureDatabaseConnection();
        
        String sql = """
            INSERT INTO punishments 
            (player_id, player_name, punishment_type, reason, timestamp, 
             duration, expire_time, admin_name, risk_score, active)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, punishment.getPlayerId().toString());
            stmt.setString(2, punishment.getPlayerName());
            stmt.setString(3, punishment.getType().name());
            stmt.setString(4, punishment.getReason());
            stmt.setLong(5, punishment.getTimestamp());
            stmt.setLong(6, punishment.getDuration());
            stmt.setLong(7, punishment.getExpireTime());
            stmt.setString(8, punishment.getAdminName());
            stmt.setDouble(9, punishment.getRiskScore());
            stmt.setBoolean(10, punishment.isActive());
            
            stmt.executeUpdate();
        }
    }
    
    /**
     * 获取玩家最近的挖矿事件
     */
    public List<MiningEvent> getRecentMiningEvents(UUID playerId, int limit) {
        List<MiningEvent> cached = recentEventsCache.get(playerId);
        if (cached != null && cached.size() >= limit) {
            return new ArrayList<>(cached.subList(Math.max(0, cached.size() - limit), cached.size()));
        }
        
        // 从数据库加载
        return loadRecentEventsFromDatabase(playerId, limit);
    }
    
    /**
     * 从数据库加载最近事件
     */
    private List<MiningEvent> loadRecentEventsFromDatabase(UUID playerId, int limit) {
        List<MiningEvent> events = new ArrayList<>();
        
        try {
            String sql = """
                SELECT * FROM mining_events 
                WHERE player_id = ? 
                ORDER BY timestamp DESC 
                LIMIT ?
            """;
            
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setString(1, playerId.toString());
                stmt.setInt(2, limit);
                ResultSet rs = stmt.executeQuery();
                
                while (rs.next()) {
                    // 重建Location对象
                    World world = plugin.getServer().getWorld(rs.getString("world_name"));
                    Location blockLocation = new Location(world, rs.getInt("block_x"), rs.getInt("block_y"), rs.getInt("block_z"));
                    Location playerLocation = new Location(world, rs.getDouble("player_x"), rs.getDouble("player_y"), rs.getDouble("player_z"), rs.getFloat("player_yaw"), rs.getFloat("player_pitch"));
                    
                    // 重建ItemStack对象
                    ItemStack tool = null;
                    String toolTypeStr = rs.getString("tool_type");
                    if (toolTypeStr != null && !toolTypeStr.isEmpty()) {
                        try {
                            Material toolMaterial = Material.valueOf(toolTypeStr);
                            tool = new ItemStack(toolMaterial);
                        } catch (IllegalArgumentException e) {
                            // 忽略无效的工具类型
                        }
                    }
                    
                    MiningEvent event = new MiningEvent(
                         UUID.fromString(rs.getString("player_id")),
                         blockLocation,
                         Material.valueOf(rs.getString("block_type")),
                         rs.getLong("timestamp"),
                         playerLocation,
                         rs.getFloat("player_yaw"),
                         rs.getFloat("player_pitch"),
                         tool,
                         rs.getInt("light_level"),
                         rs.getBoolean("has_night_vision")
                     );
                    events.add(event);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "加载最近挖矿事件失败: " + playerId, e);
        }
        
        return events;
    }
    
    /**
     * 启动缓存清理任务
     */
    private void startCacheCleanupTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupCache();
            }
        }.runTaskTimerAsynchronously(plugin, 6000L, 6000L); // 每5分钟清理一次
    }
    
    /**
     * 清理过期缓存
     */
    private void cleanupCache() {
        long currentTime = System.currentTimeMillis();
        
        // 如果缓存过大，清理最旧的数据
        if (playerStatsCache.size() > maxCacheSize) {
            // 简单的LRU清理策略
            int toRemove = playerStatsCache.size() - maxCacheSize;
            Iterator<UUID> iterator = playerStatsCache.keySet().iterator();
            for (int i = 0; i < toRemove && iterator.hasNext(); i++) {
                iterator.next();
                iterator.remove();
            }
        }
        
        plugin.getLogger().info("缓存清理完成，当前缓存大小: " + playerStatsCache.size());
    }
    
    /**
     * 关闭数据管理器
     */
    public void shutdown() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "关闭数据库连接失败", e);
        }
    }
    
    // Getter 方法
    public Map<UUID, PlayerMiningStats> getPlayerStatsCache() {
        return new HashMap<>(playerStatsCache);
    }
    
    public Connection getConnection() {
        return connection;
    }
}