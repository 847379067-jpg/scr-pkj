> 公开版说明：源码统一放在 `src/main/java`（按包名组织）；下文中的 `pkj-patch/...` 是开发期路径，仅用于说明改动来源。

# SCR-PKJ 改动档案（PATCHES）

最后更新：2026-11-30（公开版）

本文件记录当前 `<SC4J_INSTALL>\mods\scr-pkj.jar` 里所有自定义改动，目的是：
- 以后游戏本体或 SC4J/MOD 升级时，知道要重做哪些点；
- 换机器/重装时能按源码和步骤重建；
- 出问题时知道回滚到哪个备份。

> 注意：不要直接把旧版本编译出的 `.class` 覆盖到新版本 jar 上。  
> SC4J 升级后类结构/方法可能变化，正确做法是：反编译新版本的对应类，把下面记录的“改动点”重新合并进去，再编译。

---

## 0. 环境与基线

| 项目 | 值 |
| --- | --- |
| 游戏 | StarCraft: Remastered `1.23.10.11269`（简中 CHN 整合版） |
| MOD | SCR-PKJ 1.11 / `scr-pkj` 0.1.9 |
| 引擎 | SC4J 0.1.15（2026-11-30 更新；旧 0.1.14 完整备份在 `<PRIVATE_BACKUP>`） |
| JDK | 25（`research/jdk/jdk-25.0.5.1+2`） |
| 反编译器 | Vineflower 1.12.0（`research/vineflower-1.12.0.jar`） |
| 字节码工具 | ASM 9.11.1（`research/asm-9.11.1.jar`） |
| 原始 jar 备份 | `mods\scr-pkj.jar.orig-13515`（未打任何功能补丁） |
| 当前成品备份 | `pkj-patch\build\scr-pkj-current.jar` |
| 当前成品 SHA-256 | `FC587B11842DD52AA847309708FBA5D1071CE779123315BF1A2FBDF81819A802` |
| 当前条目数 | 1631 |

> 2026-11-30 更新：SC4J 已升到 0.1.15，MOD jar 仍是 0.1.9。旧 jar 在 0.1.15 上已通过启动、LIVE START、插件加载与基础渲染；工具提示/排队建造等交互仍需逐项实测。若出现 `NoSuchMethodError`/`VerifyError`，按第 4 节反编译 0.1.15 的新类重新合并，不要直接用旧 class 覆盖。

工作区源码位置：

```
pkj-patch\src\...                集结点 / PkjRally 源码
pkj-patch\decomp\UnitCommands.java  反编译后修改的 UnitCommands
pkj-patch\idle-src\...           闲置工人 / 提示 / 饱和显示插件
pkj-patch\tooltip-work\out\      按钮描述
pkj-patch\addon-work\...         附属建筑自动放置
pkj-patch\asm-src\PatchWheelZoom.java
```

---

## 1. 功能 → 类 → 源码 对照表

