import SwiftUI

@main
struct VillageApp: App {
    @StateObject private var session = AppSession()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(session)
                .preferredColorScheme(.light)
                .task { await session.restore() }
        }
    }
}
