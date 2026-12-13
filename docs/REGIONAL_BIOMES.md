# 雀境区域样板 0.1.2

在新世界开启作弊，用 `/riichicraft terrain enter` 进入，`/riichicraft terrain leave` 返回。三个旧测试群系已移除，请勿用旧测试世界。示例查询为 `/locate biome riichicraft:regions/tofu/silken_hills`。F3 显示群系 ID，标签 `#riichicraft:regions/tofu` 同时包含白绢丘陵与金荚原野。

## 区域图例

ID 用 riichicraft:regions/主题/群系 拼接，方块为对应颜色的原版混凝土。后三列为每个种子在 X、Z 各 ±2048 格、间隔 16 格的原版气候采样占比（%）。这是有限范围的预测，包含海底，不能当作全球占比。每个主题的两种群系共用颜色，实际地表有原版群系边缘扰动。

| 主题 | 颜色 | 群系一 | 群系二 | 20261020 | 42 | -7046029254386353131 |
|---|---|---|---|---:|---:|---:|
| 盐白滩涂 salt | light_gray | 镜面盐湖 mirror_lake | 银白沙洲 silver_shoals | 10.74 | 13.37 | 13.05 |
| 雾海渔湾 harbour | blue | 晨雾海湾 mist_bay | 黑礁海岸 black_reef | 19.59 | 23.03 | 27.23 |
| 稻浪水乡 rice | yellow | 金穗平原 golden_fields | 千渠水田 canal_paddies | 12.36 | 9.42 | 14.35 |
| 莲浮菱荡 lotus | pink | 千莲浅湖 lotus_lake | 青芦荡 reed_marsh | 11.32 | 13.19 | 10.46 |
| 豆腐白丘 tofu | white | 白绢丘陵 silken_hills | 金荚原野 pod_meadow | 3.33 | 5.80 | 3.74 |
| 青瓷窑谷 porcelain | cyan | 瓷土河谷 clay_valley | 青釉断崖 glaze_bluffs | 6.43 | 4.64 | 5.43 |
| 染霞花原 dye | magenta | 靛蓝花海 indigo_fields | 茜红坡地 madder_slopes | 4.02 | 2.31 | 4.45 |
| 蜜糖琥珀林 amber | orange | 蜜源花林 honey_grove | 糖晶丘陵 sugar_hills | 4.90 | 4.00 | 2.35 |
| 菌伞湿林 fungus | purple | 巨伞森林 parasol_woods | 幽光菌谷 spore_hollow | 5.39 | 4.41 | 4.90 |
| 漆木幽森 lacquer | black | 漆树林 lacquer_woods | 树脂谷 resin_valley | 7.88 | 7.50 | 5.28 |
| 枫栗秋山 maple | red | 绯枫山林 maple_hills | 栗实丘陵 chestnut_hills | 3.77 | 3.47 | 3.03 |
| 茶雾竹岭 tea | green | 幽篁竹海 bamboo_sea | 云间茶坡 cloud_tea_slopes | 5.68 | 5.26 | 3.36 |
| 赤铜矿岭 copper | brown | 赤铜山 copper_peak | 玄岩矿谷 basalt_ravine | 1.43 | 0.78 | 0.49 |
| 风鸣高原 wind | lime | 风剪草甸 wind_meadow | 云上牧场 sky_pasture | 1.18 | 0.98 | 0.36 |
| 雪见温泉乡 snow | light_blue | 雪松山林 snow_cedars | 温泉盆地 spring_basin | 0.99 | 1.26 | 0.74 |
| 星落晶原 star | gray | 星尘原野 star_dust_plain | 月白晶林 moon_crystals | 1.00 | 0.57 | 0.79 |

![20261020](regions/seed-0-biome-prediction.png) ![42](regions/seed-1-biome-prediction.png) ![-7046029254386353131](regions/seed-2-biome-prediction.png)

大块近海很明显，部分山麓与河谷出现狭长色带。盐滩与渔湾也覆盖深水，平原和浅滩并不保证有可建设的干地。布置工坊前还需要检查坡度、水深和连续平地面积。颜色边界较硬，尚未加入地层混合、植被或地域天气。

## 维护入口

- [地形](GEOGRAPHY.md)继续由 height、relief、河谷与湖盆决定。提高 relief 高端控制点可抬高山地，也会让更多区域进入高地带。
- [生成脚本](../tools/generate-regions.mjs)的 zones 按大陆度划分海陆。近海按地势信号拆分，内陆用 (预测高度 − 80) / 64 作 depth，约在 77.44、94.08、116.48 格处分带，再按温湿信号细分。这里的温湿信号只影响选区。调整分界可改比例，相邻上下限在万分位网格上相接。脚本检查六维区间覆盖与重叠。
- 区域尺度由 [regions 噪声](../src/main/resources/data/riichicraft/worldgen/noise/terrain_test/regions.json)及脚本内 humidity 控制。locality 决定同主题内两个群系的划分。firstOctave 每降低 1，相关噪声波长翻倍，实际形状仍受地势限制。
- themes 中的颜色生成 surface_rule 和测试图例。改完在项目根运行 `node tools/generate-regions.mjs`，提交生成的资源。构建和玩家运行均无需 Node。已有群系文件保留，可单独编辑 features 和环境。重命名时需手动清理不用的群系和标签。区域专属内容可引用主题标签，不需复制群系清单。

## 实测

离线 JAR、源码包、190 个 JSON 检查和 101 项原生服务端测试通过。专用服与真实客户端完成三个种子的命令往返、F3、逐块映射、重开续生和反序对比，共 166 个区块参与反序对比。三个地理调查图与 0.1.1 哈希一致。328 个非 worldgen 类字节一致，未重跑麻将专用 TCP 测试。人工操作与长期性能未验收。

存在加载停顿。测试服在集中采样、传送等阶段出现落后警告，最高约 16 秒，包含测试自身同步工作。下表区分首次远距离加载与后续 16 次各 32 格的移动。移动耗时包括等待区块，不等于服务器单 tick 耗时。不能据此推断所有硬件或多人环境流畅。

| 种子 | 实际群系 | 反序区块 | 最大跨界高差 | 首次加载 ms | 最慢分段 ms | tick P95 ms | 最慢 tick ms |
|---|---:|---:|---:|---:|---:|---:|---:|
| 20261020 | 32 | 54 | 1 | 6946 | 1507 | 2.41 | 1492 |
| 42 | 32 | 54 | 1 | 4558 | 700 | 5.86 | 1204 |
| -7046029254386353131 | 32 | 58 | 1 | 6753 | 1696 | 1.99 | 1528 |

[原始测量与拍摄坐标](regions/validation.json)记录固定网格与按预测选择的样本。客户端每种子拍摄盐滩、琥珀林和晶原，F3 在最后一个点核对。此处为真实截图，顶部三张为预测图。

### 20261020

![岸线](regions/seed-0-shore-overhead.png)
![地面](regions/seed-0-region-amber-ground.png)
[查看 F3](regions/seed-0-debug-biome.png)

### 42

![岸线](regions/seed-1-shore-overhead.png)
![地面](regions/seed-1-region-amber-ground.png)
[查看 F3](regions/seed-1-debug-biome.png)

### -7046029254386353131

![岸线](regions/seed-2-shore-overhead.png)
![地面](regions/seed-2-region-amber-ground.png)
[查看 F3](regions/seed-2-debug-biome.png)
