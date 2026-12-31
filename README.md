<p align="center">
  <img src="docs/icon.svg" width="128" height="128" alt="知了项目图标">
</p>

<p align="center">
  <a href="https://github.com/pixelbrook-lab/Zhiliao/releases"><img src="https://img.shields.io/github/v/release/pixelbrook-lab/Zhiliao?include_prereleases&amp;label=Release" alt="Release"></a>
  <a href="https://github.com/pixelbrook-lab/Zhiliao/releases"><img src="https://img.shields.io/github/downloads/pixelbrook-lab/Zhiliao/total?label=Downloads" alt="Downloads"></a>
  <a href="LICENSE.md"><img src="https://img.shields.io/github/license/pixelbrook-lab/Zhiliao?label=License" alt="License"></a>
  <br>
  <a href="#运行要求"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+"></a>
  <a href="#运行要求"><img src="https://img.shields.io/badge/targetSdk-37-3DDC84?logo=android&amp;logoColor=white" alt="Target API 37"></a>
  <a href="#运行要求"><img src="https://img.shields.io/badge/LSPosed%20API-102-4A90E2" alt="LSPosed API 102"></a>
  <a href="#非-root-免管理器一体包"><img src="https://img.shields.io/badge/LSPatch-1.2%20API%20102-FF6F00" alt="LSPatch 1.2 API 102"></a>
  <a href="#本地构建"><img src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&amp;logoColor=white" alt="Java 17"></a>
</p>

<div align="center">
  <h1>知了·独立版</h1>
  <p>基于 <a href="https://github.com/daxiaamu/Zhiliao">daxiaamu/Zhiliao</a> 和 <a href="https://github.com/shatyuka/Zhiliao">Shatyuka/Zhiliao</a> 维护的知乎净化模块，支持 Vector / LSPosed 和 LSPatch 内嵌模式。</p>
</div>

> 本项目仅用于学习、研究和改善个人阅读体验，与知乎无关。请遵守所在地法律法规及知乎服务协议。

---

## 独立包名与手动升级

从 `custom.12` 起，独立模块的 Android 包名为 `com.pixelbrook.zhiliao`。Vector、LSPosed 等按包名匹配仓库条目的管理器会把它与原包 `com.shatyuka.zhiliao` 分开识别。Java 源码命名空间和 Xposed 入口类名保持不变，方便合并上游代码。

