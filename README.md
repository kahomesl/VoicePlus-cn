# VoicePlus 简体中文版

**[直接下载 VoicePlus 1.35.0 正式版 APK](https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-1.35.0/VoicePlus-cn-1.35.0-release.apk)** · Android 9 及以上 · [本次更新](https://github.com/kahomesl/VoicePlus-cn/releases/tag/cn-1.35.0) · [历史版本](https://github.com/kahomesl/VoicePlus-cn/releases)

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="戴着耳机的眠猫，VoicePlus 桌面图标" width="88" align="right">

**从本仓库 1.34.0 正式版升级**　直接打开下载的 APK，选择「更新」即可。无需卸载或重新导入，原有书库、进度、书签和音效设置会保留。

VoicePlus 是一款免费开源的 Android 本地有声书播放器，无需账号，没有广告或内购。你可以完全离线收听自己的有声书，也可以从 LibriVox 下载志愿者朗读的作品。

### 1.35.0 更新内容

- **手动检查更新**　在「设置 → 关于」点「检查更新」，只在点按时查询本仓库的 GitHub 正式版。发现新版后点「下载并安装」，应用会校验文件大小、SHA-256、包名、版本和签名，再交给 Android 确认安装。首次使用时，系统可能会请你允许 VoicePlus 安装应用。
- **适配 Android 17**　优化后台播放和音频焦点切换时的进度保存，减少播放中断期间的收听时长误记。
- **降低内存占用**　离开 LibriVox 后，系统可回收不再使用的书目缓存。桌面小组件按显示尺寸读取封面。
- **改善下载稳定性**　临时网络故障会自动重试。续传前检查文件和下载位置，避免把不同版本的音频拼在一起。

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

以下画面均截自 Android 17 上的 1.35.0 正式版。点击图片可查看原图。

<p align="center">
  <a href="docs/screenshots/zh-CN/library.png"><img src="docs/screenshots/zh-CN/library.png" width="32%" alt="本地书库与横向续听卡"></a>
  <a href="docs/screenshots/zh-CN/playback.png"><img src="docs/screenshots/zh-CN/playback.png" width="32%" alt="竖版封面与 LRC 同步字幕"></a>
  <a href="docs/screenshots/zh-CN/app-updates.png"><img src="docs/screenshots/zh-CN/app-updates.png" width="32%" alt="设置中的检查更新和 1.35.0 版本号"></a>
</p>
<p align="center">
  <a href="docs/screenshots/zh-CN/librivox-search.png"><img src="docs/screenshots/zh-CN/librivox-search.png" width="32%" alt="搜索与分类浏览 LibriVox 有声书"></a>
  <a href="docs/screenshots/zh-CN/librivox-details.png"><img src="docs/screenshots/zh-CN/librivox-details.png" width="32%" alt="《呐喊》的朗读者和章节目录"></a>
  <a href="docs/screenshots/zh-CN/librivox-playback.png"><img src="docs/screenshots/zh-CN/librivox-playback.png" width="32%" alt="离线播放已下载的《呐喊》"></a>
</p>

<details>
<summary>展开查看朗读语言、下载入库、应用设置、音效和书签</summary>

<p align="center">
  <a href="docs/screenshots/zh-CN/librivox-languages.png"><img src="docs/screenshots/zh-CN/librivox-languages.png" width="32%" alt="按朗读语言筛选书目"></a>
  <a href="docs/screenshots/zh-CN/librivox-download.png"><img src="docs/screenshots/zh-CN/librivox-download.png" width="32%" alt="下载管理中的整书下载进度"></a>
  <a href="docs/screenshots/zh-CN/librivox-confirm.png"><img src="docs/screenshots/zh-CN/librivox-confirm.png" width="32%" alt="确认将 16 个音频作为一本书加入书库"></a>
</p>
<p align="center">
  <a href="docs/screenshots/zh-CN/app-language.png"><img src="docs/screenshots/zh-CN/app-language.png" width="24%" alt="跟随系统、简体中文或 English"></a>
  <a href="docs/screenshots/zh-CN/library-settings.png"><img src="docs/screenshots/zh-CN/library-settings.png" width="24%" alt="重新扫描、下载管理和标题选项"></a>
  <a href="docs/screenshots/zh-CN/effects-presets.png"><img src="docs/screenshots/zh-CN/effects-presets.png" width="24%" alt="升级后保留的单书音效和音量增强"></a>
  <a href="docs/screenshots/zh-CN/bookmarks.png"><img src="docs/screenshots/zh-CN/bookmarks.png" width="24%" alt="升级后保留的三枚书签"></a>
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
