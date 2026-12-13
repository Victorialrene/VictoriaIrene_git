# Rhodes Terminal 2.0（服务器版）— Minecraft 1.21.1 / NeoForge 21.1

仿明日方舟 RICC（Rhodes Island Communication Channel）的服务器社区动态：
发动态（文字 + 本地图片）、评论、点赞、自定义头像、随时改名。服务器上所有人都能看到。

## 安装
- **服务端和客户端都要装同一个 jar**（不需要任何前置模组）。
- 打包：`./gradlew build`（Windows：`gradlew.bat build`），jar 在 `build/libs/`。
- 开发调试：`./gradlew runClient` / `./gradlew runServer`。
- 进游戏按 **O** 打开终端（可在「控制 → 罗德岛终端」里改键）。

## 服务端数据文件夹
所有数据都是普通文件，位于 `<存档>/rhodesterminal/`（专用服务端一般是 `world/rhodesterminal/`）：

```
rhodesterminal/
├─ README.txt         文件说明
├─ config.json        配置（见下）
├─ profiles.json      玩家档案：UUID → 名字 / 头像哈希 / MC 用户名
├─ posts/<id>.json    每条动态一个文件：正文、图片哈希、点赞、全部评论
└─ images/<sha1>.png|jpg  上传的图片和头像（按内容哈希去重）
```

- 备份 = 复制整个文件夹；删除某条动态 = 删掉对应的 json。
- 手动改完文件后执行 `/rhodesterminal reload`（OP 3 级）重新加载并推送给所有在线玩家。
- `/rhodesterminal cleanimages` 删除没被任何动态/头像引用的图片；`/rhodesterminal stats` 查看统计。
- 旧版（1.0）存档里的账户名字会在第一次启动时自动导入。

### config.json
| 字段 | 默认 | 说明 |
|---|---|---|
| maxImageBytes | 3145728 | 单张图片上限（字节），客户端会先自动压缩到这个大小以内 |
| maxImagesPerPost | 4 | 每条动态最多几张图（硬上限 9） |
| maxPostChars / maxCommentChars | 800 / 200 | 正文 / 评论字数 |
| maxCommentsPerPost | 500 | 每条动态的评论上限 |
| feedLimit | 200 | 下发给客户端的最近动态条数 |
| postCooldownSeconds / commentCooldownSeconds | 10 / 2 | 冷却时间 |
| uploadsPer10Minutes | 40 | 每人每 10 分钟最多上传几张图 |
| downloadBytesPerTick | 200000 | 每个玩家每 tick 下发的图片字节数（限速） |
| adminPermissionLevel | 2 | 达到该权限等级可删除任何人的动态和评论 |
| showLocation | true | 文字动态的青色头图上显示发帖时的维度和坐标 |

## 客户端功能
- **主页**：瀑布流白色圆角卡片。纯文字动态 = `Text.` 卡片（青色头图 + 位置 + 标题/正文），带图动态 = `Pic.` 卡片（铺满的图片 + 渐变）。
  左下角四个小球切换「全部 / 我的」，右下角 ＋ 发动态，右上角是自己的头像和名字（点击编辑档案）。
  点标题胶囊里的标志、按 R/F5、或在顶部继续向上滚动可刷新，会提示「已经是最新啦」。
- **详情页**：全文、全部图片（点击放大，←/→ 切换）、点赞、评论（回车发送），自己的动态和评论可以删除。
- **发动态**：点 ＋ 打开系统文件选择框，或者**直接把图片拖进游戏窗口**。支持 PNG/JPG/BMP/GIF，
  自动缩放到长边 1600 并压缩（有透明的保留 PNG）。草稿关闭后不会丢。
- **档案**：随时改名（服务器内不能重名）、本地图片做头像（自动居中裁成圆形）。
- 图片在客户端缓存于 `.minecraft/rhodesterminal_cache/`，同一张图只下载一次。

## 字体
`assets/rhodesterminal/font/` 内置思源黑体 SC（常规/粗体，GB2312 常用字子集）和 Source Code Pro，
均为 SIL Open Font License 1.1（见 `META-INF/FONTS-OFL.txt`）。缺字时自动回落到原版字体。
字号、上下偏移在 `font/*.json` 的 `size` / `shift` 里调。

## 代码结构
```
com.rhodesterminal
├─ RhodesTerminal              公共入口：注册网络包和服务端事件
├─ common/Limits               双端共用的上限与校验
├─ network/                    Packets（所有包）、Views（动态/评论视图）、ModNetwork（注册）
├─ server/
│  ├─ CommunityStore           文件夹存储（内存 + 后台写盘）
│  ├─ ServerHandlers           处理发帖/评论/点赞/删除/档案
│  ├─ Transfers                图片分片上传组装 + 限速下发
│  ├─ ServerEvents             启动/关闭/登录同步/命令
│  └─ StoreConfig, Model       config.json 与数据结构
└─ client/
   ├─ ClientState, ClientPayloadHandler
   ├─ image/                   RemoteImages（下载+缓存+纹理）、LocalImages（选择+压缩）、Uploader、ImageOps
   ├─ render/                  FlowGrid（背景）、Ui（抗锯齿形状/Logo）、Fonts、Avatars
   ├─ widget/                  TButton、TextArea（支持中文输入法的输入框）
   └─ screen/                  Boot / Profile / Feed / Post / Compose
```
