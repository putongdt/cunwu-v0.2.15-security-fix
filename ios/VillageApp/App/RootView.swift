import SwiftUI

/// 有令牌进主壳，没令牌进登录页
struct RootView: View {
    @EnvironmentObject private var session: AppSession

    var body: some View {
        Group {
            switch session.phase {
            case .loading:
                ProgressView("加载中…")
            case .loggedOut:
                LoginView()
            case .loggedIn:
                NavigationStack { HomeView() }
            }
        }
        .tint(Palette.brand)
    }
}

enum Palette {
    static let bg = Color(red: 0.984, green: 0.969, blue: 0.941)
    static let brand = Color(red: 0.549, green: 0.231, blue: 0.180)
    static let text = Color(red: 0.169, green: 0.149, blue: 0.133)
    static let sub = Color(red: 0.478, green: 0.439, blue: 0.416)
    static let card = Color.white
    static let warnBg = Color(red: 0.965, green: 0.906, blue: 0.847)
}
