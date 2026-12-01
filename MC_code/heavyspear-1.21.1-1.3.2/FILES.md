# Heavy Spear 1.3.2 完整文件清单

本清单对应交付的 **完整源码包** + **已编译成品 jar**。  
源码包包含所有未打包的 `.java`、`.json`、`.png`、Gradle 配置、构建脚本和说明文档。

## 根目录

| 文件 | 说明 |
| --- | --- |
| `build.gradle` | ModDevGradle 构建脚本；NeoForge 21.1.249、Java 21、`compileOnly` VanillaBackport |
| `settings.gradle` | Gradle 插件仓库与项目名 |
| `gradle.properties` | Gradle 内存 / 并行参数 |
| `gradlew` / `gradlew.bat` | Gradle Wrapper 启动脚本（Gradle 8.10.2） |
| `gradle/wrapper/gradle-wrapper.jar` | Gradle Wrapper JAR |
| `gradle/wrapper/gradle-wrapper.properties` | Wrapper 分发地址 |
| `README.md` | 中文安装、合成、属性、成就、附魔、构建与排查说明 |
| `FILES.md` | 本文件清单 |
| `CHANGELOG.md` | 版本变更记录 |
| `LICENSE` | MIT 许可证 |
| `.gitignore` | 构建产物 / 本机依赖忽略规则 |
| `SHA256SUMS.txt` | 成品 jar 的 SHA-256 校验值 |
| `build/libs/heavyspear-1.21.1-1.3.2.jar` | 可直接安装的成品模组 |

## Java 源码

根目录：`src/main/java/com/heavyspear/`

| 文件 | 说明 |
| --- | --- |
| `HeavySpear.java` | 模组入口：注册物品/效果、创造模式标签页、坠落与重盾事件 |
| `client/HeavySpearClient.java` | 客户端初始化：注册手持/盾牌渲染器、格挡属性 |
| `client/HeavySpearRenderer.java` | GUI 使用原 16×16 图标，第一/第三人称切换为长杆手持模型 |
| `client/HeavyShieldRenderer.java` | 用原版盾牌模型 + 灰钢贴图渲染重盾 |
| `event/HeavySpearCombatEvents.java` | 在 `LivingIncomingDamageEvent` 中按坠落距离追加密度/猛击伤害 |
| `event/HeavyShieldEvents.java` | 重盾落地粒子/范围伤害/“僵直”，以及受击时 3 格范围击飞 |
| `effect/StunEffect.java` | “僵直”效果：移动/攻击归零，停止寻路与目标 |
| `item/HeavyShieldItem.java` | 继承 `ShieldItem`，显式声明格挡能力 |
| `item/HeavySpearItem.java` | 继承 VanillaBackport `SpearItem`；落地猛击、击退、修复材料、tooltip |
| `item/HeavySpearTier.java` | 下界合金级 `Tier`：2031 耐久、+7 攻击伤害、15 附魔能力、下界合金锭修复 |
| `registry/ModItems.java` | 注册重矛、重盾、沉重模板 |
| `registry/ModMobEffects.java` | 注册 `heavyspear:stun` 效果 |

## 资源文件

根目录：`src/main/resources/`

| 文件 | 说明 |
| --- | --- |
| `META-INF/neoforge.mods.toml` | NeoForge 元数据：modId `heavyspear`，依赖 `vanillabackport`，版本占位符 `${version}` |
| `icon.png` | 128×128 模组图标（灰色重矛） |
| `assets/heavyspear/lang/en_us.json` | 英文名称、模板与成就文本 |
| `assets/heavyspear/lang/zh_cn.json` | 中文名称、模板与成就文本 |
| `assets/heavyspear/models/item/heavy_spear.json` | 物品栏图标模型（原版 `item/handheld`） |
| `assets/heavyspear/models/item/heavy_spear_in_hand.json` | 手持长杆模型（原版 `item/spear_in_hand` 姿势） |
| `assets/heavyspear/models/item/heavy_shield.json` | 重盾普通模型（`builtin/entity`，含 blocking override） |
| `assets/heavyspear/models/item/heavy_shield_blocking.json` | 重盾格挡模型 |
| `assets/heavyspear/models/item/heavy_template.json` | 沉重模板物品模型 |
| `assets/heavyspear/textures/item/heavy_spear.png` | 16×16 物品栏灰钢重矛贴图 |
| `assets/heavyspear/textures/item/heavy_spear_in_hand.png` | 32×32 手持长杆贴图（头部原尺寸，杆子加长） |
| `assets/heavyspear/textures/entity/heavy_shield_base.png` | 64×64 重盾灰钢盾面贴图 |
| `assets/heavyspear/textures/mob_effect/stun.png` | 18×18 “僵直”效果图标 |
| `assets/heavyspear/textures/item/heavy_template.png` | 16×16 沉重模板贴图 |

