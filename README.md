# VoicePlus 简体中文版

**[直接下载 VoicePlus 2.0.1 正式版 APK](https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-2.0.1/VoicePlus-cn-2.0.1-release.apk)** · Android 9 及以上 · [本次更新](https://github.com/kahomesl/VoicePlus-cn/releases/tag/cn-2.0.1) · [历史版本](https://github.com/kahomesl/VoicePlus-cn/releases)

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="戴着耳机的眠猫，VoicePlus 桌面图标" width="88" align="right">

**从本仓库 2.0.0 升级**　点上方链接下载 APK，按系统提示覆盖安装。请勿卸载原应用或删除书籍目录。建议升级前先在「备份与恢复」中手动备份一次。

也可在「设置 → 关于 → 检查更新」中升级。分段下载和断点续传从 2.0.1 开始生效。如果 2.0.0 在应用内下载失败，请用上方链接手动安装。

VoicePlus 是一款免费开源的 Android 本地有声书播放器，无需账号，没有广告或内购。你可以完全离线收听自己的有声书，也可以从 LibriVox 下载志愿者朗读的作品。

### 2.0.1 更新内容

- **下载更稳定**　常规下载地址连接失败时，会尝试 GitHub 官方附件接口。支持分段下载，遇到短暂网络故障会自动重试。
- **中断后可继续**　再次下载同一份安装包时，会复用已保存的分段。更新面板会显示进度、速度和预计剩余时间。
- **安装前校验**　继续核对文件大小、SHA-256、包名、签名和版本码。校验未通过时保留当前版本。

仍由你手动检查并确认安装。开启「完全离线模式」后，应用不会检查更新。

### 2.0 系列主要功能

- **书库**　先看扫描结果，再决定怎么导入。已有单个音频时，再添加父目录可核对重叠章节，选择补充新章节、保留两版，或在确认匹配后合并。文件移动后可重新关联。
- **字幕与章节**　在播放页打开「字幕与听读」，可手动选择 LRC、校准时间、搜索字幕、点句跳转、长按添加书签。长篇作品的目录支持搜索章节。
- **备份与换机**　恢复前可预览匹配情况，确认后先保存并校验一份本机备份。新版备份增加音效、自定义均衡器、待播队列和字幕设置，兼容旧版备份。
- **完全离线模式**　打开后暂停 LibriVox 下载，关闭在线封面、书目更新和应用检查更新。本地书籍、字幕和内置书目仍可用。默认保留原来的联网方式。
- **收听统计**　减少重复遍历书库的次数，区分不同存储来源的同路径音频。

**换机提示**　请另外复制音频和 LRC 文件。新设备上先导入书籍，再预览备份，核对录音版本后确认恢复。手动字幕可能需要重新授权。恢复会合并书签与收听记录，保留本机较新的进度。「恢复前」副本可用于再次合并，不能一键撤销全部改动。

### 使用 LibriVox 和切换语言

- **找书**　在书库顶部点搜索，切换到「LibriVox」。可以搜书名、作者，按类型和朗读语言筛选。内置 21,972 条录音书目，离线也能浏览。朗读者和章节名搜索限于预载或近期缓存的资料。
- **下载和入库**　打开作品点「下载全书」，可在「设置 → LibriVox · 下载管理」暂停、继续或重试。下载完成后点「加入书库」，选择一个空文件夹或已有的多本书目录。全书各章会合为一本，之后可离线播放。
- **切换语言**　在「设置 → 应用语言」选择跟随系统、简体中文或 English。切换界面语言不会修改书名、标签或字幕。

获取最新章节信息、手动更新书目和下载音频需要能访问 LibriVox 和 Internet Archive。检查应用更新和下载新版 APK 需要访问 GitHub。网络不通时仍可使用本地书库。[了解网络请求和数据存储](PRIVACY.md)

<details>
<summary>从上游正式版迁移</summary>

上游正式版与本仓库的 APK 包名相同、签名不同。请先在「备份与恢复」中将收听数据备份到自选文件夹，确认备份可用后再卸载上游版。安装本版后重新授权书籍文件夹并恢复备份。

</details>

本仓库提供 VoicePlus 的简体中文界面。VoicePlus 由 Mistermo 基于 Paul Woitaschek 和贡献者开发的 Voice 改进而来。[VoicePlus 上游仓库](https://github.com/M1sterMo/VoicePlus) · [Voice 原项目](https://github.com/PaulWoitaschek/Voice)

## 应用截图

以下是 Android 15 模拟器从 2.0.0 覆盖升级到 **2.0.1 正式版** 后的实际截图。书库、字幕和收听记录使用演示数据。点击图片可查看原图。

<p align="center">
  <a href="docs/screenshots/zh-CN/library.png"><img src="docs/screenshots/zh-CN/library.png" width="32%" alt="书库和迷你播放栏"></a>
  <a href="docs/screenshots/zh-CN/playback.png"><img src="docs/screenshots/zh-CN/playback.png" width="32%" alt="竖版封面与同步字幕"></a>
  <a href="docs/screenshots/zh-CN/reader.png"><img src="docs/screenshots/zh-CN/reader.png" width="32%" alt="字幕与听读"></a>
</p>

<p align="center">
  <a href="docs/screenshots/zh-CN/caption-source.png"><img src="docs/screenshots/zh-CN/caption-source.png" width="32%" alt="字幕来源与时间校准"></a>
  <a href="docs/screenshots/zh-CN/chapters.png"><img src="docs/screenshots/zh-CN/chapters.png" width="32%" alt="章节搜索"></a>
  <a href="docs/screenshots/zh-CN/bookmarks.png"><img src="docs/screenshots/zh-CN/bookmarks.png" width="32%" alt="书签和章节位置"></a>
</p>

<p align="center">
  <a href="docs/screenshots/zh-CN/listening-statistics.png"><img src="docs/screenshots/zh-CN/listening-statistics.png" width="32%" alt="收听统计"></a>
  <a href="docs/screenshots/zh-CN/listening-list.png"><img src="docs/screenshots/zh-CN/listening-list.png" width="32%" alt="按年查看已听完作品"></a>
  <a href="docs/screenshots/zh-CN/listening-detail.png"><img src="docs/screenshots/zh-CN/listening-detail.png" width="32%" alt="单书详情和评分"></a>
</p>

<details>
<summary>展开查看设置、深色模式、收听趋势、音效和 LibriVox</summary>

<p align="center">
  <a href="docs/screenshots/zh-CN/library-settings.png"><img src="docs/screenshots/zh-CN/library-settings.png" width="32%" alt="完全离线模式"></a>
  <a href="docs/screenshots/zh-CN/app-language.png"><img src="docs/screenshots/zh-CN/app-language.png" width="32%" alt="应用语言"></a>
  <a href="docs/screenshots/zh-CN/app-updates.png"><img src="docs/screenshots/zh-CN/app-updates.png" width="32%" alt="设置与 2.0.1 版本号"></a>
</p>

<p align="center">
  <a href="docs/screenshots/zh-CN/listening-dark.png"><img src="docs/screenshots/zh-CN/listening-dark.png" width="32%" alt="深色主题"></a>
  <a href="docs/screenshots/zh-CN/listening-month.png"><img src="docs/screenshots/zh-CN/listening-month.png" width="32%" alt="最近 30 天趋势"></a>
  <a href="docs/screenshots/zh-CN/listening-year.png"><img src="docs/screenshots/zh-CN/listening-year.png" width="32%" alt="最近 12 个月趋势"></a>
</p>

<p align="center">
  <a href="docs/screenshots/zh-CN/effects-presets.png"><img src="docs/screenshots/zh-CN/effects-presets.png" width="32%" alt="音效与均衡器"></a>
  <a href="docs/screenshots/zh-CN/librivox-search.png"><img src="docs/screenshots/zh-CN/librivox-search.png" width="32%" alt="离线浏览 LibriVox"></a>
  <a href="docs/screenshots/zh-CN/librivox-languages.png"><img src="docs/screenshots/zh-CN/librivox-languages.png" width="32%" alt="按录音语言筛选"></a>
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
- **收听记录与统计**　回看每次听到的章节和位置。按天或按月查看收听趋势，在已听完书架查看每本书的收听时长、评分和听完日期。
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

将字幕与对应的音频放在同一个文件夹，使用相同的文件名，例如 `第一章.mp3` 和 `第一章.lrc`。在 VoicePlus 中添加这个文件夹，进入播放器即可看到当前字幕。显示空间充足时，还能看到前后两句。每个音频文件的时间戳从零开始，例如 `[00:12.50]清晨，我们沿江出发。`。如果只导入了音频，或想换用另一份字幕，在播放页点「更多 → 字幕与听读 → 字幕来源与时间校准 → 选择本地 LRC 文件」。无需重新导入书籍。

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
