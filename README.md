# X-Ray Detection Plugin

一个高级的Minecraft服务器X-Ray检测插件，使用多种算法和机器学习技术来识别可疑的挖矿行为。

## 快速开始

### 安装说明

1. 下载插件jar文件
2. 将文件放入服务器的`plugins`文件夹
3. 重启服务器
4. 插件将自动生成配置文件

### 命令使用

#### 基础命令
```
/x-ray help - 显示帮助信息
/x-ray info - 显示插件信息
/x-ray reload - 重载配置文件
```

#### 检测命令
```
/x-ray check <玩家名> - 检查指定玩家
/x-ray stats <玩家名> - 查看玩家统计信息（包含裸露矿物和矿脉统计）
```

#### 处罚管理
```
/x-ray punish <玩家名> <类型> [原因] - 手动处罚玩家
/x-ray pardon <玩家名> - 撤销玩家处罚
```

#### 监控管理
```
/x-ray monitor add <矿物> - 添加监控矿物
/x-ray monitor remove <矿物> - 移除监控矿物
/x-ray monitor list - 查看监控矿物列表
```

#### 白名单管理
```
/x-ray whitelist add <玩家名> - 添加到白名单
/x-ray whitelist remove <玩家名> - 从白名单移除
/x-ray whitelist list - 查看白名单
```

## 功能特性

### 🔍 多维度检测算法
- **路径模式分析**: 检测直线挖矿、蜂窝式挖矿等可疑路径
- **挖矿效率分析**: 监控矿物发现率、挖矿速度和深度选择
- **行为模式分析**: 检测夜视药水使用、黑暗挖矿、工具使用异常
- **深度模式分析**: 识别特定深度的矿物集中挖掘
- **时间模式分析**: 检测瞬间定位贵重矿物的行为
- **裸露矿物检测**: 自动识别矿物是否暴露在空气中，降低误判率
- **矿脉检测**: 识别自然矿脉，避免正常挖矿被误判

### 📊 智能风险评分系统
- 动态阈值调整
- 基于玩家历史行为的个性化评分
- 多级风险等级（低、中、高、极高）
- 详细的分析报告生成
- 裸露矿物和矿脉智能评分调整

### ⚖️ 自动化处罚系统
- 渐进式处罚机制（警告 → 限制挖矿 → 临时封禁 → 永久封禁）
- 智能冷却时间管理
- 处罚记录追踪和管理
- 管理员通知系统

### 💾 高性能数据存储
- H2嵌入式数据库
- 异步数据处理
- 智能缓存系统
- 自动数据清理

### 🛠️ 管理工具
- 完整的命令系统
- 实时监控和统计
- 配置热重载
- 详细的日志系统
- 中文化界面支持

## 技术实现与算法详解

### 🧠 核心检测算法

#### 1. 路径模式分析算法
**算法原理**: 使用向量分析和统计学方法检测挖矿路径的规律性
- **直线性检测**: 计算连续挖矿点的方向向量一致性，使用余弦相似度算法
- **蜂窝式模式**: 检测规律性的分支挖矿模式，分析挖矿点的空间分布
- **路径偏差分析**: 计算实际路径与理论最短路径的偏差度

```java
// 直线性计算示例
double straightness = calculatePathStraightness(miningPath);
if (straightness > 0.8) {
    suspicionScore += 20.0; // 高度可疑
}
```

#### 2. 裸露矿物检测算法
**算法原理**: 六面体邻接检测算法，判断矿物块是否暴露在空气中
- **邻接面扫描**: 检查矿物块六个面的邻接方块类型
- **透明度判断**: 识别空气、水、岩浆等透明方块
- **暴露面计算**: 统计暴露在透明方块中的面数

```java
// 暴露面检测逻辑
int exposedFaces = 0;
for (BlockFace face : BlockFace.values()) {
    Block adjacent = block.getRelative(face);
    if (isTransparentBlock(adjacent.getType())) {
        exposedFaces++;
    }
}
boolean isExposed = exposedFaces > 0;
```

#### 3. 矿脉检测算法
**算法原理**: 空间聚类算法（基于DBSCAN思想）识别自然矿脉
- **空间分区**: 将3D空间划分为8×4×8的网格区域
- **矿物聚类**: 相同类型且相邻区域的矿物归为一个矿脉
- **密度分析**: 分析矿脉内矿物的密度分布

```java
// 矿脉聚类算法
Map<String, List<MiningEvent>> clusters = new HashMap<>();
for (MiningEvent ore : ores) {
    String clusterKey = ore.getBlockType().name() + "_" + 
        (ore.getX() / 8) + "_" + (ore.getY() / 4) + "_" + (ore.getZ() / 8);
    clusters.computeIfAbsent(clusterKey, k -> new ArrayList<>()).add(ore);
}
```

#### 4. 挖矿效率分析算法
**算法原理**: 统计学分析和异常检测算法
- **矿物发现率**: 计算单位时间内贵重矿物的发现数量
- **深度效率**: 分析在最优深度范围内的挖矿效率
- **工具使用模式**: 检测工具切换的合理性

#### 5. 时间模式分析算法
**算法原理**: 时间序列分析和异常点检测
- **瞬间定位检测**: 分析从开始挖矿到发现贵重矿物的时间间隔
- **挖矿节奏分析**: 检测挖矿速度的突然变化
- **停顿模式识别**: 识别在贵重矿物附近的异常停顿

### 🎯 智能评分系统