独立模块不申请联网和安装其他应用的权限。模块内没有更新检查、下载器或云端适配配置。「关于」中的适配列表来自安装包，项目主页由浏览器打开。升级时从[本仓库的发行页](https://github.com/pixelbrook-lab/Zhiliao/releases)手动下载同包名、同签名的新版 APK。

- **从旧独立模块迁移**　先记下开关和自定义过滤规则，停用旧模块，再安装并启用「知了·独立版」。仅勾选知乎作用域，打开总开关并重新配置。确认生效后可卸载旧模块，保留旧模块时管理器仍可能对旧包提示更新。无需卸载官方知乎。
- **已用内嵌一体包**　外层包名仍为 `com.zhihu.android`，同签名旧版可尝试覆盖升级。内嵌模块随一体包更换。应用商店对知乎本身的更新提示由商店管理。

## 主要功能

### 临时文件清理

开启总开关后，在「临时文件」里点「请求清理」，再彻底退出并重新启动知乎。多次点击合并为一次。自动清理每次冷启动都会执行，静默开关只影响自动清理的结果提示。

从 `custom.13` 起，模块设置页为每次请求生成新编号。知乎主进程读取 Vector 的只读设置，在自己的私有目录中记录已接收的编号，再执行清理。旧版可能已完成删除却未能清除标记，升级时会忽略旧标记。如果旧请求还没执行，升级后请重新点击。执行中断后也需重新请求。清除知乎应用数据会同时清除已接收的编号。

清理范围仍限于知乎私有 `files` 目录下名称为日期（`YYYY-MM-DD`）、整数或 32 位十六进制串的文件和目录。清理时跳过符号链接，只统计删除成功的文件字节数。

### 首页浮层广告

「广告与启动」里的「移除信息流广告」同时控制首页图片浮层、第二屏浮层、透明视频和右下角广告挂件。知乎国内版 `11.19.0 (41910)` 的两条加载路径都在分发 `AdFeedFloat` 时清除首页素材，保留搜索字段和原有回调。已有缓存会在 `initData(String)` 处按接收类和广告位名称匹配，让知乎走无广告分支。此功能与底部悬浮推荐条、搜索页活动浮标分别控制。

Android 16 模拟器上用本地构造的广告数据对比过 `custom.11` 和 `custom.12`。旧版四个首页广告入口均返回可展示，新版均返回不可展示，搜索入口保持原有结果。小米 17 Pro 搭配 Vector 2.2 和官方知乎 41910 冷启动时记录到首页浮层过滤日志，当次首页没有可见广告控件。具体活动素材、其他投放周期和其他知乎版本仍需单独验证。

### 稳定性与兼容性
- **修复回答页过滤异常**。知乎交给 WebView 自行加载的请求保持原样。过滤回答中的搜索词时按实际字节数读取，超过 2 MiB 的响应保留原文，避免截断或补入空字符。
- **修复 `XposedBridge.hookAllMethods` 父类串台**：沿父类链 Hook 时新增签名去重、跳过继承静态方法及 `targetType.isInstance(param.thisObject)` 实例类型守卫，彻底根治误伤 `BaseObjectStdDeserializer.deserialize` 导致知乎 `11.19.0` 本地账号 `people` JSON 损坏、「我的」页报「似乎出了点问题...」以及冷启掉登录问题。
- **修复 `FeedTopHotBanner` 反序列化流错位**：改为 `afterHookedMethod` 置空并增加 `TemplateHeaderHolder` 视图折叠兜底。
- **修复只读 `RemotePreferences` 缓存异常**：`DexResolver` 写入只读远程偏好失败时自动回退至宿主本地 `SharedPreferences` 缓存，消除 Vector / LSPosed API 102 下的 `Read only implementation` 报错。
- **保留 Hook 原始类名**：在 `proguard-rules.pro` 增补 `-keepnames class com.shatyuka.zhiliao.hooks.*`，防止 R8 混淆破坏 `CompatibilityRegistry` 开关映射。
- **加固 `CustomFilter` 空指针防护**：为模板卡片与列表过滤补齐完整空值与下标边界检查。

### 知乎 11.19.0 (41910) 界面净化
设置页顶部独立新增 **「定制净化」** 分组，涵盖 18 项独立开关（前 17 项默认开启，第 18 项为实验性功能默认关闭，开启前弹窗说明与免责确认，Root 用户可随时按需单独启停）：
- **移除「左右滑动切换回答」**：彻底删除左右滑动切换回答功能及对应设置项，避免误触翻页。
- **移除下一个回答按钮**（`switch_nextanswer`）：全面拦截知乎 11.x 全系回答页悬浮「下一个回答」按钮。
- **隐藏关注页「发现好友」**（`switch_follow_discover_friend`）：屏蔽关注页顶部「发现好友」模块，保留「精选 / 最新 / 想法」。
- **隐藏顶部活动频道标签**（`switch_top_activity_tab`）：移除首页顶部导航栏左侧「年度趋势报告」等运营活动标签（`TopTabs.topActivity` 与 `tabType="activity"`），完整保留「关注 / 推荐 / 热榜」及自选频道。
- **隐藏顶部右侧「听」按钮**（`switch_top_audio`）：移除首页顶部导航栏最右侧「听」按钮，完整保留「频道编辑」。
- **隐藏推荐页顶部焦点横幅**（`switch_feed_focus_banner`）：移除推荐页顶部活动推广焦点图横幅（`AdFocusData` / `AdFocusView`）。
- **隐藏首页底部悬浮推荐条**（`switch_feed_float_tip`）：全链路拦截首页底部浮出的加号创作活动气泡（`Cross_PanelLifeCircle`、`BubbleView` / `BubbleViewNew`）、图文悬浮通知（`InternalNotificationManager`、`FloatNotificationManager`、`FloatNotificationViewTextLeft` / `Right`）、底部继续阅读浮卡（`GrowthReadingCardView`）、站内底部推送横幅（`BottomNotificationView`）与引导气泡（`UserGuideDelegate`）。
- **隐藏推荐卡片右下角关闭按钮**（`switch_feed_close_btn`）：精准移除 SDUI 推荐卡片右下角「×」（`Action$Type.Feedback`，含组合 `tailElement` 递归清理）不感兴趣按钮，防止滑动误触，完整保留赞同 / 收藏 / 评论。
- **隐藏卡片底部「正在热议」条**（`switch_hot_discussion_pill`）：同时移除推荐页卡片底部与热榜条目底部（`RankFeedContent.hotEvent`）的「🔥 … 人正在热议 >」胶囊条。
- **隐藏热榜顶部话题与专栏栏**（`switch_hot_top_clutter`）：一键移除热榜顶部 `#话题` 热门话题条、旧版四图标快捷栏（知乎日报 / 每周必看 / 活动广场）及「辟谣专区」（`BillboardLanternList` / `HotHeadLineHolder`），首屏直出纯热榜。
- **隐藏热榜 PK 投票卡片**（`switch_hot_vote_card`）：清空热榜条目内嵌的观点投票 / PK 卡片（`RankFeedContent.voteArea`，如「你觉得……好看吗？好看 / 不好看」），触发原生无投票折叠布局，零留白无闪退。
- **隐藏「我的」页推广服务卡**（`switch_mine_promo_widgets`）：隐藏横向服务区中的「知乎社交星系」「圈子广场」，完整保留「最近浏览」「我的书架」（会员卡「开通盐选会员」「开通知识会员」归属原有「隐藏会员卡片」`switch_vipbanner` 独立控制）。
- **隐藏评论区氛围满意度问卷**（`switch_comment_atmosphere`）：同时覆盖 OneRN（`OneRNCommentFragment`）与原生评论区（`CommentListFragment`），从 React Native 网络响应层（源头清洗 `atmosphere_voting_config`）与原生 `AtmosphereUIHelper` / `AtmosphereHolder` 多层拦截，彻底屏蔽一级评论与二级评论回复页中的「你对该内容下的评论氛围是否满意？」调查卡片。
- **隐藏搜索页「AI 搜索」开关**（`switch_search_ai`）：隐藏搜索框内的「AI 搜索」开关并启用知乎原生紧凑单行搜索栏，无双行留白、浅色与深色模式均保持一致。
- **隐藏搜索页「按住提问」按钮**（`switch_search_voice`）：移除搜索页底部悬浮的「按住提问」语音按钮，以及搜索结果页底部悬浮的「继续提问或按住说话」语音追问条。
- **隐藏搜索结果页活动浮标**（`switch_search_pendant`）：从搜索接口响应源头剥离活动挂件字段，并辅以视图层兜底，移除搜索结果页右下角「点击抽卡」等悬浮活动挂件。
- **屏蔽知乎版本更新与内测弹窗**（`switch_block_app_update`）：拦截首页冷启自动弹出的版本更新、内测 / 众测提示弹窗及后台静默下载 APK，同时完整保留知乎设置页内手动点击「检查更新」的入口。
- **屏蔽通知权限引导弹窗**（`switch_push_guide_dialog`）：拦截 `PushGuideDialogInterfaceImpl` 与 `FeedGuideOpenPushDialog`（安全回调 `onDialogDismiss` 避免阻塞弹窗队列），屏蔽消息页「开启私信通知」等催开推送弹窗。
- **屏蔽知+ 商业软文（实验）**（`switch_zhiplus_softad`，Root 模式默认关闭、点击开启前弹出说明与免责确认）：通过检测推荐流卡片下发的商业竞价与监播凭证（`Card.extra.promotion`、`ApiTemplateRoot.promotionExtra` / `brandPromotionExtra`、`TemplateRoot` / `RankFeed` 推广扩展，含竞价参数与知+ 回调），精准拦截伪装成普通「文章 / 回答」的知+ 商业软广，不误伤未投流的正常专栏文章。**实验免责提示**：仅对通过知乎商业系统投放的软文生效，未投流自然软广无法识别，且随服务端字段演变可能存在漏拦或极小概率误判，由用户知情自主开启。

### 非 Root 内嵌模式预设
- 模块自动识别 JingMatrix LSPatch 1.2（API 102）无管理器嵌入式运行态（`EmbeddedDefaultPreferences`）：当外部管理器未写入配置时，自动启用全套去广告、界面净化、弹窗拦截与实验性知+ 商业软文过滤预设（不误伤视频/文章/想法等常规内容；安装使用免 Root 一体包即视为已知悉实验性知+ 过滤边界与免责说明），实现非 Root 手机单包安装、开箱即用；若通过管理器显式写入设置，则始终以用户配置为准。

---

## Releases 三件套说明

每次正式发版在 [GitHub Releases](https://github.com/pixelbrook-lab/Zhiliao/releases) 同时提供以下三个文件（及 `SHA256SUMS.txt`）：

| 文件名 | 适用人群 | 说明 |
| --- | --- | --- |
| `Zhiliao_<版本>.apk` | **Root（Vector / LSPosed API 102）用户** | 独立知了改造模块，配合官方原版知乎使用，可在知了 App 内自由开关各项功能 |
| `Zhihu_11.19.0_41910_official.apk` | **Root 用户 / 存档备份** | 知乎国内版 `11.19.0 (41910)` 官方原版安装包（官方原签 `CN=Zhihu`，未经任何修改） |
| `Zhihu_11.19.0_41910_Zhiliao_<版本>_lspatch.apk` | **非 Root 手机用户（免模块开箱即用）** | 使用 JingMatrix LSPatch v1.2-492（API 102，`-l 2` 签名绕过）将知了改造版内嵌进知乎 `11.19.0` 的一体包 |

---

## 安装与使用

### 方式一：Root / Vector / LSPosed 用户
1. 保留已安装的官方知乎，从 [GitHub Releases](https://github.com/pixelbrook-lab/Zhiliao/releases) 下载独立模块 `Zhiliao_<版本>.apk`。已安装 `custom.12` 的用户可直接覆盖升级。
2. 在 Vector / LSPosed（需支持 libxposed API 102）中启用「知了·独立版」，作用域仅勾选知乎 `com.zhihu.android`。
3. 如通过 ADB 安装模块或知乎，**建议附加 `--no-incremental`** 以避免部分 ROM 增量挂载（`incfs`）导致框架跳过注入。
4. 打开「知了·独立版」开启总开关与所需选项，强停并重启知乎即可生效。

### 方式二：非 Root 免管理器一体包
1. 需要 Android 9 或以上、支持 `arm64-v8a` 的设备。若已装官方知乎，两者签名不同，无法直接覆盖。切换前请备份草稿等本地数据并确认能重新登录，卸载会清除原应用数据。
2. 从 [GitHub Releases](https://github.com/pixelbrook-lab/Zhiliao/releases) 下载文件名以 `_lspatch.apk` 结尾的一体包。[custom.12](https://github.com/pixelbrook-lab/Zhiliao/releases/tag/v26.12.15-custom.12) 提供一体包，`custom.13` 只更新独立模块。已装本项目同签名旧版一体包的用户可以直接尝试覆盖安装。
3. 一体包内置知了和预设，无需另装管理器或模块。后续升级请手动下载新版一体包。

---

## 运行要求

- 独立模块要求 Android 8.0（API 26）及以上。一体包要求 Android 9（API 28）及以上且支持 `arm64-v8a`。
- Root 模块模式需支持现代 libxposed API 102 的 Vector / LSPosed 框架
- 当前深度实测适配版本：知乎国内版 `11.19.0 (41910)`（其他 11.x 版本可通过内置兼容配置与 DexKit 自动回退适配）

---

## 本地构建与内嵌打包

### 构建模块（JDK 17 + Android SDK）

```bash
git clone --recurse-submodules https://github.com/pixelbrook-lab/Zhiliao.git
cd Zhiliao
./gradlew testDebugUnitTest assembleRelease
python3 scripts/verify_module.py app/build/outputs/apk/release/Zhiliao_*.apk --aapt2 /path/to/build-tools/aapt2
```

构建检查会读取 APK 的包名、合并后的权限、作用域和内置适配表。用 `ZHILIAO_TEST_JAR` 指向本地的 `Zhihu-domestic 41910.jar` 可以运行对应版本的兼容性测试。未提供该文件时，依赖它的测试会跳过。

### 使用 JingMatrix LSPatch v1.2（API 102，需 JDK 21）制作免 Root 一体包

```bash
java -jar lspatch-v1.2-492-release.jar Zhihu_11.19.0_41910_official.apk \
  -m Zhiliao_26.12.15-custom.13.apk \
  -l 2 \
  -k <keystore.jks> <storePass> <alias> <keyPass> \
  -f -o output/
```

---

## 致谢与许可

- 原作：[Shatyuka/Zhiliao](https://github.com/shatyuka/Zhiliao)（[向原作者捐赠](https://github.com/shatyuka/Zhiliao/wiki/Donate)）
- 上游现代 API 102 维护分支：[daxiaamu/Zhiliao](https://github.com/daxiaamu/Zhiliao)
- 非 Root 内嵌引擎：[JingMatrix/LSPatch](https://github.com/JingMatrix/LSPatch)（v1.2 API 102）
- 本项目依据 [GNU General Public License v3.0](LICENSE.md) 开源。
