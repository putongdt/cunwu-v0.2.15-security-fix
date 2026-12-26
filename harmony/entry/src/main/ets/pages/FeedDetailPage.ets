import { router } from '@kit.ArkUI';
import { Http } from '../common/Http';
import { FeedDetail, FeedOption } from '../common/Model';

interface FeedParams {
  id: number;
  title: string;
}

/**
 * 议事/公告详情
 *
 * 与服务端一致的口径：
 *  - 表决结果只是"协商性意见收集"，页面必须原样展示服务端下发的免责声明
 *  - 个人意见实名公示
 */
@Entry
@Component
struct FeedDetailPage {
  @State detail: FeedDetail | null = null;
  @State myOption: number = 0;
  @State myOpinion: string = '';
  @State msg: string = '';
  @State busy: boolean = false;
  private feedId: number = 0;
  private title: string = '';

  aboutToAppear(): void {
    const p = router.getParams() as FeedParams;
    if (p !== undefined && p !== null) {
      this.feedId = p.id;
      this.title = p.title;
    }
    this.load();
  }

  private async load(): Promise<void> {
    if (this.feedId <= 0) {
      return;
    }
    try {
      this.detail = await Http.get<FeedDetail>(`/api/feed/${this.feedId}`);
      this.myOption = this.detail.myOptionId;
    } catch (e) {
      this.msg = `加载失败：${(e as Error).message}`;
    }
  }

  private async vote(): Promise<void> {
    if (this.myOption <= 0) {
      this.msg = '请先选一项';
      return;
    }
    this.busy = true;
    try {
      await Http.post<Object>(`/api/feed/${this.feedId}/vote`, {
        optionId: this.myOption,
        opinion: this.myOpinion
      });
      this.msg = '已提交，你的意见会实名公示';
      await this.load();
    } catch (e) {
      this.msg = `提交失败：${(e as Error).message}`;
    }
    this.busy = false;
  }

  build() {
    Column() {
      Row() {
        Text('‹ 返回').fontSize(15).fontColor('#8C3B2E').onClick(() => { router.back(); })
        Blank()
      }
      .width('100%').padding(12)

      if (this.detail === null) {
        Column() {
          LoadingProgress().width(40).height(40)
          Text(this.msg).fontSize(12).fontColor('#8C3B2E').margin({ top: 8 })
        }.layoutWeight(1).justifyContent(FlexAlign.Center)
      } else {
        Scroll() {
          Column({ space: 12 }) {
            Text(this.detail!.title).fontSize(20).fontWeight(FontWeight.Bold).fontColor('#2B2622')
            Text(this.detail!.body).fontSize(14).fontColor('#2B2622').lineHeight(22)
            Text(`共 ${this.detail!.totalVotes} 人参与`).fontSize(12).fontColor('#7A706A')

            ForEach(this.detail!.options, (o: FeedOption) => {
              Row() {
                Radio({ value: `${o.id}`, group: 'opt' })
                  .checked(this.myOption === o.id)
                  .onChange((checked: boolean) => {
                    if (checked) {
                      this.myOption = o.id;
                    }
                  })
                Text(o.label).fontSize(14).margin({ left: 6 }).layoutWeight(1)
                Text(`${o.count}`).fontSize(12).fontColor('#7A706A')
              }
              .width('100%').padding(8).backgroundColor(Color.White).borderRadius(8)
            }, (o: FeedOption) => `${o.id}`)

            TextArea({ text: this.myOpinion, placeholder: '个人意见（选填，实名公示）' })
              .height(80)
              .onChange((v: string) => { this.myOpinion = v; })

            Button(this.busy ? '提交中…' : '提交表决').width('100%').backgroundColor('#8C3B2E')
              .enabled(!this.busy).onClick(() => { this.vote(); })

            if (this.msg.length > 0) {
              Text(this.msg).fontSize(12).fontColor('#8C3B2E')
            }

            Divider().margin({ top: 8, bottom: 8 })
            Text('大家怎么说').fontSize(15).fontColor('#2B2622')
            ForEach(this.detail!.opinions, (op) => {
              Column({ space: 4 }) {
                Row() {
                  Text(op.memberName).fontSize(12).fontColor('#8C3B2E')
                  Blank()
                  Text(op.createdAt.substring(0, 16)).fontSize(11).fontColor('#7A706A')
                }.width('100%')
                Text(op.text).fontSize(13).fontColor('#2B2622')
              }
              .alignItems(HorizontalAlign.Start)
              .width('100%').padding(10).backgroundColor(Color.White).borderRadius(8)
            }, (op) => `${op.id}`)

            Text(this.detail!.disclaimer).fontSize(11).fontColor('#7A706A')
              .padding(10).backgroundColor('#F6E7D8').borderRadius(8)
          }
          .padding({ left: 16, right: 16, bottom: 24 })
          .alignItems(HorizontalAlign.Start)
        }
        .layoutWeight(1)
      }
    }
    .width('100%').height('100%').backgroundColor('#FBF7F0')
  }
}
