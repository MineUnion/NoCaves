# NoCaves — Minecraft 26.1.2 移植说明

上游：[Myitian/NoCaves](https://github.com/Myitian/NoCaves)，基线分支 `26`（对应 MC 26.1）。
本仓库目标：同一套源码在 **Minecraft 26.1.2** 上编译并产出 Fabric / Forge / NeoForge 通用 JAR。

## 1. 版本矩阵变更

| 项目 | 上游 `26` 分支（MC 26.1） | 本仓库（MC 26.1.2） | 说明 |
| --- | --- | --- | --- |
| `minecraft_version` | `26.1` | `26.1.2` | Mojang 官方 release，2026-04-09 |
| `version_id`（产物后缀） | `26` | `26.1.2` | 产物名 `no_caves-0.6.1-mc-26.1.2` |
| `mod_version` | `0.6` | `0.6.1` | 移植小版本号 |
| Fabric 版本声明 | `>=26.1-pre-1` | `>=26.1.2` | `fabric.mod.json` 的 `depends.minecraft` |
| Forge 版本声明 | `[26.1,)` | `[26.1.2,)` | `META-INF/mods.toml` |
| NeoForge 版本声明 | `[26.1,)` | `[26.1.2,)` | `META-INF/neoforge.mods.toml` |
| `fabric_loader_version` | `0.18.5` | `0.19.5` | 26.1.2 同期 Fabric API 要求的 loader 线 |
| `fabric_api_version` | `0.144.3+26.1` | `0.155.3+26.1.2` | 该 MC 版本最新 Fabric API |
| `neoforge_version` | `26.1.0.5-beta` | `26.1.2.125` | 26.1.2 的最新 NeoForge 构建 |
| `neoforge_fml_version` | `11.0.2` | `11.0.15` | 与 NeoForge `26.1.2.125` 的 POM 依赖一致 |
| `forge_version` | `1.21.11-61.1.3` | `26.1.2-64.1.6` | `javafmllanguage` / `fmlloader` 提供 Forge `@Mod` 编译类 |
| `mod_menu_version` | `18.0.0-alpha.8` | `18.0.2` | ModMenu 18.x 线对应 MC 26.1（含 26.1.2） |
| `cloth_config_version` | `26.1.154` | `26.1.154` | 未变，26.1.x 线通用 |
| Gradle / Loom / JDK | 9.2.1 / Loom `1.15-SNAPSHOT` / Java 25 | 同左 | 26.x 用 Java 25（`options.release = 25`） |

> 上游 Forge 依赖停留在 `1.21.11-61.1.3`，是因为编写 `26` 分支时 Forge 尚未发布 26.1 线。
> Forge 现已发布 `26.1.2-64.x`，本仓库改为对齐版本，避免用旧 FML 的 `@Mod` 编译新版本模组。

## 2. 为什么 Java 源码一行都不用改

`26.1 → 26.1.2` 是补丁版本。本模组只触碰以下 Mojang 类，逐一比对两个官方 client jar
（`client.jar`，10682 个 class / 30675 个条目）后确认**字段/方法集合完全一致，无新增、无删除、无签名变更**：

```
BiomeGenerationSettings        identical   （carvers / features / boneMealFeatures / featureSet 四个字段都在）
MappedRegistry                 identical   （register(ResourceKey, Object, RegistrationInfo) 签名不变）
NoiseRouter                    identical   （finalDensity 字段不变）
NoiseGeneratorSettings         identical
DensityFunction                identical
DensityFunctions$Clamp         identical
DensityFunctions$Marker        identical
DensityFunctions$MulOrAdd      identical
DensityFunctions$WeirdScaledSampler identical
DensityFunctions$BlendDensity  identical
DensityFunctions$RangeChoice   identical
DensityFunctions$TwoArgumentSimpleFunction identical
ConfiguredWorldCarver          identical
PlacedFeature                  identical
FeatureTags / Identifier / Registries / HolderSet / Biome  identical

zip entries: 26.1=30675  26.1.2=30675  added=0  removed=0（class 均为 10682）
```

因此 Mixin 目标（`MappedRegistry#register`、`BiomeGenerationSettings` 访问器）与
AccessWidener 条目（`NoiseRouter.finalDensity`、`DensityFunctions$*` 及若干构造器）在 26.1.2 上全部有效，
编译器与 Loom 的 `validateAccessWidener` 也确认通过。

## 3. 实际改动清单

```
gradle.properties                         版本矩阵（见上表）
.github/workflows/build.yml               CI 重写：缓存 / 手动触发 / 产物整理 / tag Release
README.md                                 仓库定位与 CI 说明
PORTING.md                                本文档
build.gradle                              新增 fabricJar 任务（Fabric-only 产物），其余未改
settings.gradle                           未改
src/main/java/**                          未改
src/main/resources/**                     未改（AW、mixin 配置、mods.toml 模板均沿用）
```

三个 loader 的元数据（`fabric.mod.json`、`mods.toml`、`neoforge.mods.toml`）通过 `processResources`
的占位符注入，改 `gradle.properties` 即可，无需手工编辑模板。

## 3.1 Fabric-only 产物

上游 26+ 采用「一个 JAR 适配三端」，因此通用 JAR 本身就能装在 Fabric 上（`fabric.mod.json`、
AccessWidener、mixin 配置、Fabric 入口点都在）。为只玩 Fabric 的场景额外产出
`no_caves-<ver>-mc-26.1.2-fabric.jar`（`gradle.properties` 不变，纯打包裁剪）：

| 处理 | 内容 |
| --- | --- |
| 保留 | `fabric.mod.json`、`no_caves.accesswidener`、`no_caves-common.mixins.json`、`pack.*`、`assets/**`、其余全部 class |
| 删除 | `META-INF/mods.toml`、`META-INF/neoforge.mods.toml`、`META-INF/accesstransformer.cfg`、`META-INF/services/**` |
| 删除 | `net/myitian/no_caves/forge/**`、`net/myitian/no_caves/neoforge/**`（只被 Forge/NeoForge 加载器调用的入口类） |

Fabric 端运行时依赖：仅 fabric-loader；`modmenu` / `cloth-config` 为可选（`suggests`），
缺失时模组仍加载，只是没有配置界面。

## 3.2 移除地物降频（0.7.4）

0.7.0~0.7.3 曾对主世界树木做「降频」（给 33 个 `placed_feature` 前置 `RarityFilter`，默认 1/3 频率）。
该功能已整体移除，**树木生成恢复为原版**：

| 移除项 | 说明 |
| --- | --- |
| `RegistryValuePreprocessor` 的 `PLACED_FEATURE` 分支 | 不再替换 `placed_feature` 注册值 |
| `thinFeature()` | 不再改写 placement 链 |
| 配置键 `enableFeatureThinning` / `featureThinningPatterns` / `featureThinningRarity` | 不再读取、不再写出 |
| Cloth 配置界面三项 / `thinnedPlacedFeatures` 计数器 | 一并删除 |

旧 `config/no_caves.json` 里残留的上述键会被 `ConfigCodec.deserialize` 的 `skipValue()` 忽略，不会报错；
也可以手动删掉这几项。地物过滤器（`disabledFeaturePatterns`）与雕刻器过滤不受影响。

## 4. 构建与验证方式

**本地不执行任何 `gradlew` 命令**（本机不装依赖、不产出 `build/`、`~/.gradle` 不入库）。
所有编译由 GitHub Actions（`ubuntu-24.04` + Microsoft JDK 25）完成：

1. `checkout` → `gradle/actions/wrapper-validation` 校验 wrapper JAR
2. `setup-java` (25) + `gradle/actions/setup-gradle`（读写 Gradle 缓存）
3. 从 `gradle.properties` 读取目标版本，写入 Job Summary
4. `./gradlew build --stacktrace --no-daemon`（`assemble` 依赖 `fabricJar`，一次构建出通用 JAR 与 Fabric-only JAR）
5. `verify fabric jar`：断言 Fabric 包内含 `fabric.mod.json` / `no_caves.accesswidener` /
   `no_caves-common.mixins.json`，且**不含** `META-INF/mods.toml`、`META-INF/neoforge.mods.toml`
6. 始终执行产物收集：`build/libs` 清单 + SHA-256 写入 Job Summary
7. `upload-artifact` 上传 `no_caves-<ver>-mc-26.1.2`（通用 JAR + Fabric JAR + sources-jar）
8. tag `v*` 时额外 job：下载产物 → 创建 / 更新 Release 并附全部 JAR

验证覆盖范围（如实说明）：

- ✅ 编译期：全部 28 个 Java 源文件、Cloth Config 配置界面、ModMenu 集成均以 26.1.2 的
  Mojang/NeoForge/Forge/Fabric API/Cloth/ModMenu 依赖编译通过
- ✅ AccessWidener → AccessTransformer 转换任务 `aw2at` 正常产出 `META-INF/accesstransformer.cfg`
- ✅ `validateAccessWidener` 通过（AW 条目在 26.1.2 jar 中全部命中）
- ✅ 产物元数据自检：`fabric.mod.json` `depends.minecraft=>=26.1.2`、`neoforge.mods.toml` `[26.1.2,)`
- ⚠️ 未覆盖：游戏内运行期验证（Mixin 应用、世界生成实机效果）。CI 为无显示环境，
  未运行 client/server 实测；如需该级别验证，需要在真实客户端加载并对同一 seed 比对洞穴生成结果。

## 5. 复现

```bash
git clone git@github.com:chenxuan999/NoCaves-26.1.2.git
cd NoCaves-26.1.2
# 不要本地 build，直接推分支 / 打 tag，让 CI 编译
git tag v0.7.4-26.1.2 && git push origin v0.7.4-26.1.2
```