| # | 功能 | 改的类 / jar 条目 | 源码 / 方式 |
| --- | --- | --- | --- |
| 1 | 接受游戏版本 1.23.10.11269 | `org/fogofwarlabs/sc4j/scr/ScrMod.class` | 字节替换常量 `1.23.10.13515` → `1.23.10.11269`（等长） |
| 2 | 集结点：矿/气自动采、地堡进兵、矿采完换最近矿 | `game/production/UnitRally.class`、`PkjRally.class`、`PkjRally$ArmyRally.class`、`PkjRally$WorkerRally.class`、`game/order/UnitCommands.class` | `pkj-patch/src/.../UnitRally.java`、`PkjRally.java`、`pkj-patch/decomp/UnitCommands.java` |
| 3 | 虫族基地双集结点（普通右键=工蜂，Shift+右键=兵种） | `UnitCommands`、`UnitRally`、`PkjRally` | 同上 |
| 4 | `~`/F1 轮选闲置工人、选中语音、真实选择命令 | `client/ui/.../pkj/PkjIdleWorkerPlugin.class`、`PkjIdleWorkerExtension.class`、`META-INF/services/...ScrGameExtension` | `pkj-patch/idle-src/...` |
| 5 | 开局操作提示 | 同 4（插件 `onFramePlayed` / `showStartupTips`） | `PkjIdleWorkerPlugin.java` |
| 6 | 常态显示采矿/采气饱和数字（蓝/绿） | 同 4（插件 `findDrawList` / `drawBaseSaturation`） | `PkjIdleWorkerPlugin.java` |
| 7 | 鼠标滚轮缩放默认开启 | `client/GameClientState.class` | `pkj-patch/asm-src/PatchWheelZoom.java`（ASM 改 `isWheelZoom()`） |
| 8 | 命令按钮显示单位/建筑/科技/升级描述 | `client/ui/status/ButtonTooltip.class`、`ButtonTooltip$Cost.class`、`PkjDescriptions.class`、`PkjDescriptions$1.class` | `pkj-patch/tooltip-work/out/ButtonTooltip.java`、`PkjDescriptions.java` |
| 9 | 附属建筑点按钮自动固定位置建造 | `client/ui/command/CommandInput.class`、`PkjAddonAutoPlace.class` | `pkj-patch/addon-work/asm-src/PatchAddonAutoPlace.java` + `PkjAddonAutoPlace.java` |
| 10 | 指向性技能只让第一个有效单位释放 | `game/order/UnitCommands.class` | `pkj-patch/decomp/UnitCommands.java`（`isSingleCasterOrder` + 循环标记） |
| 11 | 选中建筑时显示到集结点的虚线（基地白色、普通建筑黄色、虫族兵种集结点棕色；多选各画各的） | `client/ui/.../pkj/PkjIdleWorkerPlugin.class` | `PkjIdleWorkerPlugin.java`（`drawRallyLines` / `drawDashedLine`） |
| 12 | 多选工人时保留建造建筑按钮 | `client/ui/command/CommandCard.class`、`CommandCard$Perspective.class`、`ButtonConditionEvaluator.class` | `pkj-patch/cmdwork/out/CommandCard.java`、`pkj-patch/condwork/asm-src/PatchStructureMenu.java` |
| 13 | 多选工人时建造命令选一个工人执行 | `game/order/UnitCommands.class` | `pkj-patch/decomp/UnitCommands.java`（`findBuilder` + `build`） |
| 14 | Shift 连续放置并排队建造 | `client/ui/input/WorldInterface.class`、`client/ui/command/PkjQueueBuild.class`、`game/replay/NativeCommandTable.class`、`UnitCommands`、`UnitConstruction`、`UnitTerranConstruction` | `pkj-patch/queue-work/...`、`PatchWorldInterfaceQueue.java` |
| 15 | 排队中的建筑显示半透明淡绿虚影（常态显示，按队列/建筑生命周期删除） | `client/ui/input/PlacementPreview.class`、`PlacementPreview$Ghost.class`、`client/world/WorldSceneExtraction.class`、`render/ClassicSceneRenderer.class`、`render/hd/HdSceneRenderer.class`、`PkjQueueBuild` | `pkj-patch/ghost-work/...` |
| 16 | 虫族集结点设在 Nydus Canal 时，新兵主动进隧道 | `game/production/UnitRally.class` | `pkj-patch/src/.../UnitRally.java`（`ENTER_NYDUS_CANAL`） |
| 17 | 攻城坦克射程：未架起仅悬停变形按钮时显示实线当前+虚线攻城；已架起常态显示半透明白色虚线圈 | `client/ui/.../pkj/PkjIdleWorkerPlugin.class`、`client/ui/status/ButtonTooltip.class`、`PkjHoverState.class` | `PkjIdleWorkerPlugin.java`（`drawTankRanges`）、`PkjHoverState.java` |
| 18 | F2 选中全部本方军队（最多 48 个） | `client/ui/.../pkj/PkjIdleWorkerPlugin.class` | `PkjIdleWorkerPlugin.java`（`selectAllArmy`） |
| 19 | 被 Stasis/Lockdown 的单位头顶显示剩余进度条（冰冻天蓝、锁定灰色） | `client/ui/.../pkj/PkjIdleWorkerPlugin.class` | `PkjIdleWorkerPlugin.java`（`drawStatusCountdowns`） |
| 20 | 武器提示加攻速、对轻/中/重甲伤害；护甲提示加体型标签 | `client/ui/status/StatIconTooltipUtils.class` | `pkj-patch/stat-work/out/StatIconTooltipUtils.java` |
| 21 | 存档保存虫族兵种集结点/矿标记 | `game/production/PkjRally.class`、`game/save/section/ExtensionBlockSection.class` | `pkj-patch/src/.../PkjRally.java`、`pkj-patch/save-work/.../ExtensionBlockSection.java` |
| 22 | 合并每帧单位池扫描 + 状态条只显示己方/可见敌方 | `client/ui/.../pkj/PkjIdleWorkerPlugin.class` | `PkjIdleWorkerPlugin.java`（`frameUnits` / `drawStatusCountdowns`） |
| 23 | 选中单个虫族基地时提示 Shift+右键设置军事集结点（显示后 5 分钟内不再提示；框选多个基地不提示） | `client/ui/.../pkj/PkjIdleWorkerPlugin.class` | `PkjIdleWorkerPlugin.java`（`showZergRallyHint`） |

