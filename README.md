# Diversity Unified

Diversity Unified 是一个 Minecraft 26.3 的 NeoForge 模组。它根据通用物品标签，将不同模组提供的同类材料统一为一个优先版本。例如，两个模组的粗锡都在 `c:raw_materials/tin` 中时，模组可按配置选出要保留的版本。

## 安装

- 使用 Minecraft **26.3**、NeoForge **26.3.0.103** 或同版本的兼容更新，以及 **Java 25**。
- 将 `diversity-unified-0.2.0.jar` 放入实例的 `mods` 文件夹。联机时请在服务端和客户端安装同一版本。
- 如果手头只有源码，先按下方步骤构建 JAR。

## 支持范围

- 识别 `c:` 标签中的锭、粒、粗矿、粉、板、齿轮、宝石、矿石及储存块。参与统一的物品需要由模组或数据包加入对应标签。
- 普通配方输入可以接受同组材料。原版有序、无序合成和烹饪配方的输出按规则统一。
- 方块掉落和玩家主背包中的普通材料会统一。精准采集获得的、带通用矿石标签的方块默认保留原物品。
- 转换会保留数量。带自定义组件补丁、默认组件有实质差异，或超过目标堆叠上限的栈会跳过。
- 第三方机器的自定义配方格式和 JEI、EMI、REI 的专用集成尚未覆盖。当前没有重复矿物生成抑制功能。

## 配置

首次启动世界或专用服务器后，在实例或服务器的 `config/diversity-unified-server.toml` 中查看配置。建议先关闭世界或服务器，保存修改后重新进入。联机时由服务端提供配置。

| 配置项 | 用途 |
| --- | --- |
| `modPriorities` | 模组 ID 列表，越靠前越优先。默认顺序为 `minecraft`、`mekanism`、`energizedpower`、`tinkers2`、`occultism`。未列出的模组按物品 ID 排序。 |
| `ignoredItems` | 排除指定物品，填写完整物品 ID，例如 `mekanism:raw_tin`。 |
| `ignoredTags` | 跳过指定标签，填写完整标签 ID，例如 `c:raw_materials/tin`，省略开头的 `#`。物品仍可通过其他标签参与统一。 |
| `replaceOreBlocks` | 默认 `false`。设为 `true` 后，符合规则的矿石方块也可统一，包括精准采集掉落。 |
| `debugLog` | 默认 `false`。设为 `true` 后，启动或重载时会在日志中列出实际生效的替换关系。 |

## 从源码构建

使用 Java 25。在项目根目录运行：

```bash
./gradlew build
```

Windows 上运行 `gradlew.bat build`。构建完成后，JAR 位于 `build/libs/`。

设计参考 [Almost Unified](https://github.com/AlmostReliable/almostunified)。
