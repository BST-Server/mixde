# mixde

`mixde` 是一个 Paper 服务端插件，用来让 `VideoPlayer` 客户端模组在服务端正常工作。

它提供了和原版 `VideoPlayer` Fabric 服务端接近的协议兼容层，包含：
- 玩家进入/离开观影区域的同步
- 观影区和屏幕的数据保存
- 基础播放、跳过、UV、缩放、元数据同步
- 与客户端模组通信的 `videoplayer:video` 插件消息通道

## 兼容性

- 服务端：Paper 1.21.11
- Java：21
- 客户端：需要安装 `VideoPlayer` 客户端模组

## 构建

```bash
mvn package -DskipTests
```

构建完成后，插件产物在：

```text
target/mixde-0.1.jar
```

## 安装

1. 将 `mixde-0.1.jar` 放入 Paper 服务端的 `plugins` 目录。
2. 启动服务器一次，生成配置和数据文件。
3. 客户端安装 `VideoPlayer` 模组后进入服务器。

## 数据文件

插件会在自己的数据目录下保存状态文件：

- `videoplayer.dat`

其中包含：
- 视频区域
- 屏幕配置
- 基础播放状态

## 命令

主命令是：

```text
/video
```

可用子命令：

```text
/video area create <x1> <y1> <z1> <x2> <y2> <z2> <name>
/video area remove <name>

/video screen create <area> <name> <x1> <y1> <z1> <x2> <y2> <z2> <x3> <y3> <z3> <x4> <y4> <z4> <source>
/video screen remove <area> <name>

/video play <area> <screen> <url>
/video skip <area> <screen> [force]
```

还有部分基础同步相关能力已经实现，但目前优先提供的是上面这些日常管理命令。

## 工作方式

插件会在玩家进入服务器后发送配置数据，并在玩家进入某个观影区域时同步该区域和其屏幕信息。

客户端模组负责真正的渲染和播放，服务端插件负责：
- 保存区域和屏幕
- 下发播放任务
- 处理跳过/同步消息
- 维持区域内玩家状态

## 已知限制

- 这是兼容插件，不是 Fabric 模组本体。
- 需要客户端安装 `VideoPlayer`。
- 目前优先覆盖基础功能，完整对齐原版 Fabric 行为仍可能有细节差异。

## 开发说明

如果你要继续扩展功能，核心入口在：

- `src/main/java/org/mcbst/mixde/Mixde.java`
- `src/main/java/org/mcbst/mixde/VideoPacket.java`

## 许可证

使用CC 0开源许可证
