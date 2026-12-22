# 倒爷日常

一个离线的轮班日历工具。按「几班几倒」自动生成排班，日历里看自己的班次，也支持查看当天所有班组的班次。

提供两种使用方式：

- **Android App**：`倒爷日常-v1.0.apk`，直接安装到手机
- **网页版**：用浏览器打开 `shift-assistant.html`，无需联网、无需安装

## 功能

- **多配置管理**：可建多套排班方案，设置默认配置、长按删除；支持分享与导入
- **轮班规则**：按周期天数生成班次行，按班组数生成班组行；每个班组指定「今日班次 = 周期第几天 + 基准日期」，之后自动顺延
- **日历视图**：默认显示我的班次；点单日弹出当日全部班组班次的悬浮提示；支持切换班组
- **今日视图**：纯展示当天信息，含农历、节气、法定节日、班次时间段
- **主题颜色**：经典蓝 / 青绿 / 优雅紫 / 活力橙，App 内切换时手机状态栏同步变色
- **节假日**：内置 2025–2027 年国务院放假调休数据，可联网更新法定节日（仅节日当天，不含调休）
- **分享配置**：生成精简 JSON（不含节假日和个人颜色），可复制文本、下载文件，或通过聊天 App 发送；导入时用接收方自己的配色

## 快速开始

### 手机

安装 `倒爷日常-v1.0.apk` 即可。首次打开需要先在「设置 → 配置管理」里新建一套配置。

也可以从 [GitHub Release](https://github.com/LiuYD007/daoban/releases/tag/v1.0) 下载安装包（仓库为私有，需登录 GitHub）。

### 浏览器

双击打开 `shift-assistant.html`，或放到任意静态服务器上访问。数据保存在浏览器 `localStorage`，不上传服务器。

## 配置说明

1. **新建配置**：填写配置名称、周期天数、班组数
2. **班次设置**：每周期几天就填几行，每行包含班次名称、时间段（时:分 – 时:分）、字体颜色
3. **轮班设置**：每个班组选择「今日班次」对应的周期第几天和基准日期，之后按周期自动推算
4. **保存**：成为默认配置后，日历和今日页立即显示

临时改某一天的班次，可以在日历单日的悬浮提示里调整，并支持恢复为自动轮班结果。

## 分享与导入

分享配置是纯 JSON 文本，示例见 `shift-config-sample.json`：

```json
{
  "app": "shiftAssistant",
  "v": 4,
  "config": { "...": "..." }
}
```

导入方式：

- 复制 JSON 文本后粘贴导入
- 选择本地 `.json` 文件
- 填写 `http(s)://` 开头的网络 JSON 文件直链

分享内容不含节假日数据和班次颜色；颜色由接收方当前的主题决定。

## 项目结构

```
.
├── shift-assistant.html          # 完整应用（HTML/CSS/JS 单文件）
├── shift-config-sample.json      # 分享配置示例
├── icon.svg / icon-512.png       # 应用图标
├── 倒爷日常-v1.0.apk             # 已签名的 Android 安装包
└── apk-build/                    # 手工 Android 构建工程
    └── app/src/main/
        ├── AndroidManifest.xml
        ├── java/com/daobanorz/MainActivity.java
        ├── assets/shift-assistant.html
        └── res/                  # 图标、应用名、主题样式
```

签名 keystore 不随仓库分发，请自行保管。

## 构建 APK

工程不使用 Gradle，用 Android SDK 的 `aapt2` / `javac` / `d8` / `apksigner` 手工构建：

1. 把最新版 `shift-assistant.html` 复制到 `apk-build/app/src/main/assets/`
2. 用 `aapt2 compile` 编译 `res/`，`aapt2 link` 生成资源包（含 assets）
3. 用 `javac` 编译 Java 源码，用 `d8` 生成 `classes.dex` 并写入 APK
4. `zipalign -f 4` 对齐后，用 `apksigner sign` 和自己保管的 keystore 签名

更新已安装的 App 时必须复用同一个 keystore，否则无法覆盖安装。

## 数据说明

- 配置数据保存在本机 `localStorage`，键名 `shiftAssistant.v4`
- 农历和节气由本地算法计算，范围 1900–2100
- 联网更新节假日使用 `nager.at` 公开接口；失败时自动使用内置数据

## 许可

个人项目，自用为主。
