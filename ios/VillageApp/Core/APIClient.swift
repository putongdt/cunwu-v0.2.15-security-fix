import Foundation

// MARK: - 通用返回体

struct ApiResp<T: Decodable>: Decodable {
    let code: Int
    let msg: String
    let data: T?
}

struct Empty: Decodable {}

struct ApiError: LocalizedError {
    let code: Int
    let message: String
    var errorDescription: String? { message }
}

// MARK: - 模型（只列客户端用到的字段）

struct Me: Decodable {
    let id: Int
    let nickname: String
    let realName: String

    var displayName: String { realName.isEmpty ? nickname : realName }
}

struct AlertItem: Decodable, Identifiable {
    let id: Int
    let kind: String
    let title: String
    let body: String
}

struct FeedItem: Decodable, Identifiable {
    let id: Int
    let title: String
    let body: String
    let category: String
    let level: String
    let status: String
    let creatorName: String
}

struct FeedOption: Decodable, Identifiable {
    let id: Int
    let label: String
    let count: Int
}

struct FeedOpinion: Decodable, Identifiable {
    let id: Int
    let memberName: String
    let text: String
    let createdAt: String
}

struct FeedDetail: Decodable {
    let id: Int
    let title: String
    let body: String
    let category: String
    let status: String
    let disclaimer: String
    let options: [FeedOption]
    let opinions: [FeedOpinion]
    let myOptionId: Int?
    let totalVotes: Int
}

struct SessionItem: Decodable, Identifiable {
    let id: Int
    let name: String
    let kind: String
    let state: String
    let locked: Bool
    let channelId: Int
    let lastText: String
    let lastAt: String
    let unread: Int
}

struct ChatMsg: Decodable, Identifiable {
    let id: Int
    let channelId: Int
    let senderId: Int
    let msgType: String
    let content: String
    let deleted: Bool
    let deletedReason: String
    let deletedBy: String
    let ts: String
}

struct MyBan: Decodable, Identifiable {
    let id: Int
    let kind: String
    let reason: String
    let untilAt: String
}

struct ModerationState: Decodable {
    let canSpeakBroadcast: Bool
    let canSpeakAll: Bool
    let canStartSession: Bool
    let bans: [MyBan]
    let policy: String
}

struct LoginStatus: Decodable {
    let status: String
    let token: String?
    let memberId: Int?
    let msg: String?
}

// MARK: - HTTP

/// 服务端约定（docs/07）：
/// - 村民接口 Authorization: Bearer <设备令牌>
/// - 服务端 v0.2.15 起返回真实 HTTP 状态码（401/403/413/429/500），这里按状态码 + body.code 双重判断
final class APIClient {
    private let session: URLSession = {
        let c = URLSessionConfiguration.default
        c.timeoutIntervalForRequest = 20
        c.timeoutIntervalForResource = 60
        return URLSession(configuration: c)
    }()

    private func request<T: Decodable>(_ method: String, _ path: String, body: Encodable? = nil) async throws -> T {
        guard var url = URL(string: Store.baseURL + path) else {
            throw ApiError(code: -1, message: "服务器地址不对")
        }
        if method == "GET", let comps = URLComponents(url: url, resolvingAgainstBaseURL: false) {
            url = comps.url ?? url
        }
        var req = URLRequest(url: url)
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if !Store.token.isEmpty {
            req.setValue("Bearer \(Store.token)", forHTTPHeaderField: "Authorization")
        }
        if let body {
            req.httpBody = try JSONEncoder().encode(AnyEncodable(body))
        }

        let (data, resp) = try await session.data(for: req)
        let status = (resp as? HTTPURLResponse)?.statusCode ?? 0
        let decoder = JSONDecoder()

        guard (200..<300).contains(status) else {
            if let err = try? decoder.decode(ApiResp<Empty>.self, from: data), err.code != 0 {
                throw ApiError(code: err.code, message: err.msg)
            }
            throw ApiError(code: status, message: "网络异常（HTTP \(status)）")
        }
        let wrapped = try decoder.decode(ApiResp<T>.self, from: data)
        guard wrapped.code == 0, let d = wrapped.data else {
            throw ApiError(code: wrapped.code, message: wrapped.msg)
        }
        return d
    }

    // 公共
    func serverInfo() async throws -> [String: Any] {
        let _: Empty = try await request("GET", "/api/public/server-info")
        return [:]
    }

    // 认证
    func register(nickname: String, realName: String, phone: String, birthYear: Int) async throws {
        struct Body: Encodable {
            let nickname, realName, phone: String
            let birthYear, gender: Int
            let deviceId, deviceName: String
        }
        let _: Empty = try await request("POST", "/api/auth/register", body: Body(
            nickname: nickname, realName: realName, phone: phone,
            birthYear: birthYear, gender: 0,
            deviceId: Store.deviceId, deviceName: "iPhone"
        ))
    }

    func status() async throws -> LoginStatus {
        try await request("GET", "/api/auth/status?deviceId=\(Store.deviceId.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")")
    }

    func migrate(phone: String, code: String) async throws -> LoginStatus {
        struct Body: Encodable {
            let phone, code, deviceId, deviceName: String
        }
        struct Resp: Decodable {
            let token: String?
        }
        let r: Resp = try await request("POST", "/api/auth/migrate", body: Body(
            phone: phone, code: code, deviceId: Store.deviceId, deviceName: "iPhone"
        ))
        return LoginStatus(status: "ACTIVE", token: r.token, memberId: nil, msg: nil)
    }

    func getMe() async throws -> Me { try await request("GET", "/api/me") }
    func logout() async throws { let _: Empty = try await request("POST", "/api/auth/logout", body: EmptyBody()) }

    // 村务
    func alerts() async throws -> [AlertItem] { try await request("GET", "/api/alerts") }
    func feeds() async throws -> [FeedItem] { try await request("GET", "/api/feed") }
    func feed(_ id: Int) async throws -> FeedDetail { try await request("GET", "/api/feed/\(id)") }

    func vote(feedId: Int, optionId: Int, opinion: String) async throws {
        struct Body: Encodable { let optionId: Int; let opinion: String }
        let _: Empty = try await request("POST", "/api/feed/\(feedId)/vote", body: Body(optionId: optionId, opinion: opinion))
    }

    // 会话
    func sessions() async throws -> [SessionItem] { try await request("GET", "/api/sessions") }

    func messages(sessionId: Int) async throws -> [ChatMsg] {
        try await request("GET", "/api/sessions/\(sessionId)/messages?beforeId=0&size=50")
    }

    func send(sessionId: Int, text: String) async throws {
        struct Body: Encodable { let content: String; let msgType: String }
        let _: Empty = try await request("POST", "/api/sessions/\(sessionId)/messages",
                                         body: Body(content: String(text.prefix(AppConfig.maxMessageLength)), msgType: "TEXT"))
    }

    // 言论
    func moderation() async throws -> ModerationState { try await request("GET", "/api/me/moderation") }
}

struct EmptyBody: Encodable {}

/// 支持任意 Encodable 的包装（用于同一方法里传不同 Body）
struct AnyEncodable: Encodable {
    private let encodeFunc: (Encoder) throws -> Void

    init(_ wrapped: Encodable) {
        encodeFunc = wrapped.encode
    }

    func encode(to encoder: Encoder) throws {
        try encodeFunc(encoder)
    }
}
