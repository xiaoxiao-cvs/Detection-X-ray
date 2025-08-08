# X-Ray 检测插件安装指南

## 系统要求

- Minecraft 服务器版本：1.13+
- Java 版本：17+
- 服务器类型：Bukkit/Spigot/Paper

## 安装步骤

### 1. 插件安装

1. 将 `XRayDetection-1.0.0.jar` 文件放入服务器的 `plugins` 文件夹
2. 重启服务器或使用 `/reload` 命令重载插件

### 2. 配置文件

插件首次启动后会在 `plugins/XRayDetection/` 目录下生成配置文件：

- `config.yml` - 主配置文件（可参考提供的示例配置）
- `data/` - 数据存储目录
- `logs/` - 日志文件目录

### 3. 权限配置

在权限插件中配置以下权限节点：

```yaml
# 管理员权限
xraydetection.admin: true
xraydetection.check: true
xraydetection.stats: true
xraydetection.punish: true
xraydetection.pardon: true
xraydetection.reload: true
xraydetection.monitor: true
xraydetection.whitelist: true
xraydetection.debug: true

# 通知权限
xraydetection.notify: true

# 绕过检测权限（谨慎授予）
xraydetection.bypass: false
```

### 4. 基本配置

编辑 `config.yml` 文件，调整以下关键设置：

```yaml
# 检测配置
detection:
  enabled: true
  risk_threshold: 75.0
  check_interval: 300

# 数据库配置
database:
  type: "h2"
  file_path: "data/xraydetection.db"

# 处罚配置
punishment:
  enabled: true
  auto_punish: true
```

## 验证安装

1. 启动服务器后检查控制台是否有错误信息
2. 使用命令 `/x-ray info` 查看插件状态
3. 使用命令 `/x-ray debug status` 检查调试功能

## 常用命令

- `/x-ray check <玩家>` - 检查玩家
- `/x-ray stats [玩家]` - 查看统计信息
- `/x-ray debug on/off` - 开启/关闭调试模式
- `/x-ray reload` - 重载配置

## 故障排除

如果遇到问题，请检查：

1. 服务器日志中的错误信息
2. `plugins/XRayDetection/logs/` 目录下的日志文件
3. 权限配置是否正确
4. 配置文件格式是否正确

## 技术支持

如需技术支持，请提供：
- 服务器版本信息
- 插件版本信息
- 错误日志
- 配置文件内容