---

## 2. 关键改动点（升级时按这个合并）

### 2.1 版本检查（ScrMod）

`ScrMod` 里常量：

```java
public static final String SUPPORTED_BUILD = "1.23.10.13515";
```

为了让 11269 能启动，jar 内字节替换为 `1.23.10.11269`。  
以后换游戏版本：
- 若新版本正好是 MOD 支持的 build → 用原始 jar 即可，不用打这个补丁；
- 否则需要把常量改成新 build，或重新编译 `ScrMod`。

### 2.2 集结点（UnitRally / PkjRally / UnitCommands）

`UnitRally.issueRallyOrder` 现在的分支顺序：

1. 工人 + 目标是活着的晶矿 → `MOVE_TO_MINERALS`
2. 工人 + 目标气矿/气厂 → `MOVE_TO_GAS`
3. 兵种 + 目标地堡且 `canLoad` → `ENTER_TRANSPORT`
4. 目标为空/已毁且 `PkjRally.isWorkerMineral` → `findNearbyMineral` 找最近矿
5. 原有：自家目标 Follow；否则 Move

`UnitCommands` 设置集结点时记录：

```java
PkjRally.setWorkerMineral(game, unit, unitTypes.isMineralField(target.getUnitId()));
```

虫族双集结点：
- 普通右键 → `Unit.setRallyTargetUnit/Position`
- Shift+右键 + 虫族基地 → `PkjRally.setArmy(...)`
- `UnitRally` 对非工蜂虫族单位优先读 `PkjRally.getArmy`

`PkjRally` 是 `WeakHashMap<Game, Map<unitIndex, ...>>` 侧表，**不写存档**。

### 2.3 闲置工人插件

新增类 + service 文件：

```
org/fogofwarlabs/sc4j/scr/pkj/PkjIdleWorkerPlugin.class
org/fogofwarlabs/sc4j/scr/pkj/PkjIdleWorkerExtension.class
META-INF/services/org.fogofwarlabs.sc4j.scr.game.extension.ScrGameExtension
```

服务文件内容：

```
org.fogofwarlabs.sc4j.scr.pkj.PkjIdleWorkerExtension
```

功能：
- `onKeyInput`：`~`(VK 192) 或 F1(112)；
- 收集本方闲置工人（Stop/Nothing/Hold/Guard/PlayerGuard/Move 到位）；
- `visited` 轮选，全部选过清空；
- 用反射调用 `WorldInterface.submitSelection(0x63, List.of(unit))` 发真实选择命令；
- 反射 `responses.respondToSelection` 播放选中语音。

### 2.4 滚轮缩放默认开启

`GameClientState.isWheelZoom()` 原逻辑“只在录像里开”，ASM 改为：

```java
return !Boolean.FALSE.equals(this.wheelZoom);
```

即默认 true，`/zoom off` 仍可关闭。补丁类：`PatchWheelZoom.java`。

### 2.5 按钮描述

`ButtonTooltip.withDescription(text, button)` 在名称/造价后追加：

```java
String description = PkjDescriptions.forButton(button);
return description == null ? text : text + "\n" + description;
```

`PkjDescriptions.forButton` 按 `ButtonAction` 分发：
- TRAIN / UNIT_MORPH / TERRAN_BUILD / PROTOSS_BUILD / ZERG_BUILD → `forUnit(actionValue)`
- RESEARCH / USE_TECHNOLOGY → `forTech(actionValue)`
- UPGRADE → `forUpgrade(actionValue)`
- 特殊技能 action（STIM/SIEGE/CLOAK/NUCLEAR/HEAL/BURROW/ARCHON_WARP…）单独映射

注意：`PkjDescriptions` 的 enum switch 会编译出合成类 **`PkjDescriptions$1.class`**，必须一起打进 jar，否则启动 `ClassNotFoundException`。

### 2.6 附属建筑自动放置