## 数据包

根目录：`src/main/resources/data/`

### 重矛自己的数据

| 文件 | 说明 |
| --- | --- |
| `heavyspear/recipe/heavy_spear.json` | 锻造台配方：沉重模板 + 下界合金长矛 + 沉重核心 → 重矛 |
| `heavyspear/recipe/heavy_shield.json` | 重盾配方：6 木板 + 沉重核心（替代原版盾牌的铁锭） |
| `heavyspear/advancement/recipes/combat/heavy_spear.json` | 拿到沉重模板或下界合金长矛时解锁配方 |
| `heavyspear/advancement/recipes/combat/heavy_shield.json` | 拿到沉重核心时解锁重盾配方 |
| `heavyspear/advancement/too_heavy.json` | 成就“过于沉重”：获得沉重核心 |
| `heavyspear/advancement/damocles_spear.json` | 挑战成就“悬在头上的达摩克利斯之矛”：用重矛一次造成 50 颗心伤害 |
| `heavyspear/advancement/heavy_shield_slam.json` | 成就“泰山压顶”：用重盾落地猛击命中生物 |
| `heavyspear/loot_table/inject/heavy_template.json` | 沉重模板的 12% 掉落注入表 |
| `heavyspear/loot_modifiers/heavy_template_ominous_vault.json` | 注入不详宝库 `reward_ominous_unique` |
| `heavyspear/loot_modifiers/heavy_template_ominous_spawner.json` | 注入不详试炼刷怪笼 `spawners/ominous/trial_chamber/key` |

### 追加到原版/前置模组的物品标签

| 文件 | 作用 |
| --- | --- |
| `minecraft/tags/item/spears.json` | 让重矛被识别为长矛（VanillaBackport 的蓄力/长矛逻辑） |
| `minecraft/tags/item/lunge_enchantable.json` | 让重矛能附 `lunge`（突刺） |
| `minecraft/tags/item/enchantable/mace.json` | 让重矛能附密度、破甲、风爆 |
| `minecraft/tags/item/enchantable/fire_aspect.json` | 让重矛能附火焰附加（重锤也支持） |
| `minecraft/tags/item/enchantable/weapon.json` | 通用武器附魔 |
| `minecraft/tags/item/enchantable/sword.json` | 让附魔台把锋利视为可选项 |
| `minecraft/tags/item/enchantable/sharp_weapon.json` | 锋利/亡灵杀手/节肢杀手 |
| `minecraft/tags/item/enchantable/durability.json` | 耐久/经验修补（重矛 + 重盾） |

### NeoForge 全局战利品修改器入口

| 文件 | 说明 |
| --- | --- |
| `neoforge/loot_modifiers/global_loot_modifiers.json` | 注册上面两个沉重模板掉落注入 |

> 所有标签文件都是 `"replace": false`，只追加重矛，不会覆盖原版或其它模组的条目。

## 构建辅助

根目录：`tools/`

| 文件 | 说明 |
| --- | --- |
| `build-offline.ps1` | 离线构建：JDK 21 `javac` + `jar`，本机已跑通 |
| `classpath.txt` | 本机 NeoForge 21.1.249 + VanillaBackport 的编译类路径（一行） |
| `make_textures.py` | 生成重矛、沉重模板贴图与图标（Pillow） |
| `README.md` | 两种构建方式、classpath 生成方式与踩坑说明 |

## 本机依赖目录

| 路径 | 说明 |
| --- | --- |
| `libs/README.md` | 说明把 VanillaBackport / Platform jar 放在这里用于编译 |
| `libs/VanillaBackport-neoforge-1.2.21.1-1.2.2.jar` | **仅本机编译用，不随源码包分发**（第三方模组，版权归其作者） |
| `libs/Platform-neoforge-1.21.1-1.4.2.jar` | **仅本机编译用，不随源码包分发**（客户端渲染器 API） |

## 不包含的中间产物

以下目录是构建缓存，不属于源码，也不在源码包内：

- `build/classes/`
- `build/staging/`
- `build/tmp/`
- `.gradle/`
- `testserver/`（曾用于尝试安装测试服务端，已删除）
