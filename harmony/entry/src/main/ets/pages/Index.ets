import { router } from '@kit.ArkUI';
import { Store } from '../common/Store';
import { Http } from '../common/Http';
import { socket } from '../common/Socket';
import { AlertItem, FeedItem, LoginStatus } from '../common/Model';

/**
 * 主壳：村务 / 消息 / 我的 三页签
 *
 * 首次启动没有令牌 → 跳登录页；有令牌 → 拉村务列表并建立长连接。
 */
@Entry
@Component
struct Index {
  @State tab: number = 0;
  @State alerts: AlertItem[] = [];
  @State feeds: FeedItem[] = [];
  @State myName: string = '';
  @State loading: boolean = true;
  @State tip: string = '';

  aboutToAppear(): void {
    this.boot();
  }

  private async boot(): Promise<void> {
    const token = await Store.token();
    if (token.length === 0) {
      this.loading = false;
      router.pushUrl({ url: 'pages/LoginPage' });
      return;
    }
    await this.loadMe();
    await this.loadFeeds();
    await this.loadAlerts();
    this.bindSocket();
    this.loading = false;
  }

  private bindSocket(): void {
    socket.onMessage((type: string, payload: string) => {
      if (type === 'CHAT') {
        // 群/广播新消息：村务页只做提示，具体在会话页刷新
        this.tip = '收到一条新消息';
      }
      if (type === 'ERROR') {
        try {
          const o = JSON.parse(payload) as Record<string, string>;
          this.tip = o.msg;
        } catch (e) {
          this.tip = '';
        }
      }
    });
    socket.connect();
  }

  private async loadMe(): Promise<void> {
    try {
      const me = await Http.get<Record<string, Object>>('/api/me');
      this.myName = (me['realName'] as string).length > 0 ? me['realName'] as string : me['nickname'] as string;
    } catch (e) {
      // 令牌失效：回登录页
      await Store.clearSession();
      router.pushUrl({ url: 'pages/LoginPage' });
    }
  }

  private async loadFeeds(): Promise<void> {
    try {
      this.feeds = await Http.get<FeedItem[]>('/api/feed');
    } catch (e) {
      this.tip = '村务列表加载失败，下拉重试';
    }
  }

  private async loadAlerts(): Promise<void> {
    try {
      this.alerts = await Http.get<AlertItem[]>('/api/alerts');
    } catch (e) {
      this.alerts = [];
    }
  }

  @Builder
  alertBar() {
    if (this.alerts.length > 0) {
      Column() {
        ForEach(this.alerts, (a: AlertItem) => {
          Row() {
            Text(a.kind).fontSize(12).fontColor('#8C3B2E')
            Text(a.title).fontSize(13).fontColor('#2B2622').margin({ left: 8 }).maxLines(1)
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
        }, (a: AlertItem) => `${a.id}`)
      }
      .width('100%')
      .backgroundColor('#F6E7D8')
      .borderRadius(8)
      .margin({ left: 12, right: 12, top: 8 })
    }
  }

  @Builder
  feedList() {
    List({ space: 10 }) {
      ForEach(this.feeds, (f: FeedItem) => {
        ListItem() {
          Column({ space: 6 }) {
            Row() {
              Text(f.category).fontSize(11).fontColor('#8C3B2E')
                .borderRadius(4).backgroundColor('#F6E7D8').padding({ left: 6, right: 6, top: 2, bottom: 2 })
              Text(f.title).fontSize(16).fontColor('#2B2622').margin({ left: 8 }).layoutWeight(1).maxLines(2)
            }
            .width('100%')
            Text(f.body).fontSize(13).fontColor('#7A706A').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
            Row() {
              Text(f.creatorName).fontSize(11).fontColor('#7A706A')
              Blank()
              Text(f.status === 'OPEN' ? '进行中' : '已结束').fontSize(11).fontColor('#7A706A')
            }
            .width('100%')
          }
          .alignItems(HorizontalAlign.Start)
          .padding(12)
          .backgroundColor(Color.White)
          .borderRadius(10)
          .onClick(() => {
            router.pushUrl({ url: 'pages/FeedDetailPage', params: { id: f.id, title: f.title } });
          })
        }
      }, (f: FeedItem) => `${f.id}`)
    }
    .padding({ left: 12, right: 12 })
    .layoutWeight(1)
  }

  build() {
    Column() {
      Row() {
        Text('村民议事').fontSize(20).fontWeight(FontWeight.Bold).fontColor('#2B2622')
        Blank()
        Text(this.myName).fontSize(13).fontColor('#7A706A')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 8 })

      this.alertBar()

      if (this.loading) {
        Column() {
          LoadingProgress().width(48).height(48)
          Text('加载中…').fontSize(13).fontColor('#7A706A').margin({ top: 8 })
        }.layoutWeight(1).justifyContent(FlexAlign.Center)
      } else if (this.tab === 0) {
        this.feedList()
      } else if (this.tab === 1) {
        Column() {
          Text('消息').fontSize(15).fontColor('#2B2622')
          Text('进入「会话」查看群聊与单聊').fontSize(13).fontColor('#7A706A').margin({ top: 6 })
          Button('打开最近会话')
            .margin({ top: 16 })
            .backgroundColor('#8C3B2E')
            .onClick(() => {
              router.pushUrl({ url: 'pages/SessionPage', params: { id: 0, title: '' } });
            })
        }.layoutWeight(1).justifyContent(FlexAlign.Center).width('100%')
      } else {
        Column({ space: 12 }) {
          Text('我的').fontSize(15).fontColor('#2B2622')
          Button('我的言论限制').width('80%').backgroundColor('#8C3B2E')
            .onClick(() => {
              router.pushUrl({ url: 'pages/ModerationPage' });
            })
          Button('退出本设备').width('80%')
            .backgroundColor('#EFE8DF').fontColor('#2B2622')
            .onClick(async () => {
              try {
                await Http.post<Object>('/api/auth/logout', {});
              } catch (e) {
              }
              await Store.clearSession();
              socket.disconnect();
              router.replaceUrl({ url: 'pages/LoginPage' });
            })
        }.layoutWeight(1).justifyContent(FlexAlign.Center).width('100%')
      }

      if (this.tip.length > 0) {
        Text(this.tip).fontSize(12).fontColor('#8C3B2E').padding(8)
      }

      Row() {
        this.tabItem(0, '村务')
        this.tabItem(1, '消息')
        this.tabItem(2, '我的')
      }
      .width('100%')
      .height(56)
      .backgroundColor(Color.White)
      .border({ width: { top: 0.5 }, color: '#E8E0D6' })
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#FBF7F0')
  }

  @Builder
  tabItem(idx: number, label: string) {
    Column() {
      Text(label).fontSize(13).fontColor(this.tab === idx ? '#8C3B2E' : '#7A706A')
    }
    .layoutWeight(1)
    .justifyContent(FlexAlign.Center)
    .height('100%')
    .onClick(() => {
      this.tab = idx;
    })
  }
}