`CommandInput.executeButton` 入口由 ASM 注入：

```java
if (button.getAction() == ButtonAction.BUILD_ADDON && PkjAddonAutoPlace.tryPlace(this, value)) {
    return Result.COMMAND;
}
```

`PkjAddonAutoPlace.tryPlace`：
- 反射拿 `CommandInput.console`；
- 取当前选中建筑、`units.dat` 的 addon 偏移；
- 算固定 tile：
  `(parentCenter - parentWidth/2 + addonOffset) / 32`
- `evaluateAddon` 校验；
- 合法则 `mode.startPlacement(BUILD_ADDON, addonType)` + `input.clickPlacement(tileX,tileY)`；
- 不合法返回 false，退回手动放置。

### 2.7 指向性技能单发

`UnitCommands.order` 的选中循环里：

```java
if (isSingleCasterOrder(unitOrder) && singleCasterIssued) {
    continue;
}
...
game.getOrders().issue(...);
if (isSingleCasterOrder(unitOrder)) {
    singleCasterIssued = true;
}
```

`isSingleCasterOrder` 白名单：Yamato、Lockdown、EMP、Irradiate、Matrix、Storm、Plague、Dark Swarm、Consume、Ensnare、Parasite、Spawn Broodlings、Stasis、Hallucination、Restoration、Disruption Web、Mind Control、Feedback、Optical Flare、Maelstrom、Recall、Scanner、Nuclear、Spider Mine、Medic Heal。

### 2.8 选中建筑显示集结点虚线

`PkjIdleWorkerPlugin.findDrawList()` 调用 `drawRallyLines()`：

- 遍历 `LocalSelection` 的 0..`CAPACITY` 槽，取选中单位；
- 只处理本方、`isRallyProducer`、且 `getRallyPositionX() != 0` 的建筑；
- 从建筑 `sprite` 中心到集结点坐标画 `Space.WORLD` 虚线；
- 虚线 12 px、间隔 8 px、粗 2 px；
- 颜色：三族资源基地（指挥中心/枢纽/孵化场/巢穴/蜂巢）主集结点 **白色** `0xFFFFFFFF`，其它建筑 **黄色** `0xFFFFD060`；
- 虫族基地若有 Shift 设置的兵种集结点，再画一条 **棕色** `0xFFB07A45` 的虚线，坐标取 `PkjRally.getArmy(...)`；
- 多选时每个建筑各画各的，未选中不画。

### 2.9 多选工人保留建造按钮

`CommandCard.computeMixedSelectionSet` 原来在“所有选中单位都是工人”时返回
`ButtonSetIds.MIXED_WORKERS`(245)。这个集合只有 Move/Stop/Attack/Gather/Return，
没有 Build 子菜单，所以多选工人后建造按钮消失。

改为按主工人的类型直接返回对应种族的工人按钮集：

```java
case TERRAN_SCV -> 7;      // SCV，含建造菜单
case ZERG_DRONE -> 41;     // Drone
case PROTOSS_PROBE -> 64;  // Probe
default -> baseSet;
```

这样不依赖多选时可能被改成 245 的 `currentButtonSet`。

更关键的是 `ButtonConditionEvaluator.evaluateStructureMenu` 开头还有：

```java
if (selection.getCount() != 1) {
    return HIDDEN;
}
```

多选时建造菜单条件会直接隐藏。`PatchStructureMenu.java` 用 ASM 删掉这段的 6 条字节码
（`ALOAD 1 / getCount / ICONST_1 / IF_ICMPEQ / ICONST_0 / IRETURN`），让多选继续用 active 工人判断。

反编译 `CommandCard` 时有两个坑：
- `Perspective` 嵌套枚举会缺失，需要补 `public enum Perspective { PLAYER, NATIVE_REPLAY }`；
- `ProductionAction` 的合成 switch 需要改写成直接比较 `TRAIN` / `BUILDING_MORPH`。

### 2.10 多选工人建造命令

`UnitCommands.build` 原来只接受单选：

```java
Unit builder = selection.getSelectedUnit(owner, 0);
if (builder == null || selection.getSelectedUnit(owner, 1) != null || builder.getOwnerIndex() != owner) {
    return false;
}
```

多选工人时直接返回 false，所以按钮能点、命令没反应。

改为 `findBuilder(owner, orderId, unitType)` 遍历选中单位，找第一个：

