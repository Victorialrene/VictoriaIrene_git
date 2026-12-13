# Rhodes Terminal（仿明日方舟干员终端）— Minecraft 1.21.1 / NeoForge 21.1

## 运行
1. 安装 JDK 21，用 IntelliJ IDEA 打开本文件夹（会自动导入 Gradle）。
2. 运行 `./gradlew runClient`（Windows：`gradlew.bat runClient`）。
3. 进世界后按 **O**（可在「控制 → 罗德岛终端」里改键）。
4. 打包：`./gradlew build`，jar 在 `build/libs/`。服务端和客户端都要装。

## 流程
按键 → BIOS 自检画面（每次都有，向服务端查询账户）
  → 没有账户：注册页（代号 + 8 个内置头像）→ 主界面
  → 已有账户：直接进主界面

## 代码结构
```
com.rhodesterminal
├─ RhodesTerminal.java            主类：注册网络包、登录时同步账户
├─ account/
│  ├─ TerminalAccount.java        账户记录 + 名字/头像校验
│  └─ AccountData.java            SavedData，存档 data/rhodesterminal_accounts.dat
├─ network/                       Request(C2S) / Register(C2S) / Sync(S2C) + 服务端处理
└─ client/
   ├─ RhodesTerminalClient.java   按键注册与打开、退出世界清缓存
   ├─ ClientAccount.java          客户端账户缓存
   ├─ ClientPayloadHandler.java   接收同步并通知当前界面
   ├─ render/FlowGrid.java        淡灰背景 + 透视水流网格（调参都在文件顶部常量）
   ├─ render/Avatars.java         代码绘制的 8 个像素头像
   ├─ render/Ui.java              圆角矩形、圆、缓动等工具
   └─ screen/                     BootScreen / RegisterScreen / FeedScreen
```

## 常用调整
- 网格流速 / 密度 / 透明度：`FlowGrid` 顶部的 `FLOW_SPEED`、`SPACING`、`ROWS`、`MAX_ALPHA`
- 波形：`FlowGrid.wave()`
- 自检文字与时序：`BootScreen.render()`（时间单位毫秒）
- 默认按键：`RhodesTerminalClient.OPEN_TERMINAL`
