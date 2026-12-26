# 10 · iOS（iPhone / iPad）客户端源码说明

> 状态：源码完整可读，**未在 Xcode 中编译验证**（交付环境无 macOS）。
> 工程用 XcodeGen 描述，不提交 `.xcodeproj`，避免二进制工程文件冲突。

## 1. 工程位置与技术栈

```
ios/
├─ project.yml                      XcodeGen 工程描述（bundle、版本、Info.plist 键）
└─ VillageApp/
   ├─ App/
   │  ├─ VillageApp.swift           @main，注入 AppSession
   │  └─ RootView.swift             按登录态切页 + 配色 Palette
   ├─ Core/
   │  ├─ AppConfig.swift            默认域名、wsAuthFrame 开关、心跳/重连、2000 字上限
   │  ├─ Store.swift                UserDefaults：令牌、设备号、域名、成员号
   │  ├─ APIClient.swift            URLSession + async/await，统一 ApiResp 解包
   │  ├─ SocketClient.swift         URLSessionWebSocketTask，AUTH 首帧 + 心跳 + 重连
   │  └─ Models.swift（见 APIClient.swift 内）  数据模型
   └─ Features/
      ├─ Login/LoginView.swift      注册 / 查状态 / 迁移码
      ├─ Home/HomeView.swift        主壳三页签 + 提示条 + 会话列表
      ├─ Feed/FeedDetailView.swift  议事详情、表决、实名意见
      ├─ Chat/ChatView.swift        聊天
      └─ Me/{MeView,ModerationView}.swift  我的、言论限制
```

- 语言：Swift 5.9 + SwiftUI，**最低 iOS 16**
- bundle：`com.village.cunwu`，版本 `0.2.15` / build `17`
- 依赖：**零三方依赖**（不用 CocoaPods / SPM 包），只用系统 Foundation / SwiftUI
- 并发：`async/await` + `@MainActor` 的 `AppSession`，无 Combine 管道

## 2. 各文件职责

### 2.1 工程描述 `project.yml`

```yaml
name: VillageApp
options:
  bundleIdPrefix: com.village
  deploymentTarget: { iOS: "16.0" }
settings:
  base: { MARKETING_VERSION: "0.2.15", CURRENT_PROJECT_VERSION: "17", SWIFT_VERSION: "5.9" }
targets:
  VillageApp:
    type: application
    platform: iOS
    sources: [VillageApp]
    settings:
      base:
        PRODUCT_BUNDLE_IDENTIFIER: com.village.cunwu
        INFOPLIST_KEY_CFBundleDisplayName: 村民议事
        INFOPLIST_KEY_NSAppTransportSecurity_NSAllowsArbitraryLoads: NO   # 禁明文
```

`INFOPLIST_KEY_*` 由 Xcode 自动生成 Info.plist，仓库里不需要 Info.plist 实体文件。
`NSAllowsArbitraryLoads: NO` 与安卓 `network_security_config` 同口径：**只允许 https / wss**。

### 2.2 `App/`

| 文件 | 职责 |
|---|---|
| `VillageApp.swift` | `@main`，创建 `@StateObject AppSession`，`.task { await session.restore() }` 启动时用本机令牌换身份 |
| `RootView.swift` | `loading / loggedOut / loggedIn` 三态切页；`loggedIn` 外挂 `NavigationStack`；`Palette` 集中配色（米白底 `#FBF7F0`、赭红 `#8C3B2E`、墨字 `#2B2622`） |

### 2.3 `Core/`

| 文件 | 关键点 |
|---|---|
| `AppConfig.swift` | `defaultBaseURL`（部署时改）；`wsAuthFrame = true`（v0.2.15 起 AUTH 帧，令牌不进 URL）；`maxMessageLength = 2000`；心跳 25s；重连 5s |
| `Store.swift` | `baseURL` 写入时自动去尾部 `/`；`deviceId` 首启生成（`ios-<时间戳>-<随机>`），**卸载重装即变 → 服务端回到待核验**；`clearSession()` 只清令牌与成员号，不清域名 |
| `APIClient.swift` | 统一 `request<T>`：拼 `Authorization: Bearer`、JSON body、按 **HTTP 状态码**优先判错（401/403/413/429/500），失败再读 `body.msg`；`AnyEncodable` 支持不同 Body |
| `SocketClient.swift` | `URLSessionWebSocketTask` 连 `wss://域名/ws`；连上**立即发** `{"type":"AUTH","token":…}`（服务端 5 秒内收不到就断）；25s `PING`；收到 `.failure` 后 5 秒重连，`disconnect()` 后不再重连 |

