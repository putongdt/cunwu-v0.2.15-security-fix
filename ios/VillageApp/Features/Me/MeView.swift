import SwiftUI

struct MeView: View {
    @EnvironmentObject private var session: AppSession
    @State private var me: Me?
    @State private var error = ""
    @State private var confirmLogout = false

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                VStack(spacing: 6) {
                    Image(systemName: "person.crop.circle").font(.system(size: 52)).foregroundStyle(Palette.brand)
                    Text(me?.displayName ?? session.myName).font(.headline)
                    Text("成员号 \(me?.id ?? Store.memberId)").font(.caption).foregroundStyle(Palette.sub)
                }
                .frame(maxWidth: .infinity).padding(20)
                .background(Palette.card).clipShape(RoundedRectangle(cornerRadius: 12))

                NavigationLink {
                    ModerationView()
                } label: {
                    row("我的言论限制", "exclamationmark.bubble")
                }.buttonStyle(.plain)

                row("服务器", "server.rack", value: Store.baseURL)

                Text("本平台不设密码；实名与年龄由管理员维护，本人不能自行修改。卸载重装需重新核验，换机请用迁移码。")
                    .font(.caption2).foregroundStyle(Palette.sub).padding(.horizontal, 4)

                Button {
                    confirmLogout = true
                } label: {
                    Text("退出登录").frame(maxWidth: .infinity).padding(.vertical, 12)
                }
                .background(Palette.warnBg).foregroundStyle(Palette.brand)
                .clipShape(RoundedRectangle(cornerRadius: 10))

                if !error.isEmpty { Text(error).font(.caption2).foregroundStyle(Palette.brand) }
            }
            .padding(16)
        }
        .background(Palette.bg)
        .task {
            do { me = try await session.api.getMe() } catch { error = error.localizedDescription }
        }
        .confirmationDialog("退出后本机需重新核验才能登录", isPresented: $confirmLogout, titleVisibility: .visible) {
            Button("退出登录", role: .destructive) { Task { await session.logout() } }
            Button("取消", role: .cancel) {}
        }
    }

    private func row(_ title: String, _ icon: String, value: String = "") -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon).foregroundStyle(Palette.brand)
            Text(title).foregroundStyle(Palette.text)
            Spacer()
            Text(value).font(.caption2).foregroundStyle(Palette.sub).lineLimit(1)
            if value.isEmpty { Image(systemName: "chevron.right").font(.caption).foregroundStyle(Palette.sub) }
        }
        .padding(14)
        .background(Palette.card)
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}
