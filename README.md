# Diversity Unified

Diversity Unified 是一个 Minecraft 26.3 的 NeoForge 模组。它根据通用物品标签，将不同模组提供的同类材料统一为一个优先版本。例如，两个模组的粗锡都在 `c:raw_materials/tin` 中时，模组可按配置选出要保留的版本。

## 安装

- 使用 Minecraft **26.3**、NeoForge **26.3.0.103** 或同版本的兼容更新，以及 **Java 25**。
- 将 `diversity-unified-1.0.0-dev.jar` 放入实例的 `mods` 文件夹。联机时请在服务端和客户端安装同一版本。
- 如果手头只有源码，先按下方步骤构建 JAR。

## 当前开发版的功能

- 支持锭、粒、粗矿、粉、板、齿轮、棒、线、宝石、矿石和储存块。物品需要由模组或数据包加入对应标签。也可以自己指定其他标签。
- 原版普通合成、烹饪、切石和锻造配方会在加载时处理。配方原料可接受同类材料，符合条件的结果会换成优先版本。
- 支持按配置排除配方、战利品表和单个物品。带额外组件的结果、超过堆叠上限的结果以及无法确认的矿石岩层会保留。
- 支持向联机客户端发送服务器的统一规则。提供 JEI、REI 和 EMI 可选物品栏过滤，使用管理员确认过的名单。客户端联装仍待验证。
- 包含若干 Mekanism 物品配方和 Create 加工配方的处理，以及可选的多输出配方处理。Create 联装仍待验证。第三方格式因版本而异，转换只有通过原配方格式验证才会生效。
- 矿脉筛选是默认关闭的实验功能，仅处理能确认有保留矿脉的标准生成特征。启用后仅影响新生成地形。

## 配置

首次开启世界或专用服后，在实例或服务器的 `config/diversity-unified-server.toml` 查看配置。建议关闭世界或服务器后编辑，修改完成再启动。联机时由服务端提供配置。

| 配置项 | 用途 |
| --- | --- |
| `materialTags` | 待处理的标签，例如 `c:rods/*` 或 `pack:tin_materials`。星号匹配任意文本。 |
| `modPriorities` | 模组 ID 越靠前越优先。未列出的模组排在最后，按物品 ID 排序。 |
| `priorityOverrides` | 按标签指定优先模组或精确物品，例如 `c:ingots/tin=mekanism:ingot_tin`。 |
| `oreHosts` | 为不规则命名的矿石手动标记岩层，例如 `example:tin_ore=granite`。 |
| `ignoredItems`、`ignoredTags`、`ignoredRecipes`、`ignoredLootTables` | 按完整 ID 排除。配方还支持星号。标签 ID 省略开头的 `#`。 |
| `recipeSubstitution` | 是否允许配方使用同组替代材料。默认开启。 |
| `outputUnification` | 是否统一配方和战利品产出。默认开启。 |
| `inventoryUnification` | 是否转换玩家主背包里的普通材料。默认开启。 |
| `replaceOreBlocks` | 是否转换矿石方块。默认关闭，以保留精准采集拿到的矿石。 |
| `deduplicateRecipes` | 是否移除符合严格条件的重复原版配方。默认关闭。 |
| `approvedViewerHides` | 管理员确认可隐藏的物品 ID。确认前请检查任务、脚本和机器是否仍单独使用这些物品。 |
| `additionalMachineSerializers` | 可选的第三方配方格式 ID，用于尝试处理可验证的物品输出列表。默认空。 |
| `reduceOreGeneration`、`oreDimensions`、`generationHosts` | 矿脉筛选开关、维度与岩层范围。筛选默认关闭。 |
| `debugLog` | 打印目标选择、排除项、规则冲突和配方处理情况。默认关闭。 |

## 脚本查询

`community.diversity.unified.UnifiedQueries` 提供只读查询。能访问 Java 类的脚本环境可以用 `target(itemId)` 查看物品目标，用 `tagTargets(tagId)` 查看标签对应的所有目标。KubeJS 26.3 专用绑定尚待验证。

## 从源码构建

使用 Java 25。在项目根目录运行：

```bash
./gradlew build
```

Windows 上运行 `gradlew.bat build`。构建完成后，JAR 位于 `build/libs/`。

设计参考 [Almost Unified](https://github.com/AlmostReliable/almostunified)。
