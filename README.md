# VoicePlus 简体中文版

**[直接下载 VoicePlus 1.33.7 正式版 APK](https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-1.33.7/VoicePlus-cn-1.33.7-release.apk)** · Android 9 及以上 · [本次更新](https://github.com/kahomesl/VoicePlus-cn/releases/tag/cn-1.33.7) · [历史版本](https://github.com/kahomesl/VoicePlus-cn/releases)

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="戴着耳机的眠猫，VoicePlus 1.33.7 桌面图标" width="88" align="right">

1.33.7 换上了「眠猫」桌面图标。已安装本仓库 **1.33.6 正式版** 的用户可以直接覆盖安装，无需卸载或重新导入书籍。收听进度、书签和音效设置会保留。

如果手机上已安装上游正式版，请先在「备份与恢复」中将收听数据备份到自选文件夹。汉化版与上游使用相同包名，但签名不同，需要卸载上游版后再安装汉化版，随后即可恢复备份。

VoicePlus 是一款开源的 Android 本地有声书播放器。你可以按书架和系列整理藏书，用书签记下喜欢的段落，随时接着上次的位置听。应用无需账号，没有广告，也不收集使用统计。

本仓库提供 VoicePlus 的简体中文界面。VoicePlus 由 Mistermo 基于 Paul Woitaschek 和贡献者开发的 Voice 改进而来。[VoicePlus 上游仓库](https://github.com/M1sterMo/VoicePlus) · [Voice 原项目](https://github.com/PaulWoitaschek/Voice)

## 应用截图

应用内界面与 1.33.6 一致。以下截图来自 1.33.6 正式版，使用演示书籍和收听记录。点击图片可查看原图。

<p align="center">
  <a href="docs/screenshots/zh-CN/library.png"><img src="docs/screenshots/zh-CN/library.png" width="32%" alt="书库中的续听卡、系列海报和底部播放栏"></a>
  <a href="docs/screenshots/zh-CN/playback.png"><img src="docs/screenshots/zh-CN/playback.png" width="32%" alt="全屏播放页的竖版封面和三行 LRC 同步字幕"></a>
  <a href="docs/screenshots/zh-CN/import-review.png"><img src="docs/screenshots/zh-CN/import-review.png" width="32%" alt="新书导入预览和分书方式"></a>
</p>
<p align="center">
  <a href="docs/screenshots/zh-CN/series.png"><img src="docs/screenshots/zh-CN/series.png" width="32%" alt="展开城市漫游系列查看三本作品"></a>
  <a href="docs/screenshots/zh-CN/playback-dark.png"><img src="docs/screenshots/zh-CN/playback-dark.png" width="32%" alt="深色播放页突出当前字幕"></a>
  <a href="docs/screenshots/zh-CN/generated-covers.png"><img src="docs/screenshots/zh-CN/generated-covers.png" width="32%" alt="没有封面时在本机生成的海报"></a>
</p>

<details>
<summary>展开查看音效、书签、收听记录和设置</summary>

<p align="center">
  <a href="docs/screenshots/zh-CN/effects-presets.png"><img src="docs/screenshots/zh-CN/effects-presets.png" width="32%" alt="人声清晰预设和独立音量增强"></a>
  <a href="docs/screenshots/zh-CN/effects-custom.png"><img src="docs/screenshots/zh-CN/effects-custom.png" width="32%" alt="为当前作品调节十段均衡器"></a>
  <a href="docs/screenshots/zh-CN/bookmarks.png"><img src="docs/screenshots/zh-CN/bookmarks.png" width="32%" alt="查看书签名称及章节位置"></a>
</p>
<p align="center">
  <a href="docs/screenshots/zh-CN/listening-log.png"><img src="docs/screenshots/zh-CN/listening-log.png" width="32%" alt="按日期查看播放、暂停和跳转记录"></a>
  <a href="docs/screenshots/zh-CN/listening-statistics.png"><img src="docs/screenshots/zh-CN/listening-statistics.png" width="32%" alt="收听时长、活动图表与纪录"></a>
  <a href="docs/screenshots/zh-CN/edit-book.png"><img src="docs/screenshots/zh-CN/edit-book.png" width="32%" alt="编辑书名、封面和内容简介"></a>
</p>
<p align="center">
  <a href="docs/screenshots/zh-CN/appearance.png"><img src="docs/screenshots/zh-CN/appearance.png" width="32%" alt="选择主题、配色和书库视图"></a>
  <a href="docs/screenshots/zh-CN/library-settings.png"><img src="docs/screenshots/zh-CN/library-settings.png" width="32%" alt="手动重新扫描与文件标题选项"></a>
  <a href="docs/screenshots/zh-CN/playback-settings.png"><img src="docs/screenshots/zh-CN/playback-settings.png" width="32%" alt="睡眠定时器、锁屏显示与当前版本号"></a>
</p>

</details>

## 主要功能

- **书库与系列**　创建个人书架，拖动书籍调整顺序，或按书名、作者、添加日期和时长排序。同一系列的书可以共用人物列表。
- **导入与扫描**　在待导入列表中预览新书，为每个文件夹选择「合为一本书」「按文件或子文件夹分书」或「按作者文件夹分书」。选中多个独立音频，可点「合并所选音频」组成一本书。也可以忽略或稍后处理。已有作品新增章节时会自动更新，也可在「设置 → 我的书库」点「重新扫描」。
- **标题与标签**　默认以文件名作标题，整夹导入时以文件夹名作书名。作者、演播者、简介、系列和内嵌封面继续从音频读取。可在设置中切回标签标题。
- **批量移除**　首页长按一本书后点「多选」，或在「整理书库」中选择书籍，可一次移除多本。默认保留文件和进度，勾选永久删除才会清理所选书独占的音频。
- **正在听**　横向滑动续听卡可查看每本书的进度和剩余时间。底部播放栏显示当前作品和章节，点封面回到播放页，也可直接暂停、继续或打开待播列表。
- **待播列表**　把想听的书加入队列，按顺序连续播放。
- **书籍详情**　查看内容简介、演播者和书籍信息，听完后可给书评 1 至 5 星。
- **收听记录与统计**　回看每次听到的章节和位置，查看听完日期、累计时长和连续收听纪录。
- **睡眠定时器**　按时长或章节数停止播放，也可设置为调节音量等操作后重新计时。
- **书签与编辑**　添加书签，修改章节名称、书名和封面。更改保存在应用中，原始音频文件保持不变。
- **本地音效**　在播放页点「音效设置」，选择五组固定预设，或在「自定义」中调节十段 EQ。音量增强单独支持 0 至 +18 dB，设置可全局应用或仅用于当前作品。
- **播放与外观**　自定义播放工具栏、锁屏控件、媒体按键、桌面小组件、主题和配色。
- **文件夹管理**　重命名或移动书籍文件夹后，仍可保留收听进度、书签和历史记录。
- **备份与恢复**　支持 Android 系统备份，也可自动或手动备份到指定文件夹。
- **隐私**　无需登录，无广告、使用情况分析或遥测。

各版本的功能变更见[更新日志](CHANGELOG.md)。上游原版也可通过 [F-Droid](https://f-droid.org/packages/com.github.mistermo_vibecode.voiceplus/) 下载。

## 海报视图与 LRC 同步字幕

书库采用 4:5 海报封面。没有封面时，应用会在本机生成海报。系列会将前几张海报错落叠放，最多展示三张，点开即可浏览全部作品。原来使用「书本」视图的用户升级后会自动使用「海报」，仍可在「设置 → 外观」选择列表或网格。

将字幕与对应的音频放在同一个文件夹，使用相同的文件名，例如 `第一章.mp3` 和 `第一章.lrc`。在 VoicePlus 中添加这个文件夹，进入播放器即可看到当前字幕。显示空间充足时，还能看到前后两句。每个音频文件的时间戳从零开始，例如 `[00:12.50]清晨，我们沿江出发。`。单独授权一个音频文件时，Android 可能不允许读取旁边的字幕，请改为授权所在文件夹。

## 从源码构建

先准备 Android SDK 和 JDK 21 编译工具链。仓库的 Gradle 守护进程使用 Azul Zulu JDK 25。环境配置与测试步骤见[开发说明](docs/development.md)，依赖版本见[版本目录](gradle/libs.versions.toml)。

```bash
git clone https://github.com/kahomesl/VoicePlus-cn.git
cd VoicePlus-cn
./gradlew :app:assembleLibreRelease
```

未配置发布签名时，上述命令会生成未签名的 APK。直接安装请使用本页开头的正式版下载链接。

## 许可证

本项目采用 [GPL v3 许可证](LICENSE.md)。Voice 原项目版权归 Paul Woitaschek 及其贡献者所有，VoicePlus 的修改部分版权归 Mistermo 所有。

音效预设与滤波参数源于 Clio Audiobook Player，由 Clio 贡献者提供，采用 GPLv3。[参考提交与修改说明](app/src/main/assets/licenses/Clio-audio.md)
