# X-Ray Detection Plugin

一个高级的Minecraft服务器X-Ray检测插件，使用多种算法和机器学习技术来识别可疑的挖矿行为。

## 功能特性

### 🔍 多维度检测算法
- **路径模式分析**: 检测直线挖矿、蜂窝式挖矿等可疑路径
- **挖矿效率分析**: 监控矿物发现率、挖矿速度和深度选择
- **行为模式分析**: 检测夜视药水使用、黑暗挖矿、工具使用异常
- **深度模式分析**: 识别特定深度的矿物集中挖掘
- **时间模式分析**: 检测瞬间定位贵重矿物的行为

### 📊 智能风险评分系统
- 动态阈值调整
- 基于玩家历史行为的个性化评分
- 多级风险等级（低、中、高、极高）
- 详细的分析报告生成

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

## 安装说明

1. 下载插件jar文件
2. 将文件放入服务器的`plugins`文件夹
3. 重启服务器
4. 插件将自动生成配置文件

## 命令使用

### 基础命令
```
/x-ray help - 显示帮助信息
/x-ray info - 显示插件信息
/x-ray reload - 重载配置文件
```

### 检测命令
```
/x-ray check <玩家名> - 检查指定玩家
/x-ray stats <玩家名> - 查看玩家统计信息
```

### 处罚管理
```
/x-ray punish <玩家名> <类型> [原因] - 手动处罚玩家
/x-ray pardon <玩家名> - 撤销玩家处罚
```

### 监控管理
```
/x-ray monitor add <矿物> - 添加监控矿物
/x-ray monitor remove <矿物> - 移除监控矿物
/x-ray monitor list - 查看监控矿物列表
```

### 白名单管理
```
/x-ray whitelist add <玩家名> - 添加到白名单
/x-ray whitelist remove <玩家名> - 从白名单移除
/x-ray whitelist list - 查看白名单
```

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
  - EMERALD_ORE
  - ANCIENT_DEBRIS
  - GOLD_ORE
  - IRON_ORE
```

## 技术特性

- **Java 17+** 支持
- **Bukkit/Spigot/Paper** 兼容
- **异步处理** 确保服务器性能
- **内存优化** 智能缓存管理
- **线程安全** 并发数据处理

## 开发信息

- 版本: 1.0.0
- 最低Minecraft版本: 1.16+
- 最低Java版本: 17
- 依赖: Bukkit API

## 许可证

本项目采用MIT许可证。详见LICENSE文件。

## 支持

如果您遇到问题或有建议，请通过以下方式联系：
- 创建Issue
- 发送邮件
- 加入Discord服务器

---

**注意**: 本插件仅用于检测可疑行为，不能100%确定玩家使用X-Ray。建议管理员结合其他证据进行判断。