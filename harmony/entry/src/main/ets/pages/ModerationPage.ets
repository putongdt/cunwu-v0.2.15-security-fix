import { router } from '@kit.ArkUI';
import { Http } from '../common/Http';
import { ModerationState, MyBan } from '../common/Model';

/**
 * 我的言论限制
 *
 * 只读展示：被限制了哪几类、到哪天、原因、现在还能不能说话。
 * 处置与解除在管理端（服务端 /api/admin/bans），本页不提供操作入口。
 */
@Entry
@Component
struct ModerationPage {
  @State state: ModerationState | null = null;
  @State msg: string = '';

  aboutToAppear(): void {
    this.load();
  }

  private async load(): Promise<void> {
    try {
      this.state = await Http.get<ModerationState>('/api/me/moderation');
    } catch (e) {
      this.msg = `加载失败：${(e as Error).message}`;
    }
  }

  build() {
    Column() {
      Row() {
        Text('‹ 返回').fontSize(15).fontColor('#8C3B2E').onClick(() => { router.back(); })
        Blank()
        Text('我的言论限制').fontSize(16).fontColor('#2B2622')
        Blank()
        Text('').width(40)
      }.width('100%').padding(12)

      if (this.state === null) {
        Column() {
          LoadingProgress().width(40).height(40)
          Text(this.msg).fontSize(12).fontColor('#8C3B2E').margin({ top: 8 })
        }.layoutWeight(1).justifyContent(FlexAlign.Center)
      } else {
        Scroll() {
          Column({ space: 12 }) {
            Row({ space: 8 }) {
              this.tag('全村广播', this.state!.canSpeakBroadcast)
              this.tag('群聊/单聊', this.state!.canSpeakAll)
              this.tag('发起会话', this.state!.canStartSession)
            }.width('100%')

            if (this.state!.bans.length === 0) {
              Text('目前没有限制').fontSize(13).fontColor('#7A706A')
            } else {
              ForEach(this.state!.bans, (b: MyBan) => {
                Column({ space: 6 }) {
                  Row() {
                    Text(b.kind).fontSize(14).fontColor('#8C3B2E')
                    Blank()
                    Text(b.untilAt.substring(0, 10)).fontSize(12).fontColor('#7A706A')
                  }.width('100%')
                  Text(b.reason).fontSize(13).fontColor('#2B2622')
                }
                .alignItems(HorizontalAlign.Start)
                .width('100%').padding(12).backgroundColor(Color.White).borderRadius(8)
              }, (b: MyBan) => `${b.id}`)
            }

            Text(this.state!.policy).fontSize(11).fontColor('#7A706A')
              .padding(10).backgroundColor('#F6E7D8').borderRadius(8)
          }.padding({ left: 12, right: 12, bottom: 24 })
        }.layoutWeight(1)
      }
    }
    .width('100%').height('100%').backgroundColor('#FBF7F0')
  }

  @Builder
  tag(label: string, ok: boolean) {
    Text(ok ? `${label} 正常` : `${label} 受限`)
      .fontSize(11)
      .fontColor(ok ? '#2E6B3E' : '#8C3B2E')
      .backgroundColor(ok ? '#E7F1E9' : '#F6E7D8')
      .borderRadius(10)
      .padding({ left: 8, right: 8, top: 4, bottom: 4 })
  }
}
