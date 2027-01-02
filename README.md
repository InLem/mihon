<div align="left">
<p><strong>此修改版目前強化以下項目：</strong></p>
<ol>
<li>修正大型 GIF 在閱讀時可能造成記憶體不足（OOM）的問題，限制離屏動畫解碼並釋放不需要的動畫資源。</li>
<li>改善圖片邊緣自動裁切，減少邊緣文字或浮水印造成裁切失敗的情況。</li>
<li>改善 Webtoon 長圖與 GIF 的記憶體管理：提早預載前方頁面、依裝置記憶體回收離屏長圖，並延後離屏 GIF 解碼、限制保留數量，以降低長時間捲動時的記憶體壓力。</li>
<li>新增 Android Intent，可由 MacroDroid 等自動化工具在背景觸發書架更新檢查，無需開啟 Mihon 主畫面。
  <ul>
    <li>意圖類型：Broadcast（廣播）</li>
    <li>Action：<code>app.mihon.mod.action.CHECK_LIBRARY_UPDATES</code></li>
    <li>Package：<code>app.mihon.mod</code></li>
    <li>Class：<code>eu.kanade.tachiyomi.data.library.LibraryUpdateReceiver</code></li>
    <li>不需要設定 Extras。</li>
    <li>ADB 設定：先在手機開啟「開發人員選項」中的「USB 偵錯」，連接電腦並允許該電腦進行 USB 偵錯，再於電腦的終端機／命令提示字元執行：
      <pre><code>adb shell am broadcast -a app.mihon.mod.action.CHECK_LIBRARY_UPDATES -n app.mihon.mod/eu.kanade.tachiyomi.data.library.LibraryUpdateReceiver</code></pre>
    </li>
  </ul>
</li>
</ol>
</div>


---

<div align="center">

<a href="https://mihon.app">
    <img src="./.github/assets/logo.png" alt="Mihon logo" title="Mihon logo" width="80"/>
</a>

# Mihon [App](#)

### Full-featured reader
Discover and read manga, webtoons, comics, and more – easier than ever on your Android device.

[![Discord server](https://img.shields.io/discord/1195734228319617024.svg?label=&labelColor=6A7EC2&color=7389D8&logo=discord&logoColor=FFFFFF)](https://discord.gg/mihon)
[![GitHub downloads](https://img.shields.io/github/downloads/mihonapp/mihon/total?label=downloads&labelColor=27303D&color=0D1117&logo=github&logoColor=FFFFFF&style=flat)](https://mihon.app/download)

[![CI](https://img.shields.io/github/actions/workflow/status/mihonapp/mihon/build.yml?labelColor=27303D)](https://github.com/mihonapp/mihon/actions/workflows/build_push.yml)
[![License: Apache-2.0](https://img.shields.io/github/license/mihonapp/mihon?labelColor=27303D&color=0877d2)](/LICENSE)
[![Translation status](https://img.shields.io/weblate/progress/mihon?labelColor=27303D&color=946300)](https://hosted.weblate.org/engage/mihon/)

## Download

[![Mihon Stable](https://img.shields.io/github/release/mihonapp/mihon.svg?maxAge=3600&label=Stable&labelColor=06599d&color=043b69)](https://mihon.app/download)
[![Mihon Beta](https://img.shields.io/github/v/release/mihonapp/mihon-preview.svg?maxAge=3600&label=Beta&labelColor=2c2c47&color=1c1c39)](https://mihon.app/download)

*Requires Android 8.0 or higher.*

## Features

<div align="left">

* Local reading of content.
* A configurable reader with multiple viewers, reading directions and other settings.
* Tracker support: [MangaBaka](https://mangabaka.org), [MyAnimeList](https://myanimelist.net/), [AniList](https://anilist.co/), [Kitsu](https://kitsu.app/), [MangaUpdates](https://mangaupdates.com), [Shikimori](https://shikimori.one), [Bangumi](https://bgm.tv/), and [Hikka](https://hikka.io/) support.
* Categories to organize your library.
* Light and dark themes.
* Schedule updating your library for new chapters.
* Create backups locally to read offline or to your desired cloud service.
* Plus much more...

</div>

---

## InLem Custom Build

The following changes are specific to this fork and are maintained separately from the official Mihon feature list:

* **GIF memory optimization:** limit active animation decoding to nearby pages and release off-screen animation resources to reduce memory pressure while scrolling.
* **Webtoon image memory management:** preload pages ahead of the viewport, recycle off-screen long-image bitmaps according to available device memory, and reload them when needed.
* **Webtoon GIF handling:** delay decoding until an animated page approaches the screen, keep a bounded number of off-screen GIFs, and release older animations when memory is tight.
* **Intent automation:** support background library-update checks through Android intents; the custom app uses a separate application ID (`app.mihon.mod`) so it can coexist with the official Mihon app.

## Contributing

[Code of conduct](./CODE_OF_CONDUCT.md) · [Contributing guide](./CONTRIBUTING.md)

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change.

Before reporting a new issue, take a look at the [FAQ](https://mihon.app/docs/faq/general), the [changelog](https://mihon.app/changelogs/) and the already opened [issues](https://github.com/mihonapp/mihon/issues); if you got any questions, join our [Discord server](https://discord.gg/mihon).


### Repositories

[![mihonapp/website - GitHub](https://github-stats-extended.vercel.app/api/pin/?username=mihonapp&repo=website&bg_color=161B22&text_color=c9d1d9&title_color=0877d2&icon_color=0877d2&border_radius=8&hide_border=true&description_lines_count=2)](https://github.com/mihonapp/website/)
[![mihonapp/bitmap.kt - GitHub](https://github-stats-extended.vercel.app/api/pin/?username=mihonapp&repo=bitmap.kt&bg_color=161B22&text_color=c9d1d9&title_color=0877d2&icon_color=0877d2&border_radius=8&hide_border=true&description_lines_count=2)](https://github.com/mihonapp/bitmap.kt/)

### Credits

Thank you to all the people who have contributed!

<a href="https://github.com/mihonapp/mihon/graphs/contributors">
    <img src="https://contrib.rocks/image?repo=mihonapp/mihon" alt="Mihon app contributors" title="Mihon app contributors" width="800"/>
</a>

### Disclaimer

The developer(s) of this application does not have any affiliation with the content providers available, and this application hosts zero content.

### License

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
</pre>

</div>