- 属于该玩家、未死亡；
- `UnitProduction.canBuild(candidate, unitType)` 为真；
- `UnitOrderEligibility.canReceiveOrder(candidate, orderId, owner)` 为真。

特殊 order 71/46/155 则要求 `candidate.getUnitId() == unitType`。
找到后只对这一个 builder 调用 `place(...)`，不会让整群工人同时去建。

### 2.11 Shift 连续放置并排队建造

功能版，暂未画队列虚影。

客户端：
- `WorldInterface.handleLeftPress` 把 Shift 状态存进 `pkjQueued` 字段；
- `clickPlacement` 改走 `PkjQueueBuild`，不再直接调 `CommandInput.clickPlacement`；
- `PkjQueueBuild` 把 queue 标记写进 `tileX` 的 bit 15；Shift 时命令发出后返回 `Result.INTERFACE`，让引擎保持 placement targeting，避免第一次成功后结束放置模式。

命令：
- `NativeCommandTable` 收到 Build 时剥离 `tileX & 0x7FFF`，把 queued 传给 `UnitCommands.build`；
- `UnitCommands.build` 新增 queued 重载，继续用 `findBuilder` 选一个工人；queued 时**跳过** `canReceiveOrder` 和 `canBuild`（只要求是本方工人），避免旧队列/正在建造导致第二条命令被拒；
- `UnitConstruction.place` queued：工人当前主命令不是走去建造/正在建造（25/26/30/31/33）时，先 `resetBuildQueue`，防止旧队列把新建筑排到 slot 3/4；
- 调试日志：`PKJ QUEUE: builder=... type=... slot=...`、`PKJ QUEUE ADVANCE: ...`；
- `UnitConstruction.place` 新增 queued：第一条（工人没有在建）正常 `issue(..., queue=false)` 启动并 reset；后续 `PLACE_BUILDING` 本身不可排队，改用 `queueBack` 强制追加，不能被 `canBeQueued` 降级成替换；
- 第一发（队列为空）仍 reset，避免旧队列残留；
- Terran/Protoss 建造站点后，`clearCurrentQueueSlot` 之后若下一槽有类型，推进 `buildQueueIndex`，让下一条排队建造能读到自己的类型。

队列标记用 `tileX` 高位；地图坐标很小，安全。带该标记的录像需要本 mod 播放；联机双方需同一个 jar。

### 2.12 排队建筑虚影

- `PlacementPreview` 新增 `List<Ghost>`，每个 `Ghost` 记录建筑类型、左上 tile、builder index；
- `PkjQueueBuild` 排队命令发出后调用 `recordGhost(type,tileX,tileY,builderIndex)`；
- `WorldSceneExtraction` 即使不在放置模式，只要 ghost 列表非空也会绘制；`PlacementPreview.clear()` 不再清空 ghosts；
- 透明度：Classic `PLACEMENT_GHOST_OPACITY = 0.20`，HD ghost shader alpha 也改成 `0.20`；
- 颜色：排队 ghost 固定用 player color index `8`（绿色），配合低透明度呈淡绿；
- 删除时机（`PlacementPreview.prune`）：
  - 同类型建筑已经出现在 ghost 覆盖的 tile 上；
  - builder 不存在/已死/不是本方；
  - builder 主命令不在 25/26/30/31/33（建造/前往/施工）白名单内时删除；Stop、Hold、Idle、Guard 都会触发，即使队列槽里还有旧类型；新 ghost 有 1 秒宽限，等服务器激活首条 order；
  - builder 的当前目标不是该类型，且 8 个建造队列槽里也没有该类型（队列被取消/已消费）；
- 队列槽实际是 8 个（`Unit.BUILD_QUEUE_SLOTS = 8`），所以虚影最多 8 个；第 9 个起服务端拒绝，不再记录 ghost。

### 2.13 Nydus Canal 集结点

`UnitRally` 在 Terran Bunker 分支后新增：

```java
if (targetType == ScrUnitIds.ZERG_NYDUS_CANAL && target.getOwnerIndex() == unit.getOwnerIndex()) {
    issueTargetOrder(unit, ScrOrderIds.ENTER_NYDUS_CANAL, target, instructionLimit);
}
```

只对虫族 Nydus；宿主运输机、人族/神族运输机都不加。

### 2.14 攻城坦克射程圈

`PkjIdleWorkerPlugin.drawTankRanges()`：

