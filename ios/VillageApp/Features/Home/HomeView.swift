import SwiftUI

/// 主壳：村务 / 消息 / 我的
struct HomeView: View {
    @EnvironmentObject private var session: AppSession

    @State private var tab = 0
    @State private var alerts: [AlertItem] = []
    @State private var feeds: [FeedItem] = []
    @State private var tip = ""

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text("村民议事").font(.title3.bold()).foregroundStyle(Palette.text)
                Spacer()
                Text(session.isOnline ? "在线" : "离线·只读缓存")
                    .font(.caption2)
                    .foregroundStyle(session.isOnline ? Palette.sub : Palette.brand)
                Text(session.myName).font(.caption).foregroundStyle(Palette.sub).padding(.leading, 6)
            }
            .padding(.horizontal, 16).padding(.top, 8)

            if !alerts.isEmpty { alertBar }

            Group {
                switch tab {
                case 0: feedList
                case 1: MessageTabView()
                default: MeView()
                }
            }
            .frame(maxHeight: .infinity)

            if !tip.isEmpty {
                Text(tip).font(.caption2).foregroundStyle(Palette.brand).padding(6)
            }

            HStack(spacing: 0) {
                tabItem(0, "村务", "megaphone")
                tabItem(1, "消息", "bubble.left.and.bubble.right")
                tabItem(2, "我的", "person")
            }
            .frame(height: 54)
            .background(Color.white)
            .overlay(Rectangle().frame(height: 0.5).foregroundStyle(Color(red: 0.91, green: 0.88, blue: 0.84)), alignment: .top)
        }
        .background(Palette.bg)
        .task { await load() }
        .onChange(of: session.lastEvent?.type) { _ in
            if session.lastEvent?.type == "ERROR" {
                tip = Self.errorText(session.lastEvent?.payload ?? "")
            }
        }
    }

    private var alertBar: some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(alerts) { a in
                HStack(spacing: 8) {
                    Text(a.kind).font(.caption2).foregroundStyle(Palette.brand)
                    Text(a.title).font(.caption).lineLimit(1).foregroundStyle(Palette.text)
                }
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.warnBg)
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .padding(.horizontal, 12).padding(.top, 8)
    }

    private var feedList: some View {
        ScrollView {
            LazyVStack(spacing: 10) {
                ForEach(feeds) { f in
                    NavigationLink {
                        FeedDetailView(feedId: f.id, title: f.title)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(f.category).font(.caption2).foregroundStyle(Palette.brand)
                                    .padding(.horizontal, 6).padding(.vertical, 2)
                                    .background(Palette.warnBg).clipShape(RoundedRectangle(cornerRadius: 4))
                                Text(f.title).font(.body).foregroundStyle(Palette.text).lineLimit(2)
                            }
                            Text(f.body).font(.caption).foregroundStyle(Palette.sub).lineLimit(2)
                            HStack {
                                Text(f.creatorName).font(.caption2).foregroundStyle(Palette.sub)
                                Spacer()
                                Text(f.status == "OPEN" ? "进行中" : "已结束").font(.caption2).foregroundStyle(Palette.sub)
                            }
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Palette.card)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(12)
        }
        .refreshable { await load() }
    }

    private func tabItem(_ idx: Int, _ label: String, _ icon: String) -> some View {
        VStack(spacing: 2) {
            Image(systemName: icon).font(.system(size: 18))
            Text(label).font(.caption2)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .foregroundStyle(tab == idx ? Palette.brand : Palette.sub)
        .contentShape(Rectangle())
        .onTapGesture { tab = idx }
    }

    private func load() async {
        do {
            async let a = session.api.alerts()
            async let f = session.api.feeds()
            alerts = try await a
            feeds = try await f
        } catch {
            tip = "村务加载失败：\(error.localizedDescription)"
        }
    }

    static func errorText(_ payload: String) -> String {
        guard let d = payload.data(using: .utf8),
              let o = try? JSONSerialization.jsonObject(with: d) as? [String: Any] else { return "" }
        return (o["msg"] as? String) ?? ""
    }
}

/// 消息页签：列出会话，点进去聊天
struct MessageTabView: View {
    @EnvironmentObject private var session: AppSession
    @State private var items: [SessionItem] = []
    @State private var error = ""

    var body: some View {
        List {
            if items.isEmpty {
                Text(error.isEmpty ? "还没有会话" : error).font(.caption).foregroundStyle(Palette.sub)
            }
            ForEach(items) { s in
                NavigationLink {
                    ChatView(session: s)
                } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(s.name).font(.body).foregroundStyle(Palette.text)
                            if s.locked { Text("广播").font(.caption2).foregroundStyle(Palette.brand) }
                            Spacer()
                            Text(s.lastAt.count >= 16 ? String(s.lastAt.dropFirst(5).prefix(11)) : "")
                                .font(.caption2).foregroundStyle(Palette.sub)
                        }
                        Text(s.lastText.isEmpty ? "暂无消息" : s.lastText)
                            .font(.caption).foregroundStyle(Palette.sub).lineLimit(1)
                    }.padding(.vertical, 4)
                }
            }
        }
        .listStyle(.plain)
        .task {
            do { items = try await session.api.sessions() } catch { error = "会话加载失败：\(error.localizedDescription)" }
        }
    }
}
