import SwiftUI

/// 我的言论限制（只读）：限制到哪天、为什么、现在能不能说话
struct ModerationView: View {
    @EnvironmentObject private var session: AppSession
    @State private var state: ModerationState?
    @State private var error = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let s = state {
                    HStack(spacing: 8) {
                        tag("全村广播", s.canSpeakBroadcast)
                        tag("群聊/单聊", s.canSpeakAll)
                        tag("发起会话", s.canStartSession)
                    }
                    if s.bans.isEmpty {
                        Text("目前没有限制").font(.caption).foregroundStyle(Palette.sub)
                    } else {
                        ForEach(s.bans) { b in
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(b.kind).font(.subheadline).foregroundStyle(Palette.brand)
                                    Spacer()
                                    Text(String(b.untilAt.prefix(10))).font(.caption2).foregroundStyle(Palette.sub)
                                }
                                Text(b.reason).font(.subheadline)
                            }
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Palette.card)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                    }
                    Text(s.policy).font(.caption2).foregroundStyle(Palette.sub)
                        .padding(10).background(Palette.warnBg).clipShape(RoundedRectangle(cornerRadius: 8))
                } else {
                    ProgressView().padding(.top, 40)
                    if !error.isEmpty { Text(error).font(.caption2).foregroundStyle(Palette.brand) }
                }
            }
            .padding(16)
        }
        .background(Palette.bg)
        .navigationTitle("我的言论限制")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            do { state = try await session.api.moderation() } catch { error = error.localizedDescription }
        }
    }

    private func tag(_ label: String, _ ok: Bool) -> some View {
        Text(ok ? "\(label) 正常" : "\(label) 受限")
            .font(.caption2)
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(ok ? Color(red: 0.906, green: 0.945, blue: 0.914) : Palette.warnBg)
            .foregroundStyle(ok ? Color(red: 0.180, green: 0.420, blue: 0.243) : Palette.brand)
            .clipShape(Capsule())
    }
}
