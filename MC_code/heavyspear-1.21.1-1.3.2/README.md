# 重矛（Heavy Spear）

> Minecraft **1.21.1** / **NeoForge** / 依赖 **VanillaBackport** 的长矛扩展  
> 一把同时吃“重锤附魔”和“长矛附魔”的下界合金重矛。

![重矛图标](src/main/resources/icon.png)

![重矛贴图](src/main/resources/assets/heavyspear/textures/item/heavy_spear.png)

---

## 0. 先说结论

- 新增武器 **重矛**（`heavyspear:heavy_spear`）。
- 保留 VanillaBackport 长矛的 **4.5 格攻击距离、蓄力突刺、`lunge`（突刺）附魔**。
- 同时接受重锤的 **密度（Density）、破甲（Breach）、风爆（Wind Burst）**，并保留重锤的 **落地猛击**、范围击退、落地伤害加成。
- 新增 **沉重模板**（`heavyspear:heavy_template`），重矛改为在 **锻造台** 上合成。
- 新增 **重盾**（`heavyspear:heavy_shield`）：像盾牌一样格挡，落地时触发重锤粒子、范围伤害和“僵直”。
- 新增三个成就：**“过于沉重”**、挑战成就 **“悬在头上的达摩克利斯之矛”**，以及重盾成就 **“泰山压顶”**。
- 贴图以原版 16×16 物品栏长矛为底，重绘成重锤的灰钢色；物品栏图标保持原样，手持使用单独的 32×32 长杆模型（头部尺寸不变，只延长杆子）。

