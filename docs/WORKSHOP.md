# 白丘制豆所 · 0.1.7-dev

新建种子 `42` 的测试世界，开启作弊与生成结构。输入 `/riichicraft terrain enter`，再用 `/locate structure riichicraft:white_hills_workshop` 寻找。想看宽铺可用 `/gamemode spectator` 和 `/tp @s -421 84 263 90 10`。旁观模式不能操作设备，落地后切回生存。离开用 `/riichicraft terrain leave`。

![宽铺门面](workshop/front.png)

从蓝帘下进去，窗边依次是[浸泡桶与石磨](SOY_MILL.md)、[煮浆锅与压制架](TOFU_KITCHEN.md)。柜台一侧放了空木桶、工作台和桌椅。穿过后门可以收获成熟豆荚，灌溉水在含水台阶里。自行准备桶、干豆和酸浆。没有店主、交易或预置战利品。

![作业区](workshop/interior.png)
![后院](workshop/roof.png)

## 三种布局

|模板|平面|大豆株数|种子 42 压制架坐标|
|---|---|---:|---|
|wide_shop 宽铺|15×14|28|−440 81 267|
|courtyard 小院|13×15|30|−1080 91 −2819|
|garden 长田|13×17|46|−887 80 568|

![小院](workshop/layout-30.png)
![长田](workshop/layout-46.png)

## 维护

- 运行 `node tools/generate-workshop.mjs` 重建三份原创结构 NBT。脚本只需 Node 内置模块，游戏直接读取已提交的模板。数据版本 4903。局部 +Z 从门面通往后院。
- 配置位于 `src/main/resources/data/riichicraft/worldgen/`。三个子目录中同名的 `white_hills_workshop.json` 分别管理选址、间距与模板。修改 `structure` 中的群系标签可改变候选区域。当前仅使用豆腐白丘两个群系，地表投影和 beard_thin 由原版拼图处理。
- `structure_set` 用 random_spread，spacing 14、separation 6，单位为区块。调大 spacing 会降低密度。模板在 `template_pool` 中等权选择，再由原版旋转。坡度不决定户型，极陡处和群系边缘仍可能有高差或跨界。已生成区块不会自动补建。
