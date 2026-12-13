# 0.1.1 海陆与水系

在新测试世界中使用 `/riichicraft terrain enter` 和 `/riichicraft terrain leave`。沿用 26.2 Fabric、三个中性测试群系和地层颜色。开启作弊或取得 OP2。使用旧世界会保留旧地形，已生成和新生成区块之间可能出现断面。

## 地形的组成

[大陆架](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/shelf.json)以 continentalness 为输入，控制海底、浅滩和近岸平原。调整[大陆噪声](../src/main/resources/data/riichicraft/worldgen/noise/terrain_test/continentalness.json)的 firstOctave 可改变海陆尺度。海平面参数为 72，最上层水方块在 Y=71。

[山地起伏](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/relief.json)由地势曲线和细节组成，[内陆权重](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/uplands.json)在近海压低山势。调整高端控制点可改变山高。地势不依赖群系名称。

[最终高度](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/height.json)取地势、[河谷](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/river_valley.json)、[湖盆](../src/main/resources/data/riichicraft/worldgen/density_function/terrain_test/lake_basin.json)三者的较低值。channels 零线形成弯曲谷地，增大低位控制点的横坐标能拓宽河道。basins 高值处下凹，降低起降阈值会扩大湖盆。河湖可能相连，也可能与海相通。共同水位下形成静水，没有模拟径流、分水岭、瀑布或高山湖。海、河、湖目前是地貌，正式水域群系随后设计。

[原版噪声设置](../src/main/resources/data/riichicraft/worldgen/noise_settings/terrain_test.json)控制水位与三色固体。进入命令从原点向外预测干地，最大搜索半径 4096 格，最多核实三个候选区域。若找不到安全落脚点会提示失败。不会填海或搭平台。返回点仅在本次服务器运行期间保留。

## 验证和观察

| 种子 | 地图水域比例 | 实测固体顶面 Y | 对照区块 | 图片 |
| --- | --- | --- | --- | --- |
| 20261020 | 32.1% | 31～180 | 32 | [地理图](geography/20261020.png) · [俯视](geography/seed-0-shore-overhead.png) · [岸边](geography/seed-0-shore-ground.png) · [高地](geography/seed-0-highland-ground.png) |
| 42 | 41.7% | 33～163 | 31 | [地理图](geography/42.png) · [俯视](geography/seed-1-shore-overhead.png) · [岸边](geography/seed-1-shore-ground.png) · [高地](geography/seed-1-highland-ground.png) |
| -7046029254386353131 | 39.7% | 39～152 | 32 | [地理图](geography/-7046029254386353131.png) · [俯视](geography/seed-2-shore-overhead.png) · [岸边](geography/seed-2-shore-ground.png) · [高地](geography/seed-2-highland-ground.png) |

地理图使用原版有种子的最终密度函数，在 X、Z 各 −2048 至 2048 每 8 格取一次样，按当前密度公式换算固体高度。每张共 263169 点，蓝色深浅表示水深，黄色表示近水面低地，绿色表示平原和丘陵，棕白表示高地。黄色不代表沙子，白色不代表雪。图中有连片深水及狭长水道，也有围绕山丘的闭环水道。正式群系以前先观察这种形态是否符合期待。

俯视、岸边与高地是游戏原图。岸线由调查最低点和最高点之间二分得到，逐格确认相邻干湿列。种子 42 可在创造模式进入后用 `/tp @s -919 76 -207` 观察浅滩。完整[实际测量](geography/validation.json)另有 33×33 粗网格水域估算，步长不同，和上表略有差异。历史 0.1.0 的[干地数据](TERRAIN_PROTOTYPE.md)供对比。

三种子共 95 个目标区块。正常重开、续生成和反序请求的方块及群系哈希一致，已测跨区块邻列的海床或陆地高差最大 1 格。每个种子另在新区沿 X 方向分 16 段传送，每段 32 格。冷加载 3.95～6.94 秒，最长后续分段 1.40 秒，最长单 tick 1.39 秒。仍可能有短暂停顿，诊断和远距传送时有落后警告。这些数据包含本机下载与渲染等待，不能推断多人长期性能。
