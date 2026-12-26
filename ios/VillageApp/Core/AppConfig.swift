import Foundation

/// 全局配置
///
/// 服务端地址不硬编码进二进制：登录页可改，默认值在 AppConfig.defaultBaseURL。
enum AppConfig {
    /// 正式部署时改成自己的 https 域名
    static let defaultBaseURL = "https://your-domain.cn"

    /// WebSocket 鉴权方式，与服务端版本匹配
    /// - true  ：v0.2.15 起，连上后发 {"type":"AUTH","token":…}，令牌不进 URL
    /// - false ：v0.2.14 及更早，令牌拼在 /ws?token=… 上
    static let wsAuthFrame = true

    static let maxMessageLength = 2000
    static let heartbeatSeconds: UInt64 = 25
    static let reconnectSeconds: UInt64 = 5
}

/// 应用级会话状态
@MainActor
final class AppSession: ObservableObject {
    enum Phase { case loading, loggedOut, loggedIn }

    @Published var phase: Phase = .loading
    @Published var myName: String = ""
    @Published var isOnline: Bool = false

    let api = APIClient()
    lazy var socket = SocketClient(onStateChange: { [weak self] online in
        Task { @MainActor in self?.isOnline = online }
    }, onMessage: { [weak self] type, payload in
        Task { @MainActor in self?.handle(type: type, payload: payload) }
    })

    /// 外部（聊天页）订阅的实时消息
    @Published var lastEvent: (type: String, payload: String)? = nil

    func restore() async {
        let hasToken = !Store.token.isEmpty
        if hasToken {
            do {
                let me = try await api.getMe()
                myName = me.displayName
                phase = .loggedIn
                socket.connect()
            } catch {
                Store.clearSession()
                phase = .loggedOut
            }
        } else {
            phase = .loggedOut
        }
    }

    func loginSucceeded(token: String) async {
        Store.token = token
        await restore()
    }

    func logout() async {
        socket.disconnect()
        try? await api.logout()
        Store.clearSession()
        phase = .loggedOut
        myName = ""
    }

    private func handle(type: String, payload: String) {
        lastEvent = (type, payload)
    }
}
