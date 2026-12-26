import Foundation

/// 长连接：在线状态、群聊实时消息、单聊转发
///
/// v0.2.15：连上后第一帧 AUTH，令牌不进 URL；服务端收到 AUTH 前拒绝 CHAT/DM
/// v0.2.14：令牌拼在 /ws?token=…（旧服务端才需要，靠 AppConfig.wsAuthFrame 切）
final class SocketClient {
    private var task: URLSessionWebSocketTask?
    private var session: URLSession?
    private var heartbeat: Task<Void, Never>?
    private var retryTask: Task<Void, Never>?
    private var retry = true
    private var open = false

    private let onStateChange: (Bool) -> Void
    private let onMessage: (String, String) -> Void

    init(onStateChange: @escaping (Bool) -> Void, onMessage: @escaping (String, String) -> Void) {
        self.onStateChange = onStateChange
        self.onMessage = onMessage
    }

    func connect() {
        closeQuietly()
        retry = true

        guard !Store.token.isEmpty else { return }
        var base = Store.baseURL
            .replacingOccurrences(of: "https://", with: "wss://")
            .replacingOccurrences(of: "http://", with: "ws://")
        if !AppConfig.wsAuthFrame {
            let t = Store.token.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
            base += "/ws?token=\(t)"
        } else {
            base += "/ws"
        }
        guard let url = URL(string: base) else { return }

        let cfg = URLSessionConfiguration.default
        let s = URLSession(configuration: cfg)
        session = s
        let t = s.webSocketTask(with: url)
        task = t
        t.resume()
        receive()
        onStateChange(true)
        startHeartbeat()
    }

    func send(_ obj: [String: Any]) {
        guard let data = try? JSONSerialization.data(withJSONObject: obj),
              let text = String(data: data, encoding: .utf8) else { return }
        task?.send(.string(text)) { _ in }
    }

    func disconnect() {
        retry = false
        stopHeartbeat()
        closeQuietly()
        onStateChange(false)
    }

    // MARK: - 私有

    private func receive() {
        task?.receive { [weak self] result in
            guard let self else { return }
            switch result {
            case .failure:
                self.onStateChange(false)
                self.stopHeartbeat()
                self.scheduleReconnect()
            case .success(let msg):
                switch msg {
                case .string(let text):
                    self.dispatch(text)
                case .data(let data):
                    if let text = String(data: data, encoding: .utf8) {
                        self.dispatch(text)
                    }
                @unknown default:
                    break
                }
                self.receive()
            }
        }
    }

    private func dispatch(_ text: String) {
        guard let data = text.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
        let type = (obj["type"] as? String) ?? ""
        if type == "PONG" { return }
        onMessage(type, text)
    }

    private func startHeartbeat() {
        stopHeartbeat()
        // 连上后 5 秒内必须发 AUTH（服务端超时会断开）
        if AppConfig.wsAuthFrame {
            send(["type": "AUTH", "token": Store.token])
        }
        heartbeat = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: AppConfig.heartbeatSeconds * 1_000_000_000)
                if Task.isCancelled { break }
                self?.send(["type": "PING"])
            }
        }
    }

    private func stopHeartbeat() {
        heartbeat?.cancel()
        heartbeat = nil
    }

    private func scheduleReconnect() {
        guard retry, !Store.token.isEmpty else { return }
        retryTask?.cancel()
        retryTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: AppConfig.reconnectSeconds * 1_000_000_000)
            if Task.isCancelled { return }
            self?.connect()
        }
    }

    private func closeQuietly() {
        task?.cancel(with: .normalClosure, reason: nil)
        task = nil
        session?.invalidateAndCancel()
        session = nil
        open = false
    }
}