#### 动态阈值算法
**算法原理**: 基于历史数据的自适应阈值调整
- **基准分数计算**: 根据服务器整体挖矿数据计算基准线
- **个人历史权重**: 考虑玩家历史行为模式的权重调整
- **环境因素修正**: 根据服务器在线人数、时间等因素调整

#### 多维度评分融合
**算法原理**: 加权平均和模糊逻辑算法
```java
// 综合评分计算
double finalScore = 
    pathScore * 0.25 +           // 路径模式权重25%
    efficiencyScore * 0.30 +     // 效率分析权重30%
    timeScore * 0.20 +           // 时间模式权重20%
    depthScore * 0.15 +          // 深度模式权重15%
    behaviorScore * 0.10;        // 行为模式权重10%

// 裸露矿物和矿脉修正
if (exposedRatio > 0.6) {
    finalScore *= 0.7; // 降低30%可疑度
}
if (veinRatio > 0.5) {
    finalScore *= 0.8; // 降低20%可疑度
}
```

### 🔧 性能优化技术

#### 异步数据处理
- **事件队列**: 使用生产者-消费者模式处理挖矿事件
- **批量处理**: 批量写入数据库，减少I/O开销
- **线程池管理**: 智能线程池调度，避免阻塞主线程

#### 内存优化
- **LRU缓存**: 使用最近最少使用算法管理内存缓存
- **数据压缩**: 对历史数据进行压缩存储
- **垃圾回收优化**: 减少对象创建，复用数据结构

#### 数据库优化
- **索引策略**: 在关键字段上建立复合索引
- **分区存储**: 按时间分区存储历史数据
- **连接池**: 使用连接池管理数据库连接

### 📈 机器学习增强

#### 行为模式学习
- **正常行为建模**: 学习每个玩家的正常挖矿模式
- **异常检测**: 使用统计学方法检测偏离正常模式的行为
- **自适应调整**: 根据检测结果自动调整检测参数

#### 特征工程
- **时间特征**: 挖矿时间、持续时间、间隔时间等
- **空间特征**: 挖矿位置、移动距离、深度变化等
- **行为特征**: 工具使用、药水效果、光照条件等

## 权限节点

- `xray.admin` - 管理员权限（所有命令）
- `xray.check` - 检查玩家权限
- `xray.stats` - 查看统计权限
- `xray.punish` - 处罚权限
- `xray.monitor` - 监控管理权限
- `xray.whitelist` - 白名单管理权限
- `xray.bypass` - 绕过检测权限
- `xray.reload` - 重载配置权限

## 配置文件

插件会在`plugins/XRayDetection/`目录下生成以下文件：
- `config.yml` - 主配置文件
- `database.db` - H2数据库文件
- `logs/` - 日志文件夹

### 主要配置选项

```yaml
# 检测设置
detection:
  enabled: true
  path_straightness_threshold: 0.8
  ore_ratio_threshold: 0.15
  min_events_for_analysis: 20
  analysis_time_window: 1800000
  
  # 裸露矿物检测
  exposed_ore_detection:
    enabled: true
    reduction_factor: 0.7  # 裸露矿物可疑度降低系数
    min_exposed_ratio: 0.6  # 触发降低可疑度的最小裸露比例
  
  # 矿脉检测
  vein_detection:
    enabled: true
    cluster_size_x: 8      # X轴聚类范围
    cluster_size_y: 4      # Y轴聚类范围
    cluster_size_z: 8      # Z轴聚类范围
    min_vein_size: 2       # 最小矿脉大小
    reduction_factor: 0.8  # 矿脉内矿物可疑度降低系数
    min_vein_ratio: 0.5    # 触发降低可疑度的最小矿脉比例

# 处罚设置
punishment:
  enabled: true
  auto_punish: true
  warning_threshold: 30.0
  mining_restriction_threshold: 50.0
  temp_ban_threshold: 70.0
  perm_ban_threshold: 90.0

# 监控矿物
monitored_ores:
  - DIAMOND_ORE
  - DEEPSLATE_DIAMOND_ORE
  - EMERALD_ORE
  - DEEPSLATE_EMERALD_ORE
  - ANCIENT_DEBRIS
  - GOLD_ORE
  - DEEPSLATE_GOLD_ORE
  - IRON_ORE
  - DEEPSLATE_IRON_ORE
  - REDSTONE_ORE
  - DEEPSLATE_REDSTONE_ORE
```

## 技术特性

- **Java 17+** 支持
- **Bukkit/Spigot/Paper** 兼容
- **异步处理** 确保服务器性能
- **内存优化** 智能缓存管理
- **线程安全** 并发数据处理
- **多算法融合** 路径分析、效率检测、行为模式识别
- **智能误判减少** 裸露矿物和矿脉检测技术
- **实时统计** 详细的挖矿数据分析和可视化
- **中文本地化** 完整的中文界面支持
- **高性能数据库** H2嵌入式数据库，支持大量数据存储

## 开发信息

- 版本: 1.0.0
- 最低Minecraft版本: 1.16+
- 最低Java版本: 17
- 依赖: Bukkit API, H2 Database, Apache Commons Math
- 支持的矿物: 钻石、绿宝石、远古残骸、金矿、铁矿、红石矿（包含深层变种）

## 许可证

本项目采用GPLv3许可证。详见LICENSE文件。

## 支持

如果您遇到问题或有建议，请通过以下方式联系：
- 创建Issue
- 发送邮件
- 加入Discord服务器

---

**注意**: 本插件仅用于检测可疑行为，不能100%确定玩家使用X-Ray。建议管理员结合其他证据进行判断。