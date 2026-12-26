import SwiftUI

/// 议事/公告详情：选项、个人意见、实名公示、免责声明
struct FeedDetailView: View {
    let feedId: Int
    let title: String

    @EnvironmentObject private var session: AppSession
    @State private var detail: FeedDetail?
    @State private var selectedOption = 0
    @State private var opinion = ""
    @State private var message = ""
    @State private var busy = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let d = detail {
                    Text(d.title).font(.title3.bold()).foregroundStyle(Palette.text)
                    Text(d.body).font(.body).foregroundStyle(Palette.text)
                    Text("共 \(d.totalVotes) 人参与").font(.caption).foregroundStyle(Palette.sub)

                    ForEach(d.options) { o in
                        HStack {
                            Image(systemName: selectedOption == o.id ? "largecircle.fill.circle" : "circle")
                                .foregroundStyle(Palette.brand)
                            Text(o.label).font(.body)
                            Spacer()
                            Text("\(o.count)").font(.caption).foregroundStyle(Palette.sub)
                        }
                        .padding(10)
                        .background(Palette.card)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .onTapGesture { selectedOption = o.id }
                    }

                    TextEditor(text: $opinion)
                        .frame(height: 80)
                        .padding(6)
                        .background(Color.white)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .overlay(alignment: .topLeading) {
                            if opinion.isEmpty {
                                Text("个人意见（选填，实名公示）").font(.caption).foregroundStyle(Palette.sub).padding(12)
                            }
                        }

                    Button {
                        Task { await submit() }
                    } label: {
                        Text(busy ? "提交中…" : "提交表决")
                            .frame(maxWidth: .infinity).padding(.vertical, 12)
                    }
                    .background(Palette.brand).foregroundStyle(.white)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                    .disabled(busy)

                    if !message.isEmpty {
                        Text(message).font(.caption).foregroundStyle(Palette.brand)
                    }

                    Divider().padding(.vertical, 4)
                    Text("大家怎么说").font(.headline)
                    ForEach(d.opinions) { op in
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(op.memberName).font(.caption).foregroundStyle(Palette.brand)
                                Spacer()
                                Text(String(op.createdAt.prefix(16))).font(.caption2).foregroundStyle(Palette.sub)
                            }
                            Text(op.text).font(.subheadline)
                        }
                        .padding(10)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Palette.card)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }

                    Text(d.disclaimer)
                        .font(.caption2).foregroundStyle(Palette.sub)
                        .padding(10)
                        .background(Palette.warnBg)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                } else {
                    ProgressView().frame(maxWidth: .infinity).padding(.top, 40)
                }
            }
            .padding(16)
        }
        .background(Palette.bg)
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func load() async {
        do {
            let d = try await session.api.feed(feedId)
            detail = d
            selectedOption = d.myOptionId ?? 0
        } catch {
            message = "加载失败：\(error.localizedDescription)"
        }
    }

    private func submit() async {
        guard selectedOption > 0 else { message = "请先选一项"; return }
        busy = true
        defer { busy = false }
        do {
            try await session.api.vote(feedId: feedId, optionId: selectedOption, opinion: opinion)
            message = "已提交，你的意见会实名公示"
            await load()
        } catch {
            message = "提交失败：\(error.localizedDescription)"
        }
    }
}
