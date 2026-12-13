# 🧩 33IQ Next

**简体中文** | [English](README.en.md)

[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.x-blue.svg)](https://kotlinlang.org)
[![AGP](https://img.shields.io/badge/AGP-8.x-blue?style=flat)](https://developer.android.com/studio/releases/gradle-plugin)
[![Gradle](https://img.shields.io/badge/Gradle-9.x-blue?style=flat)](https://gradle.org)

[33IQ](https://www.33iq.com)（智力题 / 推理题社区）的**非官方第三方 Android 客户端**，仅用于个人学习与技术研究。

33IQ 没有公开的第三方 API，本应用访问的是移动浏览器同样能拿到的服务端渲染页面（使用 [Jsoup](https://jsoup.org/) 解析），以及官方 App 自身在用的少量 JSON 接口。

> **免责声明**：本项目与 33IQ 无任何隶属、认可或合作关系。题目内容、图片与账号数据均归 33IQ 及其用户/作者所有。请勿用本应用进行大规模抓取、绕过付费内容或二次分发 —— 参见[项目边界与限制](#项目边界与限制)。

## 目录

- [应用截图](#应用截图)
- [功能范围](#功能范围)
- [数据是怎么来的](#数据是怎么来的)
- [已知限制](#已知限制)
- [技术栈](#技术栈)
- [架构](#架构)
- [Gradle 配置](#gradle-配置)
- [代码校验](#代码校验)
- [项目边界与限制](#项目边界与限制)
- [快速开始](#快速开始)
- [构建与签名](#构建与签名)
- [路线图](#路线图)
- [致谢](#致谢)
- [许可证](#许可证)

## 应用截图

| 题库 Feed | 库 · 历史记录 |
|---|---|
| <img src="docs/screenshots/feed.jpg" width="280" alt="题库列表" /> | <img src="docs/screenshots/library-history.jpg" width="280" alt="历史记录" /> |

## 功能范围

- **题库 Feed** —— 按分类浏览题目（侦探推理 / 逻辑思维 / 脑筋急转弯 / 知识百科 / …），无限滚动加载
- **搜索** —— 基于 33IQ 自身搜索页的关键词搜索
- **题目详情** —— 标题、标签、作者、统计数据、选项（若有）、解析、评论数
- **答题** —— 提交选择题或开放式作答，由服务器真实判分（对/错 + 学识增减均以服务器返回为准）
- **查看提示 / 解析** —— 走 33IQ 自己的付费流程：先取价 → 明确确认 → 需要时付费 → 显示内容
- **词库题** —— 服务器返回候选字块时使用点选式作答界面
- **收藏与历史** —— 完全本地（Room）的收藏夹与答题历史，可按答对/答错/仅看解析筛选，无需登录即可使用
- **登录** —— 通过 33IQ 自身的登录接口登录，会话 Cookie 持久化保存
- **每日签到** —— 存在已验证会话时，启动应用自动完成当天签到（按 Asia/Shanghai 日历日，每天一次）
- **设置** —— 会话/账号状态、浅色/深色/跟随系统主题、开源许可、免责声明

## 数据是怎么来的

33IQ 并未面向第三方客户端公开任何文档化的 API。本项目最初完全依靠**公开的服务端渲染 HTML**（页面源码、内嵌脚本和站点自身的 AJAX 请求）来获取数据；后来一位贡献者提供了官方 33IQ Android App 真实流量的抓包分析包，才确认了一个仅靠猜测无法得知的细节：**同一个 URL**，在带上正确的查询参数时会返回结构清晰的 **JSON**，而不是网页 HTML。

出于对 33IQ 的尊重，本 README 不再罗列具体的接口地址与字段名；它们只保留在代码与代码注释里。客户端明确处理的两个站点特性值得一提：

- 站点 HTML 以 **GBK**（而非 UTF-8）编码返回，网络层会按站点实际编码解码请求与响应。
- 看起来像自动化的请求可能被重定向到登录墙，客户端会识别这种情况并抛出明确的异常，而不是把登录页错当成内容解析。

那份抓包资料是**做过隐私脱敏**的结构分析包（只有请求/响应结构与字段名，没有头部与正文的真实值），因此其中出现、但当前功能用不到的部分被记入[路线图](#路线图)而非直接接入。数据层被隔离在仓库接口之后，后续若有更精确的实现，可以替换而不动 UI。

## 已知限制

2026 年 12 月 13 日已通过公开请求核对手机及桌面列表、分类和最新列表的前两页、题目详情与游客状态，并提供可离线运行的脱敏回放测试。本轮没有登录真实账号，没有提交答案或购买提示、解析。需要账号的流程保留现有实现与单元测试，实时验证范围见下表。

| 能力 | 状态 | 说明 |
|---|---|---|
| 登录失败判定 | ⚠️ 未完全验证 | 从未抓到失败登录，错误状态串是推测；无法确认的登录状态一律显示「未验证」，不当成成功 |
| 搜索 | ⚠️ 登录后结果待验证 | 公开请求收到登录墙，界面会引导登录并在成功返回后继续原关键词或分页；已验证状态处理，未使用真实账号复测结果页 |
| 翻页 | ✅ 公开样本已验证 | 手机、桌面、最新与分类列表的前两页已核对并离线回放；优先使用站点下一页链接，处理重复题目与无效链接 |
| 每日签到 | ⚠️ 未完全验证 | 抓包只确认了 HTTP 200，成功状态串未知；非错误响应即视为完成，每个 Asia/Shanghai 日历日最多一次 |
| 开放式答题 | ⚠️ 未完全验证 | 抓到的提交样本都是选择题 |
| 已答标记 | ⚠️ 仅本地 | 没有服务器历史接口，网页端/其他设备的记录显示为「未知」，不等于未作答 |
| 评论列表 | ❌ 未实现 | 抓包中没有评论列表接口，只显示评论数 |
| 服务器端收藏 | ❌ 未实现 | 抓包中没有收藏接口，收藏仅保存在本地 |

> **会真实扣学识**：查看提示/解析调用的是 33IQ 自己的付费接口，会扣除当前登录账号的学识。

### 列表刷新与本地进度

- 下拉刷新重载第一页；重新进入或切换分类同样从第一页开始；从后台返回不会自动替换列表。
- 上滑加载使用站点自身的下一页链接，只与当前列表去重。出现可见新内容会重置自动扫描预算，因此正常浏览不会被固定页数限制；全重复/全隐藏的扫描有上限并提供「继续」操作。
- 「隐藏已答/已看解析」是持久化的设备偏好；被隐藏的卡片仍保留在当前批次里，关掉开关即可重新出现。
- 答对、答错、重复提交都确认「已作答」；「已看解析」是**独立**的另一种限制（看过解析无法再答题），两者可能同时存在。网络错误、无法识别的响应与答题次数限制都不会确认任何一种状态。本地只保存题目 ID 与偏好，不保存提交过的答案内容。
- 已验证登录使用服务器 UID 做账号隔离；没有 UID 的历史会话使用独立的匿名命名空间，之后的登录不会把它错误地并入某个账号。网页端/其他设备/旧版本的历史不会被导入，本地缺记录会在详情页标为「未知」。

### 安全地查看解析

- 「查看提示」与「查看解析」是两个独立操作；打开或取消价格弹窗都不会付费或获取答案。即使报价为 0 也需要确认，因为查看解析会使该题无法再作答并影响错题统计。
- 报价中的价格原样展示，不做客户端硬编码或按会员身份换算；付费前会重新取价，条款变化需要重新确认。
- 付费请求中断（超时、异常响应、进程被杀）后，恢复时只重新请求「显示」，不会重复付费；无法恢复时提示去网页端核对。付费 POST 不会被自动重试或重放。

## 技术栈

**核心：**
- **[Kotlin 2.x](https://kotlinlang.org/)** —— Coroutines、Flow、KSP、Serialization
- **[Jsoup](https://jsoup.org/)** —— HTML 解析（33IQ 无公开 API，仅在确认过的地方使用官方 App 的 JSON 接口）

**Android Jetpack：**
- **[Compose](https://developer.android.com/jetpack/compose)** + **[Navigation Compose](https://developer.android.com/jetpack/compose/navigation)**（类型安全路由）
- **[ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel)**、**[Room](https://developer.android.com/jetpack/androidx/releases/room)**（本地收藏与历史）、Core Splashscreen

**网络与图片：**
- **[OkHttp](https://square.github.io/okhttp/)** —— 带持久化 Cookie Jar，保持会话
- **[Coil 3](https://github.com/coil-kt/coil)** —— 图片加载（复用同一 OkHttp 栈）

**依赖注入：** **[Koin](https://insert-koin.io/)**

**架构：** Clean Architecture（每个模块自带 Presentation/Domain/Data 层）+ Single Activity + MVVM/MVI

**代码质量：** Konsist（架构与约定测试）、Ktlint、Detekt、Spotless

## 架构

项目保留了所 fork 骨架的模块化 Clean Architecture（源自 [android-showcase](https://github.com/igorwojda/android-showcase)），把数据源从音乐 API 换成了 33IQ。

### 模块划分

- **`app`** —— 导航图、DI 装配、主题
- **`feature-feed`** —— 题目列表 / 搜索 / 详情（「题库」体验）
- **`feature-favourite`** —— 本地收藏与历史（Room）
- **`feature-auth`** —— 登录界面
- **`feature-settings`** —— 主题、会话/账号、许可、免责声明
- **`feature-base`** —— 各 feature 共用的 `BaseViewModel`/`Result`/组件
- **`library-network`** —— 33IQ 的 HTTP/解析层（编码感知的客户端、Cookie 持久化、会话管理、每日签到）
- **`library-test-utils`** —— 共用测试工具

```
feature-feed ──▶ feature-favourite
     │                  │
     ├──▶ library-network            (feature-settings、feature-auth 同样依赖)
     └──▶ feature-base ◀── (所有 feature 模块)
app ──▶ feature-feed, feature-favourite, feature-auth, feature-settings, library-network
```

### Feature 模块内部结构

**Presentation 层**：`MVVM` + `MVI`，ViewModel 暴露单一的不可变 UI State 流，`Action` 把当前状态归约为下一个状态；`@Composable` 只负责渲染状态并把用户意图回传。

**Domain 层**：独立于 Data/Presentation，`UseCase` 承载业务逻辑，`Repository` 接口让领域层与「数据具体怎么拿」解耦。

**Data 层**：`feature-feed` 的列表与搜索来自 HTML 解析，详情来自官方 App 面向的 JSON，远程数据源为两者构造正确的请求并把解析放到调用方线程之外；`feature-favourite` 的数据源是本地 Room 数据库。

### `library/network`

所有与 `www.33iq.com` 通信相关的代码都集中在这里，与 UI 完全隔离：编码感知的 HTTP 客户端与登录墙检测、跨重启保持会话的持久化 Cookie Jar，以及「我是否已登录」的唯一事实来源 —— 会话状态由站点自身的访客探测结果分类为已登录 / 访客 / 未知（HTTP 200 或仅仅持有 Cookie 都不算登录证明），探测失败则保持上一次已验证的状态不变。

## Gradle 配置

- **依赖管理**：使用 Gradle [version catalog](gradle/libs.versions.toml) 统一管理各模块依赖版本。
- **约定插件**：[convention plugins](build-logic/src/main/kotlin/com/jiugjk/iq33/buildlogic) 统一 `application`/`feature`/`library`/`kotlin`/`test`/`detekt`/`spotless` 等构建配置，让各模块的 `build.gradle.kts` 保持精简。
- **类型安全的项目引用**：

```kotlin
implementation(projects.feature.feed)
implementation(projects.library.network)
```

## 代码校验

```bash
./gradlew konsist-test:test --rerun-tasks           # 架构与约定校验
./gradlew lintDebug                                 # Android Lint
./gradlew detektCheck                               # 复杂度与风格检查
./gradlew spotlessCheck                             # 格式校验
./gradlew testDebugUnitTest -x konsist-test:test    # 单元测试
./gradlew :app:bundleDebug                          # 产物构建验证
```

CI（`.github/workflows/check.yml`）在每次推送时运行同样的检查。原模板里「每个类都必须有对应单测」的 Konsist 门禁已移除。

## 项目边界与限制

- **与 33IQ 无关联。** 这是个人学习性质的逆向练习，不是内容再分发，也不是商业产品。
- **本就没有可用的公开 API。** 数据层依赖解析 33IQ 自己的公开页面，站点改版可能导致功能失效。
- **不绕过付费。** 查看解析/提示走官方付费流程，真实扣学识。
- **请善待 33IQ 的服务器。** 本客户端发出的请求与移动浏览器同量级，请不要改造它来高频抓取。

## 快速开始

**前置条件：** Android Studio、JDK 17+、Android SDK（compileSdk 36）。

```bash
git clone https://github.com/jiugjk/33IQ-Next.git
# 在 Android Studio 中打开：File -> Open -> 选择克隆下来的目录
```

默认构建直接访问 `https://www.33iq.com`，浏览题目不需要 API Key。登录凭据发送到构建时配置的服务地址，登录页面会显示目标地址。

### 配置服务地址

网络路由集中在 `library/network` 的 `IqApiEndpoints`。默认服务地址是 `https://www.33iq.com`。如果部署了保持现有路径与请求格式兼容的服务，可以在构建时覆盖基础地址。

```bash
./gradlew :app:assembleDebug -PiqApiBaseUrl=https://api.example.com/v2
```

也可以设置 `IQ_API_BASE_URL` 环境变量。基础地址必须使用 HTTPS，可包含路径前缀，但不能包含账号密码、查询参数或片段。Cookie、会话偏好、答题记录与收藏按完整服务地址隔离，包含主机、端口和路径前缀。默认站点保留已有存储名称。该配置只切换地址，现有客户端仍使用已实现的路径、字段、GBK 编码和响应格式。若新接口采用不同协议或字段，需要按其接口文档补充对应的数据源适配。登录凭据会发送到此配置地址，使用自定义地址前请确认服务可信。

### 本轮接口适配与验证

本轮根据公开站点实际响应调整了手机与桌面卡片解析、最新列表排序、GBK 分类路径编码、评论字段与缩写统计值。没有发现可据以迁移的独立新 API 域名，因此默认地址保留当前可读取的官方站点。自定义地址配置面向保持现有协议的服务，不能自动转换全新的接口协议。

可执行以下命令检查代码、运行调试及发布单元测试并生成两种构建。脱敏样本随源码提供，不需要额外配置抓取目录。

```bash
./gradlew spotlessCheck detektCheck test lintDebug :app:assembleDebug :app:assembleRelease
```

网络回放样本及说明位于 `feature/feed/src/test/resources/protocol`。本轮设备界面验证因本机缺少可用的模拟器硬件加速、软件模式启动崩溃而未完成。

## 构建与签名

两个 CI 工作流（`build.yml` 手动或在特性分支运行，`check.yml` 在 PR 和推送到 `main` 时运行）都会同时构建 `:app:assembleDebug` 与 `:app:assembleRelease`，并把 APK 作为产物上传。每次都构建 release，是为了让只在该构建类型生效的 R8 与资源压缩持续受检，而不是等到真正需要发布时才第一次踩坑。

签名材料从环境读取，绝不会存进本仓库。配置以下四个仓库 Secret 即可让 CI 对产物签名：

| Secret | 内容 |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | keystore 本体的 base64（`base64 -w0 upload-keystore.jks`） |
| `SIGNING_KEYSTORE_PASSWORD` | keystore 密码 |
| `SIGNING_KEY_ALIAS` | keystore 内的 key 别名 |
| `SIGNING_KEY_PASSWORD` | 该 key 的密码 |

工作流会在任务期间把 keystore 解码到 runner 的临时目录，两种构建类型共用这把 key，因此后续 CI 产物可以互相覆盖安装，而不会因签名不一致被拒绝。

缺少这些 Secret 也不会失败：fork 的 PR（GitHub 不会下发 Secret）或全新克隆照样能构建 —— debug 使用 AGP 生成的临时 key，release 产出 `app-release-unsigned.apk`。

本地可以把同样的四个值写进 `~/.gradle/gradle.properties`（`signingKeystoreFile`、`signingKeystorePassword`、`signingKeyAlias`、`signingKeyPassword`，此处是路径而非 base64），或导出为 `SIGNING_KEYSTORE_FILE`、`SIGNING_KEYSTORE_PASSWORD`、`SIGNING_KEY_ALIAS`、`SIGNING_KEY_PASSWORD` 环境变量。

## 路线图

- 在真实账号下验证服务器端「收藏」与评论发表/评论列表能力，并接到已有的仓库接口后面
- 在可用的实时会话下复验翻页行为：优先使用列表自身广告的同站链接，不可用时回退旧的页码协议，全重复响应停止继续请求
- 找到只读的历史答题状态来源，补足本地的已答标记
- 接入抓包中出现但当前功能尚未使用的能力（通知数、签到历史、关注动态更新等）
- 确认登录失败时的错误状态串（目前只抓到过成功登录），并补全账号学识值的展示
- 在用户明确同意下于真机验证解析查看流程；绝不假设「答对过」或「看过」就意味着免费，一律以服务器报价为准
- 确认开放式（非选择题）答案提交（所有抓到的提交样本都是选择题）
- 海龟汤类猜谜玩法、考场/竞技模式 —— 尚未建模

## 致谢

模块化 Clean Architecture 骨架（build-logic 约定插件、基础 ViewModel/状态模式、Konsist 规则）改编自 Igor Wojda 的 [android-showcase](https://github.com/igorwojda/android-showcase)（MIT 许可）。

上文提到的真实 JSON 详情接口、正确的登录字段以及访客检测能力，来自项目维护者贡献的官方 33IQ Android App 真实流量抓包；后续一次真实登录会话（答题、买提示、看解析）的抓包确认了答题与付费显示流程，以及真实的登录成功响应结构。

## 许可证

```
MIT License

Copyright (c) 2025 Igor Wojda (original android-showcase skeleton)
Copyright (c) 2026 33IQ Next contributors (33IQ-specific code)

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction, including
without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to
the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial
portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN
NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
WHETHER IN AN ACTION OF TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

本项目与 33IQ 无任何隶属关系。所有题目内容、商标与账号数据均归 33IQ 及其各自所有者所有。
