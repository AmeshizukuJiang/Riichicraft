# 河畔水磨坊 · 0.1.13-dev

开启生成结构和作弊，新建测试世界。输入 `/riichicraft terrain enter`，再用 `/locate structure riichicraft:riverside_mill`。定位结果是起始区块的坐标，Y 可能为 0，传送时请用旁观模式并把高度改到 80 左右。旧区块不会补建。

![千渠水田的水磨坊](riverside/20261020-quay.png)

从橙色门帘下面进去，靠水一侧是碾米机，内侧有储粮桶和工作台，锅下已点燃营火。带上稻谷和水桶，按[水车与米食](WATER_MILL.md)操作。初始设备空置，晒架和堆包用原版干草块、地毯等搭建，不会自动产出原料。没有村民、交易或预置战利品。

![轮轴与作业区](riverside/42-inside.png)

## 生成与维护

- `RiversideMill` 实现结构起点选择，使用原版高度查询、随机散布和刚性模板。只在水乡群系候选区块检查。中心地面相对海平面参数为 −1 至 +2 格，内侧地面为 0 至 +2 格，入口为 −1 至 +1 格。水侧要求下游方向有连到模板外五格的水面，另检查上游侧一点。比较四个朝向，优先选平缓且沿水的岸线。这里只对地形采样，未模拟完整流域。
- `worldgen/structure_set/riverside_mill.json` 控制候选间距，spacing 5、separation 3，单位为区块。地形筛选后实际距离可能远得多。结构标签用于定位，`worldgen/structure/riverside_mill.json` 绑定水乡群系。
- 在项目根运行 `node tools/generate-riverside.mjs` 重建 15×14×15 的原创 NBT，局部 −X 临水，−Z 为正门。脚本与白丘制豆所共用 NBT 编码器，游戏无需 Node。轮轴随结构旋转。
- 轮下石渠有独立水源，横流水由一格落差形成，低池接外部水面。水轮直接读取原版流体状态。外河水位不决定上游供水，挖断进水口仍会停转。没有运行时地形修复。

## 实拍位置

|种子|轮心|旁观模式观察入口|更多视角|
|---|---|---|---|
|42|−797 73 327|`/tp @s -806.5 75 315.5 -48 5`|[入口](riverside/42-quay.png) · [轮面](riverside/42-wheel.png) · [俯视](riverside/42-river.png)|
|20261020|183 73 27|`/tp @s 171.5 75 37.5 -138 5`|[轮面](riverside/20261020-wheel.png) · [室内](riverside/20261020-inside.png) · [俯视](riverside/20261020-river.png)|

目前只有一种建筑平面。部分坡岸会紧贴外墙，入口外可能需要跳一级。测试范围见[验证记录](VALIDATION.md)。