- 遍历本地选中单位，只处理本方 `TERRAN_SIEGE_TANK_TANK_MODE`(5) 和 `TERRAN_SIEGE_TANK_SIEGE_MODE`(30)；
- 坦克本体的 `groundWeapon` 是 `NONE`；武器在炮塔子单位上：坦克形态读 type 6，架起形态读 type 31；
- 未架起坦克：**只有鼠标悬停在 Siege 变形按钮上**才显示；半透明白色细实线圆 `0x80FFFFFF`（1px）= 当前坦克射程（224），淡绿色半透明虚线圆 `0x804CFF88` = 攻城射程（384），鼠标移开即消失；
- 悬停状态由 `ButtonTooltip.build` 写入 `PkjHoverState`（`SIEGE`/`UNSIEGE` action，250ms 超时），插件读取；
- 已架起坦克：**常态显示**攻城射程，只画半透明白色虚线圈（`0x80FFFFFF`），不画实线；
- 射程用 `game.getUnitTargeting().getWeaponMaximumRange(unit, weapon)`，包含升级/修正；
- 画在 `WORLD` 层，仅本地客户端绘制，不发网络；多选坦克时每辆各画一组。

### 2.15 F2 选中全部军队

- `onKeyInput` 识别 `VK_F2`(0x71)，调用 `selectAllArmy()`；
- 从 `UnitPool.getFirstOwnerIndex(local)` 遍历本方单位，最多 `MAX_ARMY_SELECTION = 48`；
- 过滤条件：未死亡、`(status & 65) == 1`（完成且在场上）、非建筑、非 `WORKER`、非 `SUBUNIT`（炮塔/拦截机/金甲虫等）、baseType 不是 Larva/Egg、`UnitPicker.canBeSelected`；
- 收集后通过 `SELECT_121`（0x63）提交整组选择，并用 `respondToSelection(List)` 播放选中语音；
- 只改本地选择，不发额外网络状态；48 是游戏选择上限，避免一次选几千个单位造成卡顿；
- 开局提示新增一行 `F2：选中全部军队`。

### 2.16 Stasis / Lockdown 剩余进度条

`PkjIdleWorkerPlugin.drawStatusCountdowns()`：

- 遍历单位池，读取 `Unit.getStasisTimer()` / `getLockdownTimer()`；
- 在单位上方 `40` 像素画 `40x6` 的进度条，黑色半透明底 `0xC0000000` + 白色细边框；
- 填充宽度 = `40 * timer / 131`，随剩余时间缩短；
- 颜色：Stasis 天蓝 `0xFF4FC3F7`，Lockdown 灰色 `0xFF9E9E9E`；
- 不再显示数字；只有本地客户端绘制，不发网络；
- timer 归零后原技能逻辑清除状态，进度条自动消失。

### 2.17 武器/护甲提示细节

`StatIconTooltipUtils`：

- 武器提示保留原来的名称和“伤害 X(+Y)”；
- 追加 `攻速 X.XX 秒/次（24fps）`：`weapons.getCooldown(weapon) / 24.0`；这是最快游戏速度下的换算，慢速局实际秒数更长；
- 按武器 `damageType` 和单位 `sizeClass` 计算对三种体型的伤害：
  - Explosive(1)：小型 1/2、中型 3/4、大型全额；
  - Concussive(2)：小型全额、中型 1/2、大型 1/4；
  - 其他：全额；
- 倍率与 `UnitDamage.damageMultipliers` 表一致：Explosive 128/192/256，Concussive 256/128/64，Normal 256/256/256；
- 用小数计算（避免 3 的 3/4 被截成 2），并套用游戏最小伤害 `0.5`；
- 三种体型伤害相同 → 只保留原来的单行“伤害”；
- 不同 → 追加 `对轻甲 X  对中甲 Y  对重甲 Z`，最高值用绿色 `char 7` 显示 `Z(+差值)`，结尾 `char 2` 恢复默认色；
- 护甲提示的第一行在护甲名称后追加体型：`（轻甲）/（中甲）/（重甲）`。

SC1 的体型是 small/medium/large，这里按中文习惯显示为轻/中/重甲。

### 2.18 集结点存档持久化

保存时使用 SC4J 存档的 **extension block**（原本写 0）：

- `PkjRally.snapshotArmy` / `snapshotWorkers` 导出虫族兵种集结点和矿标记；
- `ExtensionBlockSection.write` 写 DWORD 长度 + 数据，格式：
  `MAGIC "PKJR"`、`VERSION 1`、army count、每项 `unitIndex/producerType/targetIndex/x/y`、worker count、每项 `unitIndex/producerType`；
