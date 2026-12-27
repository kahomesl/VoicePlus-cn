# VoicePlus Changelog

## 简体中文版 2.0.1

- **下载更稳定**　常规下载地址连接失败时，会尝试 GitHub 官方附件接口。支持分段下载，遇到短暂网络故障会自动重试。
- **中断后可继续**　再次下载同一份安装包时，会复用已保存的分段。更新面板会显示进度、速度和预计剩余时间。
- **安装前校验**　继续核对文件大小、SHA-256、包名、签名和版本码。校验未通过时保留当前版本。

从 2.0.0 升级时可在「设置 → 关于 → 检查更新」中下载。分段下载和断点续传从 2.0.1 开始生效。如果 2.0.0 在应用内下载失败，请[下载正式版 APK](https://github.com/kahomesl/VoicePlus-cn/releases/download/cn-2.0.1/VoicePlus-cn-2.0.1-release.apk) 后覆盖安装。

## 简体中文版 2.0.0

- **书库**　先看扫描结果，再决定怎么导入。已有单个音频时，再添加父目录可核对重叠章节，选择补充新章节、保留两版，或在确认匹配后合并。文件移动后可重新关联。
- **字幕与章节**　在播放页打开「字幕与听读」，可手动选择 LRC、校准时间、搜索字幕、点句跳转、长按添加书签。长篇作品的目录支持搜索章节。
- **备份与换机**　恢复前可预览匹配情况，确认后先保存并校验一份本机备份。新版备份增加音效、自定义均衡器、待播队列和字幕设置，兼容旧版备份。
- **完全离线模式**　打开后暂停 LibriVox 下载，关闭在线封面、书目更新和应用检查更新。本地书籍、字幕和内置书目仍可用。默认保留原来的联网方式。
- **收听统计**　减少重复遍历书库的次数，区分不同存储来源的同路径音频。

2.0.0 使用原包名和签名，保留本机数据库结构。备份格式从 v9 升级为 v10，仍能读取旧备份。音频和 LRC 文件需要单独保存。

## 简体中文版 1.35.2

- 播放与字幕　拖动进度条时如果自动换章，松手后会继续播放新章，不再误跳。切换字幕时保持封面位置更稳定，长篇有声书的章节目录也减少了重复计算。
- 书库与搜索　长按续听卡片后拖回原位，不再误弹菜单。快速修改搜索词时，旧结果不会覆盖新结果。
- 收听统计　点开「已听完」的「全部」时，按需加载当前屏幕附近的作品，减少大书库的等待。
- 音效与交互　均衡器拖动时实时预听，松手后保存。优化迷你播放栏、播放控制键、设置开关和面板收起时的动画。

## 简体中文版 1.35.1

- 重新设计「设置 → 收听统计」，集中展示累计时长、今日、本周、本月的收听情况和连续收听天数。
- 收听趋势支持最近 7 天、30 天和 12 个月。点按或左右滑动柱状图查看具体日期和时长。
- 新增横向已听完书架，优化单书统计、深色外观和大字号排版，保留原有计时规则、评分与听完日期。

## 简体中文版 1.35.0

- 适配 Android 17。优化后台播放、音频焦点切换时的进度保存和收听时长记录。
- 减少 LibriVox 书目缓存和桌面小组件封面的内存占用。
- LibriVox 下载支持临时网络故障重试，增加续传校验、存储空间检查和入库中断恢复。
- 新增「设置 → 关于 → 检查更新」。仅手动检查 GitHub 正式版，确认下载后校验安装包并调起 Android 系统安装程序。

## 简体中文版 1.34.0

- 在书库搜索中新增 LibriVox 入口。内置离线书目，支持按类型和朗读语言筛选，可查看作品详情和章节目录。
- 支持整书下载、暂停、继续和失败重试。下载完成后由你确认入库位置，整部作品作为一本书离线收听。
- 新增「设置 → 应用语言」，可选跟随系统、简体中文或 English。升级时保留 Android 系统中已指定的应用语言。

## 简体中文版 1.33.7

- 桌面图标换成戴着耳机的「眠猫」，同时提供单色图标，供支持主题图标的桌面使用。
- 修复 Android 11 至 13 上读取音频输出设备名称时的兼容问题，保留原有中文界面和播放功能。
- 修复 Android Lint、Kotlin 与 Compose 规范检查问题，改进 Windows 下的路径和数据库测试。

## 简体中文版 1.33.6

- 书库换上更紧凑的续听卡和系列海报，底部播放栏保留章节、播放和待播列表入口。没有封面的书会在本地生成海报。
- 新书导入前可以预览书名和音频数量，按文件夹选择整本导入或拆分。散放的章节音频也能勾选后合并成一本书。
- 播放页突出当前 LRC 字幕，空间充足时同时显示前后两句。音效面板将固定预设、自定义均衡器和音量增强放在一起。
- 统一了书签、收听记录、书籍编辑和设置等页面的浅色与深色外观。

## 简体中文版 1.33.5

- 全屏播放页采用液态玻璃控制键，保留竖版封面、LRC 同步字幕和自定义工具栏。
- 书库支持批量移除；新发现的作品由用户选择导入和分书方式，设置中可手动重新扫描。
- 默认按文件和文件夹命名，继续读取标签里的作者、演播者、系列、简介和内嵌封面。

## v1.31 — About This Book, Ratings & a New Grid

- About this book: a sheet with the cover, author, narrator, series, genre, length and synopsis, opened from the first item of a book's long-press menu or from an optional player toolbar button ([#39](https://github.com/M1sterMo/VoicePlus/discussions/39)).
- Synopses come from a `desc.txt` or `description.txt` beside the audio, or from the files' description or comment tags; existing books pick theirs up on the next scan. A synopsis typed in Edit book wins, survives rescans and backups, and "Use the file's synopsis" goes back to the file's.
- Ratings: give a book 1–5 stars in its About sheet, when the player reaches its end (asked once per book), or from its page in listening stats. Ratings show as ★ 4 in the library and in the stats Finished list.
- Grid view redesigned after the original Voice: whole square covers without cards, two or three to a row (the books-per-row setting), a thin bar while a book is in progress, and one line under the title: time left while listening, the length when sorted by length, otherwise the author ([#42](https://github.com/M1sterMo/VoicePlus/discussions/42)).
- Series stacks show the next book stepping out up and to the left behind the first, the one behind a tone darker and, in Grid, the front one raised on a soft shadow, with a count badge and a progress bar with one segment per book. An opened series follows the library's view and books per row.
- Smoother scrolling and series animations on phones with slower graphics: book jackets are drawn once into their cover image and reused, instead of being redrawn every frame ([#43](https://github.com/M1sterMo/VoicePlus/issues/43)). Opening a series runs at the display's full rate, and a cover flying to or from the player keeps its shape.
- Renaming or moving a book's folder, or changing a folder's mode, keeps everything: progress and speed, bookmarks, listening history and stats, ratings, chapter names, characters, its shelf and series place, and up next.
- Scanning ported from upstream Voice: adding or removing a folder scans right away, books copied in while the app was away show up when you return, read-only folders work, covers are found more cheaply, and the library opens straight onto your books without a progress bar.
- Folders that lost access show "No access" with an "Allow access" button, the audiobook folders list now lives in Settings, and tips help when a folder adds no books.
- Listening stats: a finished book's page shows the book's length beside your listening time, and tiles in a row share one height.
- Appearance settings, the stats book page and the rating card open fully instead of half-way.
- Backups include synopses and ratings (backup format 9; older backups still restore).

---

## v1.30 — Up Next, Shared Characters & Refreshed Stats

- Up next: queue books to play one after another from the book menu, and reorder them in the queue view or by dragging on the library's Up next shelf.
- Character lists are shared by every book in a series, with a "Book N" tag showing where each character was added.
- Listening stats: refreshed page and a new sheet for each finished book; books marked completed now get a finish date, which can be changed.
- Library: sort by book length, hold and drag to reorder or move books, add and settings buttons on the top bar, and "left" after the time remaining.
- Player: book progress and time left under the title, the position slider above the chapter switcher, a tap on the chapter length for a countdown (remembered), chapter times that follow playback speed, a book-style cover in Books view, and a glow in the cover's colours.
- Restyled widget with square or book covers and optional chapter buttons.
- Simpler adding of books, with a step that finds and counts the books in a folder.
- Appearance: light, dark or system theme, colour choices and pictured layout options.
- M4B files with chapters on a separate track or packed into one chunk now show all chapters — thanks [@lecrackzor](https://github.com/lecrackzor).
- Eight smaller scanner, playback and library fixes.

---

## v1.29 — Shelves, Series & Book View

- Book-inspired covers, personal shelves and series stacks, with two or three books per row.
- Editable shelf and series order, including drag-to-move between shelves.
- Appearance controls for Books, Grid and List layouts.
- Title and cover edits survive rescans and portable backups without changing audio files.
- More stable chapter-number corrections across irregular chapter markers.
- Protection against accidental media-button resume after the sleep timer finishes.
- Optional remembered volume boost across all books.
- Updated dependencies and phone/tablet screenshots, with distinct F-Droid screenshot slots.

---

## v1.28 — Playback Toolbar & Completion Badges

- Customize the now-playing toolbar with up to four shortcuts; choices are included in settings backups.
- Add quick bookmarks alongside named bookmarks.
- Completed books show a completion badge and finish date.
- Refreshed phone and tablet screenshots.

---

## v1.27 — Chapter, Search & Android Auto Fixes

- Later chapter corrections preserve earlier and restored chapter names.
- Long-press menus work in search results — thanks [@JamesDBartlett3](https://github.com/JamesDBartlett3).
- Android Auto forward/rewind keeps the correct direction without changing headset preferences — thanks [@geofgowan](https://github.com/geofgowan) for reporting.

---

## v1.26 — Listening Statistics & Playback Fixes

- Clearer listening records, recent totals, finished books and relisten counts.
- Playback speed changes are remembered — thanks [@tomwhat](https://github.com/tomwhat).
- Improved Android backup restore for listening history and cover art.

---

## v1.25 — Lock Screen, Bookmarks & Logs

- Customize lock-screen progress, secondary text, and chapter/timed-skip controls.
- Clearer, more compact bookmarks and listening logs with chapter positions and timestamps.
- Sleep timers no longer create automatic bookmarks.
- Suggest ideas or report problems directly from Settings.

---

## v1.24 — Lock-Screen Slider, System Backup & Polish

### Playback
- **Lock-screen slider modes:** choose what the lock-screen slider seeks — the current chapter (default), the whole audiobook, or disabled.
- Your live position is preserved across durable saves, and corrected chapter names stay aligned with playback everywhere.

### Backup & Restore
- **Survives reinstall automatically:** encrypted Android system backup now restores playback progress, bookmarks, listening history and stats, character lists, chapter-name fixes, hidden books, and settings on a reinstall or new phone (Android 12+ device transfer included). Audiobook folders must be re-granted; audio files and covers are not uploaded. The folder backup from v1.23 remains the manual, portable option.
- Covers are preserved when restoring a backup over an existing library.

### Library & Scanner
- Faster scans: unchanged files are no longer re-read, and file changes are detected even when the timestamp doesn't change.
- Fixed high memory use when scanning m4b books with many chapters, and chapter positions stay precise on very long files.
- Natural sorting now handles accented titles correctly (é, ö, č…).

### Sleep Timer & Widget
- End-of-chapter timer counts each chapter boundary exactly once, and a timer left over after playback stops is disarmed.
- Widget controls no longer vanish after some updates; dark-mode icon tint restored.

### UI
- Settings redesigned into Material 3 sections.
- Covers animate between library and player, and the library remembers your scroll position.
- Refreshed listening statistics screen and editors.

---

## v1.23.1 — Media Button Hotfix

- Fixed Bluetooth headphones ignoring configured double/triple-click actions when their firmware reports taps as Previous/Next media keys.
- Physical keyboard Previous/Next keys still keep their literal behavior.

---

## v1.23 — Backup & Restore, Reliable Listening Log

### Backup & Restore
- **Back up to a folder you choose:** Pick any folder (SD card, cloud-synced, USB drive) and VoicePlus keeps timestamped backup files there — positions, bookmarks, listening history and stats, character lists, chapter-name fixes, hidden books, and your settings. Choosing a folder is all it takes: the first backup is written immediately.
- **Automatic and manual saves:** An automatic save is written about once a day (the newest 7 are kept); "Back up now" creates a manual save point that is never cleaned up and always captures the state as of that moment — including changes that touch only settings, hidden books, or the listening log.
- **Restore from a list:** Every save in the folder is listed with its date — restore the one you want, or delete saves you no longer need. Backups are never overwritten, so a failed write can't damage an existing good save.
- **Survives reinstall:** After an uninstall or a new phone, re-grant your audiobook folders and restore — books are matched back to their files, with anything unmatchable clearly listed instead of guessed.
- **Safety rails:** Every backup is verified after writing; unreadable files are skipped at restore time; backups from a newer app version are refused rather than half-read.

### Listening Log Reliability
- **Sessions survive being killed:** The in-flight session is checkpointed every 30 seconds, so a crash, force-stop, or reboot mid-listen now records the session (with an "Interrupted" badge) instead of losing it entirely.
- **Fixed listening not being recorded after swiping the app away** — the playback service could end up in a state where nothing was logged until the next reboot.
- **Fixed pauses sometimes not being recorded:** when the pause's auto-rewind made the player buffer for a moment, the session was never closed — it silently spanned the whole paused stretch and inflated listening stats.
- **Fixed stuttering playback fragmenting sessions** into pieces small enough to be discarded.
- **Fixed sleep-timer stops rewinding twice** and leaving a stray "position set" entry in the log; a sleep stop that never played also no longer mislabels the next session.
- **Switching books mid-play** now ends the previous book's session correctly instead of billing the time to the new book.
- **Chapter and bookmark jumps are labeled:** picking a chapter or opening a bookmark now shows as "Went to chapter" with the chapter name, instead of an anonymous "Jumped" entry — so the log no longer shows seeks you don't remember making.
- **"Resumed after sleep" marker:** a session started within an hour of a sleep-timer stop is chipped in the log, so in the morning you can tell where the timer stopped you (the Sleep entry) from listening that happened while dozing — and tap either to jump back.
- **Positions shown as time into the chapter** ("Chapter 6 · 0:15") instead of the raw file position, matching the player screen.
- Listening history, stats, and end-reason badges are now included in backups and survive restore without duplicating.

### Library
- **No more rescan on every visit:** returning to the library from a book or settings no longer re-scans your folders (and no longer flashes the progress bar) — the automatic scan now runs at most every 5 minutes. Adding or removing a folder, deleting a book, and restoring a backup still scan immediately.

### Playback
- **Smoother scrubbing:** fixed the seek slider jittering under your finger — the time label was resizing the track as its digits changed mid-drag — and the thumb no longer snaps back briefly after you release it.

### Bookmarks
- Fixed a crash when a bookmark pointed at a chapter that no longer exists; selecting such a bookmark now reports it as unavailable instead of seeking into nothing.
- Deleting a bookmark now offers Undo.
- Named bookmarks show their chapter and position underneath, so they stay locatable.
- Blank bookmark names are rejected, and the media-button quick bookmark confirms with a toast.

---

## v1.22 — Chapter Name Editor

### Chapter Name Editor
- **One-step number fix:** New "Edit chapter names" entry in the playback screen's overflow menu. A single offset control shifts every chapter number at once, for when an intro or prologue throws the count off by one, or a conversion tool renumbered the chapters.
- **Digits and words:** Recognizes both numerals ("Chapter 5") and English number words ("Chapter Five"), from one to one hundred.
- **Per-chapter overrides:** Rename any individual chapter by hand. Manual names take precedence over the offset.
- **Non-destructive and persistent:** Corrections are stored separately from your files, survive library re-scans, and never modify the audio. Reset everything or clear a single override at any time.
- **Applied everywhere:** Corrected names appear across the playback screen, bookmarks, the listening log, the home-screen widget, and Android Auto for one-file-per-chapter books.
- Available for books with more than one chapter mark.

### Use Folder Names Instead of File Tags (Experimental)
- Toggling this option now re-scans your library and updates existing books immediately, instead of only applying to newly added books.
- Tidied up the settings row layout and confirmation dialog wording.

---

## v1.21 — Bug fixes

- **Open Source Licenses screen:** Fixed crash that prevented the screen from opening on release builds.
- **Sleep Timer skip-reset:** Skipping forward or backward now resets the sleep timer when auto-reset is enabled, matching the existing behavior for volume changes and resuming from pause.

---

## v1.20 — Widget Overhaul, Quick Bookmark, Experimental Playback Persistence

### Widget Overhaul
- Consolidated to a single resizable widget showing cover, title, chapter, and skip controls.
- Configuration screen with live preview lets you adjust opacity and text scale per widget instance.
- Fixed widget icons disappearing in dark mode.

### Media Button Quick Bookmark
- New "Quick bookmark" action assignable to double or triple headset button click — saves a bookmark instantly without interrupting playback.

### Experimental Playback Persistence
- New Settings toggle (off by default). When on, position saves every 5 minutes instead of every second, reducing battery drain at the cost of up to 5 minutes of position loss if the app is force-killed.

---

## v1.19 — Dependency & Platform Updates

- Updated Kotlin, AGP, Compose, Media3, and other core dependencies to current stable versions.
- Improved chapter name detection for books with multiple audio files.
- Various stability and compatibility improvements.

---

## v1.18 — Battery Efficiency Optimization

- **Reduced position save frequency:** Position now saves every 1 second instead of every 400ms, reducing battery drain during playback.
- **Optimized database queries:** Added indexes on listening session queries for faster statistics lookups.
- **Streamlined statistics computation:** Stats calculations debounce updates, reducing CPU load.
- **Consolidated metadata extraction:** Audio files are now parsed once per scan instead of twice.

---

## v1.17 — N-Chapter Sleep Timer

- **Selectable chapter count:** The "End of Chapter" sleep timer now lets you choose how many chapters to play before pausing using `−` / `+` buttons.
- **Inclusive count:** The selected number includes the currently-playing chapter (e.g. `3` plays the current chapter and the next two, then pauses).
- **Persisted preference:** The chosen count is saved and restored when the dialog is reopened.
- **Live countdown badge:** The indicator above cover art shows "End of N Chapter(s)" and counts down as each chapter ends.
- **Scrubber fix:** Resolved a visual stutter when dragging the progress scrubber during playback.

---

## v1.16 — Sleep Timer Enhancements & Media Button Actions

### Sleep Timer Auto-Reset
- Timer resets to full duration when playback is paused and resumed.
- Timer resets to full duration when device volume is changed during an active timer.

### Customizable Media Button Actions
- **Double and triple click support** for headset play/pause button.
- Assignable actions: Skip Forward, Skip Backward, Skip Forward Chapter, Skip Backward Chapter, None.
- Works with both simple one-button headsets and multi-button headsets.

---

## v1.13 — Privacy & Clean Settings

### Analytics & Tracking — Fully Removed
- Removed Firebase Analytics, Crashlytics, and Remote Config entirely.
- No usage data, crash reports, or remote feature flags — zero external network calls.
- Removed analytics consent prompt from onboarding and analytics toggle from Settings.

### Settings Cleanup
- Removed external links to the upstream project's GitHub, support channels, translation platform, and FAQ.

---

## v1.0.0 — Foundation

### Character Lists
- Per-book character roster with reordering and deletion confirmation.

### Listening Logs & Statistics
- Session tracking with start time, end time, and duration logging.
- Statistics dashboard with charts and historical listening trends.

### Library Management
- Hide/remove books from the library with a dedicated Hidden Books management screen in Settings.
- Library sections remember their expanded/collapsed state across sessions.

### Playback & Widget
- Browse the library without interrupting playback.
- Home screen widget with skip labels and chapter indicator.
- Fixed chapter name parsing when the `TIT2` tag matched the album title.

---

*Forked from Voice v26.2.4*