> 本模组针对的是你整合包里 **VanillaBackport 1.2.x** 提供的长矛与 `minecraft:lunge` 附魔。  
> 如果你说的“长矛”其实是另一个模组的物品，兼容方式见 [§8](#8-如果长矛来自另一个-mod)。

---

## 1. 版本要求

| 项目 | 要求 |
| --- | --- |
| Minecraft | **1.21.1** |
| 加载器 | **NeoForge 21.1.x**（构建基线 21.1.249；你整合包是 21.1.262，兼容） |
| Java | **21** |
| 前置模组 | **VanillaBackport 1.2.2 – 1.2.x**（提供 `minecraft:spears`、`netherite_spear`、`lunge`） |
| 前置模组的前置 | VanillaBackport 自己要求 **Platform 1.4+**；|
| 环境 | 客户端 + 服务端都可安装；纯服务端也能正常注册物品与附魔 |

---

## 2. 安装

1. 把 `heavyspear-1.21.1-1.3.2.jar` 放进 `mods/`。
2. 确认 `mods/` 里已经有 `VanillaBackport-neoforge-1.2.21.1-1.2.2.jar` 和 `Platform-neoforge-1.21.1-1.4.2.jar`。
3. 启动游戏。物品会出现在 **创造模式 → 战斗**（重矛、重盾）和 **创造模式 → 原料**（沉重模板）标签页。
4. 旧版 1.0.1 的成品重矛仍然可用；但 **1.3.2 的新配方需要沉重模板**，不能再用工作台旧配方合成。

> 这是 NeoForge 模组，不是数据包；只放 `data/` 或 `assets/` 到存档的 `datapacks/` 里不会注册物品。

---

## 3. 合成

### 3.1 锻造台配方

```
模板：沉重模板
底材：下界合金长矛
附加：沉重核心
结果：重矛
```

- 必须使用 **锻造台**，不是工作台。
- 消耗 1 个沉重模板 + 1 把下界合金长矛 + 1 个沉重核心。
- 锻造台会**保留底材（下界合金长矛）上的附魔**，例如锋利、耐久、经验修补。
- 配方文件：`src/main/resources/data/heavyspear/recipe/heavy_spear.json`。

### 3.2 沉重模板的获取

沉重模板通过 **试炼之地** 的以下来源获得：

| 来源 | 战利品表 | 概率 |
| --- | --- | --- |
| **不详试炼刷怪笼** | `minecraft:spawners/ominous/trial_chamber/key` | 12% |
| **不详宝库** | `minecraft:chests/trial_chambers/reward_ominous_unique` | 12% |

沉重核心在不详宝库的 `reward_ominous_unique` 中权重为 1/10（约 10%），所以沉重模板的 12% **略高一点点**，但仍然是额外掉落，不会替换沉重核心。

> 这两条是通过 NeoForge 全局战利品修改器追加的，不覆盖原版战利品表，也不影响其它模组。

### 3.3 重盾配方

把原版盾牌配方里的铁锭替换为 **沉重核心**：

```
W H W
W W W
  W
```

`W` = 任意木板（`#minecraft:planks`），`H` = 沉重核心。  
产出 `heavyspear:heavy_shield`（重盾）。

---

## 4. 属性

| 属性 | 数值 | 说明 |
| --- | --- | --- |
| 攻击伤害 | **8**（1 基础 + 7 武器） | 高于下界合金长矛；重锤为 6 |
| 攻击速度 | **0.74**（1 / 1.35 秒） | 比普通长矛慢，比重锤快 |
| 耐久 | **2031** | 下界合金级 |
| 附魔能力 | **15** | 与重锤相同，附魔不吃亏 |
| 攻击距离 | **4.5 格** | 继承 VanillaBackport 长矛的 `ATTACK_RANGE` 组件 |
| 防火 | 是 | 下界合金物品 |
| 修复材料 | 下界合金锭 / 风弹 | 两种都可以 |
| 稀有度 | RARE | 物品名淡蓝色 |

> 数值都在 `HeavySpearTier` 与 `HeavySpearItem` 的构造参数里，改起来很直观。  
> “攻击伤害 8”是主手面板值；实际伤害还会叠加附魔、蓄力突刺、落地猛击。

### 4.1 重盾

| 属性 | 数值 |
| --- | --- |
| 耐久 | **672**（原版盾牌的 2 倍） |
| 格挡 | 和原版盾牌一样，右键举起后格挡正面伤害 |
| 修复 | 木板（沿用盾牌） |
| 外观 | 原版盾牌轮廓，重锤灰钢色 |

- **落地猛击**：手持重盾（主手或副手）从 **> 1.5 格** 高度落地时触发。
  - 播放重锤的 `MACE_SMASH_GROUND` 音效与 `2013` 落地粒子（以玩家脚下的实体方块为粒子位置）。
  - 对落点周围 **3.5 格**、且位于玩家下方/脚边的生物造成伤害。
  - 受到伤害但没有死亡的生物会获得 **“僵直”** 效果：移动速度、攻击伤害归零，并停止寻路和当前目标，持续约 2–5 秒（随坠落高度增加）。
- **受击反推**：持有重盾时受到攻击，会把 **3 格**范围内的生物向外击飞，冷却 0.5 秒。

> 手持即可触发，不需要正在格挡；格挡本身仍使用原版盾牌机制。

---

## 5. 成就

| 成就 | 类型 | 触发条件 |
| --- | --- | --- |
| **过于沉重** | 普通成就 | 获得一个沉重核心 |
| **悬在头上的达摩克利斯之矛** | **挑战成就（最高）** | 使用重矛在**一次攻击**中造成 **50 颗心（100 点）** 伤害 |
| **泰山压顶** | 普通成就 | 用重盾的落地猛击命中一个生物 |

- 成就位于 **冒险** 标签页；“达摩克利斯之矛”和“泰山压顶”都以“过于沉重”为前置。
- “50 颗心”按实际造成的伤害计算，重矛的落地猛击、密度附魔、暴击都可以帮助达成。
- 成就文件：
  - `src/main/resources/data/heavyspear/advancement/too_heavy.json`
  - `src/main/resources/data/heavyspear/advancement/damocles_spear.json`
  - `src/main/resources/data/heavyspear/advancement/heavy_shield_slam.json`

---

## 6. 附魔兼容

### 6.1 能上的附魔

| 附魔 | 来源 | 是否生效 |
| --- | --- | --- |
| 密度 Density | 重锤 | ✅ 落地猛击的每格坠落伤害 |
| 破甲 Breach | 重锤 | ✅ 降低目标护甲效果 |
| 风爆 Wind Burst | 重锤 | ✅ 落地攻击时触发风爆 |
| 火焰附加 Fire Aspect | 重锤 | ✅ 命中点燃 |
| 耐久 / 经验修补 | 通用 | ✅ |
| 突刺 Lunge | VanillaBackport 长矛 | ✅ 长矛蓄力突刺的后续效果 |
| 锋利 / 亡灵杀手 / 节肢杀手 | 重矛已加入 `#enchantable/sword` 和 `#enchantable/sharp_weapon` | ✅ 附魔台、铁砧、附魔书都可正常获得和生效 |
| 消失诅咒 | 通用 | ✅（不想要可以附） |

### 6.2 不能同时存在

`密度`、`破甲`、`锋利`、`亡灵杀手`、`节肢杀手` 在 1.21.1 里共用 `#minecraft:exclusive_set/damage` 互斥组。  
所以“兼容”指的是**都可以附、都可以通过附魔台/铁砧/附魔书打上去**，不是“五个同时叠在一把武器上”。

### 6.3 两个旧 BUG 的修复说明

- **密度不生效**：VanillaBackport 的长矛使用自定义突刺攻击，不调用 `Item#getAttackDamageBonus`，所以原来复制到 `HeavySpearItem` 的密度逻辑不会执行。1.3.2 改为在 `LivingIncomingDamageEvent` 中按坠落距离追加伤害，并读取 `smash_damage_per_fallen_block`，因此高度不同现在会有不同伤害。
- **锋利不加伤害**：重矛现在加入 `#minecraft:enchantable/sword`，使附魔台把锋利视为可选项；同时锻造台配方会保留底材下界合金长矛的附魔。请确认锋利确实附在**重矛本身**上（旧版工作台配方会丢失底材附魔）。

---

## 7. 代码结构

```
com.heavyspear
├── HeavySpear.java                  模组入口、创造模式标签页、事件注册
├── client
│   ├── HeavySpearClient.java        客户端渲染器/格挡属性注册
│   ├── HeavySpearRenderer.java      重矛 GUI/手持模型切换
│   └── HeavyShieldRenderer.java     重盾盾牌模型渲染
├── effect
│   └── StunEffect.java              “僵直”效果
├── event
│   ├── HeavySpearCombatEvents.java  按坠落距离追加密度伤害
│   └── HeavyShieldEvents.java       重盾落地猛击/范围伤害/僵直
├── item
│   ├── HeavySpearItem.java          长矛行为 + 重锤猛击/击退
│   ├── HeavyShieldItem.java         盾牌格挡
│   └── HeavySpearTier.java          下界合金级材料，攻击伤害 +7
└── registry
    ├── ModItems.java                注册重矛、重盾、沉重模板
    └── ModMobEffects.java           注册“僵直”效果
```

关键点：

1. `HeavySpearItem extends SpearItem`，直接获得 VanillaBackport 的长矛蓄力、攻击距离、`lunge` 接口；
2. 坠落伤害改由事件追加，避免与长矛自定义攻击路径冲突；
3. 物品标签负责“哪些附魔能上”，Java 只负责“附魔效果真的生效”；
4. 没有 Mixin，不需要 `mixins.json`；不会和别的模组抢类。

---

## 8. 如果长矛来自另一个 Mod

当前实现绑定的是 **VanillaBackport**：

- 物品类继承 `com.blackgear.vanillabackport.common.level.items.spear.SpearItem`；
- 配方使用 `minecraft:netherite_spear`；
- 附魔标签使用 `minecraft:lunge_enchantable`。

如果你实际用的是另一个长矛 Mod（例如只有 `cnb:cactem_spear` 那种），需要改三处：

1. `build.gradle` 的 `compileOnly` 换成那个 Mod 的 jar；
2. `HeavySpearItem` 的父类换成那个 Mod 的长矛类（或改为自己实现长矛组件）；
3. 数据包标签改成那个 Mod 用来控制“长矛附魔”的 tag/`supported_items`。

如果你的整合包里其实有多把长矛、但只有 VanillaBackport 提供“长矛附魔”，那现在这版就是对的。

---

## 9. 从源码构建

### 方式 A：Gradle（推荐，需联网）

要求 JDK 21。VanillaBackport 和 Platform 的 jar 不随本仓库分发，先放到 `libs/`：

```text
libs/VanillaBackport-neoforge-1.2.21.1-1.2.2.jar
libs/Platform-neoforge-1.21.1-1.4.2.jar
```

然后：

```bat
gradlew.bat build
```

产物：`build/libs/heavyspear-1.21.1-1.3.2.jar`。  
如果 jar 放在别处，也可以：

```bat
gradlew.bat build -PvanillabackportJar="D:\path\to\VanillaBackport-neoforge-1.2.21.1-1.2.2.jar"
```

### 方式 B：离线 javac（本机已验证）

```powershell
powershell -ExecutionPolicy Bypass -File tools\build-offline.ps1 -Version 1.3.2
```

`tools/classpath.txt` 是**本机**的编译类路径（NeoForge 21.1.249 + VanillaBackport）；换机器需要重新生成，详见 `tools/README.md`。  
这条路径不需要 Gradle 下载，但要求本机已有对应的 NeoForge 缓存。

### 方式 C：直接使用成品

`build/libs/heavyspear-1.21.1-1.3.2.jar` 就是已经编译好的模组，复制到 `mods/` 即可。

---

## 10. 文件清单

完整清单见 [FILES.md](FILES.md)，包括所有**未打包的源码、资源、数据包、构建脚本和成品 jar**。

> `libs/` 下的 VanillaBackport jar 只用于编译，**不随源码包分发**；它属于 VanillaBackport 作者，请从你的整合包/官方发布页获取。

---

## 11. 测试状态与注意事项

- 已用 JDK 21 对 NeoForge 21.1.249 + VanillaBackport 1.2.2 完整编译，jar 结构、TOML、JSON 均已检查。
- 未在本机启动 384 个 Mod 的完整客户端做游戏内实测；首次使用建议：
  1. 备份存档；
  2. 先在创造模式测试锻造台配方、沉重模板掉落、两个成就和落地猛击；
  3. 如果崩溃，把 `logs/latest.log` 发我，重点看 `heavyspear` 与 `vanillabackport` 相关行。
- 重矛的“落地猛击”只在**下落高度 > 1.5 格**时触发（与原版重锤一致），不是普通攻击每次都触发。
- 重矛的蓄力突刺与重锤猛击是两套攻击方式：普通左键是长矛/重锤混合攻击，右键蓄力是长矛突刺。

---

## 12. 许可

本模组代码与贴图：MIT（见 [LICENSE](LICENSE)）。  
VanillaBackport、Minecraft、NeoForge 的版权与许可归各自作者所有；本项目不包含它们的代码或资源。