- 没有数据时仍写 0，和原版空扩展块一致；
- `read` 先读长度，非 0 时读 section；magic/version 不匹配就丢弃（兼容原生扩展块）；
- 读档时先 `PkjRally.clear(game)`，再按 pool index 恢复；target 不存在/已毁则恢复为地面点；
- 依赖 `UnitPoolSection` 先于 extension block 读取，单位池已经可用。

### 2.19 每帧扫描与可见性

- `PkjIdleWorkerPlugin.frameUnits()` 每帧只扫一次单位池，缓存 `List<Unit>`；
- `drawBaseSaturation` 与 `drawStatusCountdowns` 共用这份列表，不再各扫一遍；
- 状态条（Stasis/Lockdown）只画：
  - 己方单位；
  - 或 `game.getEngineGame().getVisibility().isUnitVisible(player, unit)` 为真的可见敌方；
- 这样不会通过状态条看到雾里/隐形单位的信息。

### 2.20 选中虫族基地提示

- `PkjIdleWorkerPlugin.showZergRallyHint()` 每帧检查 `LocalSelection.getSelectedPoolIndex(0)`；
- 遍历选择槽统计己方 Hatchery/Lair/Hive；
- **只有恰好选中 1 个虫族基地时**才提示；框选 2 个及以上基地不提示；
- 显示成功后 **5 分钟内不再提示**（`ZERG_RALLY_HINT_COOLDOWN_MILLIS`），5 分钟后重新可选；
- 提示文字：`Shift+右键：设置虫族军事单位集结点`，持续 6 秒；
- 只本地显示，不发网络。

---

## 3. 从原始 jar 重建（同版本）

如果只是把当前版本重装到另一台机器，按下面顺序：

1. 复制原始 jar：

```powershell
copy /Y "<SC4J_INSTALL>\mods\scr-pkj.jar.orig-13515" "<SC4J_INSTALL>\mods\scr-pkj.jar"
```

2. 打 `ScrMod` 版本常量（字节替换 `1.23.10.13515` → `1.23.10.11269`）。
3. 编译并替换/新增第 1 节表里的类（源码在工作区）。
4. 把 service 文件加进 jar：

```
META-INF/services/org.fogofwarlabs.sc4j.scr.game.extension.ScrGameExtension
```

5. 启动 SC4J，确认日志有：

```
PkjIdleWorkerPlugin - PKJ IDLE WORKER: plugin created
PkjIdleWorkerPlugin - PKJ IDLE WORKER: startup tips shown
```

6. 按第 4 节逐项测试。

> 更省事的办法：保留当前 `mods\scr-pkj.jar` 作为“成品备份”，换机器直接复制；只在游戏/SC4J 升级时才需要按源码重做。

---

## 4. 升级后的移植步骤

1. **换游戏版本**
   - 先看 MOD 是否还只认旧 build；若新 build 不被支持，改 `ScrMod` 常量或重编译。
   - 新版本可能改 `units.dat` / `Unit` / `UnitCommands` 结构，先跑原版 SC4J 确认能启动。

2. **换 SC4J/MOD 版本**
   - 反编译新 jar 的对应类：
     `javap` 或 Vineflower；
   - 按第 2 节把改动**合并**进新源码，不要直接覆盖旧 class；
   - 重编译后更新 jar，保留旧成品备份。

3. **ASM 补丁**
   - `PatchWheelZoom` 依赖 `GameClientState.isWheelZoom()Z` 和字段 `wheelZoom:Ljava/lang/Boolean;`；
   - `PatchAddonAutoPlace` 依赖 `CommandInput.executeButton` 描述符、`ButtonDefinition.getAction/getActionValue`；
   - 方法签名变了就改这两个 patcher。

4. **必测清单**
   - 启动无 `ClassNotFoundException` / `VerifyError`；
   - 集结点矿/气/地堡/矿采完回退；
   - 虫族双集结点（普通 vs Shift）；
   - `~` 轮选、语音、命令真的能下达；
   - 滚轮缩放；
   - 三族按钮描述、无裁行；
   - 附属建筑自动放置 + 被挡回退；
   - 多单位指向性技能只放一次。

---


## 5. 备份

公开仓库不包含任何备份 jar、旧 runtime 或私人目录。开发者应自行保留本地备份，并在发布前确认不把备份提交到 git。
