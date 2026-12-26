import Foundation

/// 本机存储：令牌、设备号、服务端地址、我的成员号
///
/// 与安卓/鸿蒙一致：令牌只存本机，卸载即失效；不存密码（本平台村民不设密码）。
enum Store {
    private static let d = UserDefaults.standard

    static var baseURL: String {
        get {
            let v = d.string(forKey: "baseUrl") ?? ""
            return v.isEmpty ? AppConfig.defaultBaseURL : v
        }
        set {
            var url = newValue.trimmingCharacters(in: .whitespacesAndNewlines)
            while url.hasSuffix("/") { url.removeLast() }
            d.set(url, forKey: "baseUrl")
        }
    }

    static var token: String {
        get { d.string(forKey: "token") ?? "" }
        set { d.set(newValue, forKey: "token") }
    }

    static var memberId: Int {
        get { d.integer(forKey: "memberId") }
        set { d.set(newValue, forKey: "memberId") }
    }

    /// 设备号：首次启动生成；卸载重装会变，正好触发重新核验
    static var deviceId: String {
        if let v = d.string(forKey: "deviceId"), !v.isEmpty { return v }
        let v = "ios-\(Int(Date().timeIntervalSince1970))-\(Int.random(in: 100000...999999))"
        d.set(v, forKey: "deviceId")
        return v
    }

    static func clearSession() {
        d.set("", forKey: "token")
        d.set(0, forKey: "memberId")
    }
}
