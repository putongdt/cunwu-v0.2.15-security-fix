import SwiftUI

/// 登录 / 注册 / 迁移
///
/// 本平台不给村民设密码：手机号 + 人工审核绑定设备；换机用 8 位迁移码（错 5 次作废）。
struct LoginView: View {
    @EnvironmentObject private var session: AppSession

    @State private var baseUrl = Store.baseURL
    @State private var mode = 0           // 0=注册 1=查状态 2=迁移码
    @State private var nickname = ""
    @State private var realName = ""
    @State private var phone = ""
    @State private var birthYear = ""
    @State private var migrateCode = ""
    @State private var message = ""
    @State private var busy = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("村民议事").font(.system(size: 30, weight: .bold)).foregroundStyle(Palette.brand)
                Text("村里的事，村里人一起议").font(.footnote).foregroundStyle(Palette.sub)

                HStack(spacing: 8) {
                    modeTab(0, "注册")
                    modeTab(1, "查状态")
                    modeTab(2, "迁移码")
                }.padding(.top, 12)

                field("服务器地址", text: $baseUrl, placeholder: "https://your-domain.cn", keyboard: .URL)

                if mode != 2 {
                    field("昵称", text: $nickname, placeholder: "村里怎么称呼你")
                    field("真名", text: $realName, placeholder: "审核用，对外自动脱敏")
                    field("出生年份", text: $birthYear, placeholder: "如 1980", keyboard: .numberPad)
                }
                field("手机号", text: $phone, placeholder: "11 位手机号", keyboard: .phonePad)
                if mode == 2 {
                    field("迁移码", text: $migrateCode, placeholder: "旧手机生成的 8 位字母数字")
                }

                Button(action: submit) {
                    Text(busy ? "处理中…" : (mode == 0 ? "提交注册" : (mode == 1 ? "查询审核状态" : "用迁移码接管")))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                }
                .background(Palette.brand)
                .foregroundStyle(.white)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .disabled(busy)

                if !message.isEmpty {
                    Text(message).font(.caption).foregroundStyle(Palette.brand)
                }

                Text("说明：本平台不设密码。注册后由村干部人工核验并放进组织架构，通过后本机长期在线；换手机请用迁移码。聊天里不要发证件、银行卡、密码等私密内容。")
                    .font(.caption2).foregroundStyle(Palette.sub).padding(.top, 8)
            }
            .padding(20)
        }
        .background(Palette.bg)
        .onChange(of: mode) { _ in message = "" }
    }

    private func modeTab(_ idx: Int, _ label: String) -> some View {
        Text(label)
            .font(.footnote)
            .padding(.horizontal, 14).padding(.vertical, 6)
            .background(mode == idx ? Palette.brand : Color(red: 0.937, green: 0.910, blue: 0.875))
            .foregroundStyle(mode == idx ? .white : Palette.sub)
            .clipShape(Capsule())
            .onTapGesture { mode = idx }
    }

    private func field(_ title: String, text: Binding<String>, placeholder: String, keyboard: UIKeyboardType = .default) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption2).foregroundStyle(Palette.sub)
            TextField(placeholder, text: text)
                .keyboardType(keyboard)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .padding(10)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 8))
        }
    }

    private func submit() {
        Task {
            busy = true
            defer { busy = false }
            Store.baseURL = baseUrl
            do {
                switch mode {
                case 0:
                    guard phone.count == 11 else { message = "请填 11 位手机号"; return }
                    try await session.api.register(nickname: nickname, realName: realName,
                                                   phone: phone, birthYear: Int(birthYear) ?? 0)
                    message = "已提交，等待村干部审核（通过后回到本页点「查状态」）"
                    mode = 1
                case 1:
                    let st = try await session.api.status()
                    if st.status == "ACTIVE", let token = st.token, !token.isEmpty {
                        await session.loginSucceeded(token: token)
                    } else {
                        message = st.msg ?? "当前状态：\(st.status)"
                    }
                default:
                    guard migrateCode.count >= 8 else { message = "迁移码是 8 位字母数字"; return }
                    let st = try await session.api.migrate(phone: phone, code: migrateCode.uppercased())
                    if let token = st.token, !token.isEmpty {
                        await session.loginSucceeded(token: token)
                    } else {
                        message = "迁移未返回令牌，请点「查状态」"
                        mode = 1
                    }
                }
            } catch {
                message = error.localizedDescription
            }
        }
    }
}
