# libs/

编译期依赖目录。

把 **VanillaBackport** 和它依赖的 **Platform** 的 NeoForge 1.21.1 jar 放在这里：

```text
libs/VanillaBackport-neoforge-1.2.21.1-1.2.2.jar
libs/Platform-neoforge-1.21.1-1.4.2.jar
```

用途：

- `build.gradle` 的 `compileOnly files(...)` 需要 VanillaBackport 来编译 `HeavySpearItem extends SpearItem`；
- 客户端手持模型渲染器需要 Platform 的 `ItemRendererRegistry` API；
- `tools/build-offline.ps1` 的 `classpath.txt` 也指向这两个 jar；
- `tools/make_textures.py` 从 VanillaBackport 里读取原版下界合金长矛贴图。