**AUTH 帧顺序很关键**：`startHeartbeat()` 在 `resume()` 之后立刻执行，AUTH 是第一条发出的消息；
不发 AUTH 或发晚了，服务端按未认证连接处理，`CHAT` 会被拒。

### 2.4 `Features/`

| 页面 | 内容 |
|---|---|
| `LoginView` | 三态（注册 / 查审核状态 / 迁移码），服务端地址可改；注册字段：昵称、真名、出生年份、手机号；迁移码输 8 位、大写后提交；页面底部固定「不设密码」与「不要发私密内容」说明 |
| `HomeView` | 顶部在线状态（在线/离线·只读缓存）+ 提示条（`/api/alerts`）+ 三页签：村务列表（`/api/feed`，下拉刷新）、消息（`MessageTabView` 会话列表）、我的 |
| `FeedDetailView` | 正文、选项单选、票数、个人意见（实名公示）、提交、意见列表、**免责声明**（服务端下发 `disclaimer`，原样显示） |
| `ChatView` | 最近 50 条、5 秒轮询兜底 + WebSocket `CHAT` 事件即时刷新、被删消息显示原因、禁言报错就地显示 |
| `MeView` | 成员卡、进入「我的言论限制」、服务器地址、退出登录（二次确认） |
| `ModerationView` | 三类发言权限徽标（正常/受限）、限制记录（类型、到期日、原因）、平台口径，只读 |

## 3. 与安卓端的差异

| 项 | 安卓 | iOS |
|---|---|---|
| UI | Jetpack Compose | SwiftUI |
| 存储 | EncryptedSharedPreferences | UserDefaults（正式版可换 Keychain） |
| 长连接 | OkHttp WebSocket | URLSessionWebSocketTask |
| 实时刷新 | WS 推送 | WS 推送 + 5 秒轮询兜底（iOS 后台挂起更频繁） |
| 附件/语音/表格粘贴 | 已实现 | **未实现**（只做文本） |
| 管理端入口 | 有 | 无（管理走 PC） |
| 农历节气 | 有 | 未实现 |
| 编译验证 | 已出 APK | **未编译** |

## 4. 如何编译

```bash
# 1. 装 XcodeGen（一次性）
brew install xcodegen

# 2. 生成工程
cd ios && xcodegen generate          # 产出 VillageApp.xcodeproj

# 3. 打开
open VillageApp.xcodeproj
```

在 Xcode 里：

1. `Signing & Capabilities` 选自己的 Team（免费账号也行，真机 7 天有效期）
2. 改 `PRODUCT_BUNDLE_IDENTIFIER` 为自己的（如 `cn.yourid.cunwu`）
3. 连接 iPhone → `Run`；或 `Product → Archive` 出 `.ipa`（上架需付费开发者账号）

## 5. 上线前必改

1. `Core/AppConfig.swift` 的 `defaultBaseURL` 改成自己的 **https** 域名（ATS 已禁明文）
2. bundle id 改成自己备案过的
3. App Store Connect 建应用、填隐私清单：本应用采集手机号与真名，必须声明用途；
   若不做上架、只内部分发，用 TestFlight 或 Ad Hoc 签名
4. 隐私政策写明：单聊不落服务器、聊天内容不要发证件与密码

## 6. 已知缺口（如实列出）

- 未编译：Swift 严格并发（`-strict-concurrency=complete`）下 `APIClient` 可能需要标 `@unchecked Sendable`
- 无 `.xcodeproj` / `.ipa` 产物（本机无 macOS / Xcode），需在你本机 `xcodegen generate`
- 附件上传、语音、表格粘贴、农历节气、管理员入口未做
- WebSocket 在 App 进入后台会被系统挂起，回前台靠 `.task` 重连 + 轮询补齐消息
