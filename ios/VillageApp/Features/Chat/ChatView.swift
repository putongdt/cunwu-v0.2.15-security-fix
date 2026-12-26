import SwiftUI

/// 会话页
///
/// 消息口径：群聊/村广播落服务器；单聊只在线转发（服务端不存）；被删除的消息只显示原因。
struct ChatView: View {
    let session: SessionItem

    @EnvironmentObject private var app: AppSession
    @State private var messages: [ChatMsg] = []
    @State private var input = ""
    @State private var error = ""
    @State private var timer: Timer?

    var body: some View {
        VStack(spacing: 0) {
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 8) {
                        ForEach(messages) { m in
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text("#\(m.senderId)").font(.caption2).foregroundStyle(Palette.sub)
                                    Spacer()
                                    Text(m.ts.count >= 16 ? String(m.ts.dropFirst(5).prefix(11)) : "")
                                        .font(.caption2).foregroundStyle(Palette.sub)
                                }
                                if m.deleted {
                                    Text("该消息已被管理员删除" + (m.deletedReason.isEmpty ? "" : "：\(m.deletedReason)"))
                                        .font(.caption).foregroundStyle(Palette.brand)
                                } else {
                                    Text(m.content).font(.body)
                                }
                            }
                            .padding(10)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Palette.card)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .id(m.id)
                        }
                    }
                    .padding(12)
                }
                .onChange(of: messages.count) { _ in
                    if let last = messages.last { withAnimation { proxy.scrollTo(last.id, anchor: .bottom) } }
                }
            }

            if !error.isEmpty {
                Text(error).font(.caption2).foregroundStyle(Palette.brand).frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 12)
            }

            HStack(spacing: 8) {
                TextField("说点什么…", text: $input, axis: .vertical)
                    .lineLimit(1...4)
                    .padding(10)
                    .background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                Button("发送") { Task { await send() } }
                    .padding(.horizontal, 12).padding(.vertical, 8)
                    .background(Palette.brand).foregroundStyle(.white)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
            }
            .padding(12)
            .background(Color.white)
        }
        .background(Palette.bg)
        .navigationTitle(session.name)
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await load()
            // 每 5 秒拉一次作为兜底；WebSocket 的 CHAT 事件也会触发刷新
            timer = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { _ in
                Task { await load() }
            }
        }
        .onDisappear {
            timer?.invalidate()
            timer = nil
        }
        .onChange(of: app.lastEvent?.type) { t in
            if t == "CHAT" { Task { await load() } }
            if t == "ERROR" { error = HomeView.errorText(app.lastEvent?.payload ?? "") }
        }
    }

    private func load() async {
        do {
            messages = try await app.api.messages(sessionId: session.id)
        } catch {
            self.error = "消息加载失败：\(error.localizedDescription)"
        }
    }

    private func send() async {
        let text = input.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return }
        do {
            try await app.api.send(sessionId: session.id, text: text)
            input = ""
            error = ""
            await load()
        } catch {
            self.error = "发送失败：\(error.localizedDescription)"
        }
    }
}
