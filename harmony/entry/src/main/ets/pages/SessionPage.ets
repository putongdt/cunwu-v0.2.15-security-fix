import { router } from '@kit.ArkUI';
import { Http } from '../common/Http';
import { socket } from '../common/Socket';
import { ChatMsg, SessionItem } from '../common/Model';

interface SessionParams {
  id: number;
  title: string;
}

/**
 * 会话页：先选会话，再进具体聊天
 *
 * 消息口径：
 *  - 群聊/村广播落服务器；单聊只在线转发、服务器不存（服务端 memory only）
 *  - 被管理员删掉的消息服务端只回 deleted=true + 原因，正文为空
 *  - 自己被禁言时发消息会被 403，页面直接把原因显示出来
 */
@Entry
@Component
struct SessionPage {
  @State sessions: SessionItem[] = [];
  @State currentId: number = 0;
  @State currentName: string = '';
  @State messages: ChatMsg[] = [];
  @State input: string = '';
  @State msg: string = '';
  private myId: number = 0;

  async aboutToAppear(): Promise<void> {
    const p = router.getParams() as SessionParams;
    if (p !== undefined && p !== null && p.id > 0) {
      this.currentId = p.id;
      this.currentName = p.title;
    }
    await this.loadSessions();
    if (this.currentId > 0) {
      await this.loadMessages();
    }
    socket.onMessage((type: string, payload: string) => {
      if (type === 'CHAT') {
        this.loadMessages();
      }
      if (type === 'ERROR') {
        try {
          const o = JSON.parse(payload) as Record<string, string>;
          this.msg = o.msg;
        } catch (e) {
          this.msg = '';
        }
      }
    });
  }

  private async loadSessions(): Promise<void> {
    try {
      this.sessions = await Http.get<SessionItem[]>('/api/sessions');
    } catch (e) {
      this.msg = `会话列表加载失败：${(e as Error).message}`;
    }
  }

  private async loadMessages(): Promise<void> {
    if (this.currentId <= 0) {
      return;
    }
    try {
      this.messages = await Http.get<ChatMsg[]>(`/api/sessions/${this.currentId}/messages?beforeId=0&size=50`);
    } catch (e) {
      this.msg = `消息加载失败：${(e as Error).message}`;
    }
  }

  private async send(): Promise<void> {
    const text = this.input.trim();
    if (text.length === 0 || this.currentId <= 0) {
      return;
    }
    try {
      await Http.post<Object>(`/api/sessions/${this.currentId}/messages`, {
        content: text.substring(0, 2000),
        msgType: 'TEXT'
      });
      this.input = '';
      this.msg = '';
      await this.loadMessages();
    } catch (e) {
      this.msg = `发送失败：${(e as Error).message}`;
    }
  }

  build() {
    Column() {
      Row() {
        Text('‹ 返回').fontSize(15).fontColor('#8C3B2E').onClick(() => {
          this.currentId = 0;
          this.messages = [];
          router.back();
        })
        Blank()
        Text(this.currentId > 0 ? this.currentName : '会话').fontSize(16).fontColor('#2B2622')
        Blank()
        Text('').width(40)
      }
      .width('100%').padding(12)

      if (this.currentId === 0) {
        List({ space: 8 }) {
          ForEach(this.sessions, (s: SessionItem) => {
            ListItem() {
              Row() {
                Column({ space: 4 }) {
                  Text(s.name).fontSize(15).fontColor('#2B2622').maxLines(1)
                  Text(s.lastText.length > 0 ? s.lastText : '暂无消息').fontSize(12).fontColor('#7A706A').maxLines(1)
                }.alignItems(HorizontalAlign.Start).layoutWeight(1)
                Column({ space: 4 }) {
                  Text(s.lastAt.length >= 16 ? s.lastAt.substring(5, 16) : '').fontSize(11).fontColor('#7A706A')
                  if (s.locked) {
                    Text('广播').fontSize(10).fontColor('#8C3B2E')
                  }
                }
              }
              .width('100%').padding(12).backgroundColor(Color.White).borderRadius(10)
              .onClick(() => {
                this.currentId = s.id;
                this.currentName = s.name;
                this.loadMessages();
              })
            }
          }, (s: SessionItem) => `${s.id}`)
        }
        .padding({ left: 12, right: 12 }).layoutWeight(1)
      } else {
        List({ space: 8 }) {
          ForEach(this.messages, (m: ChatMsg) => {
            ListItem() {
              Column({ space: 4 }) {
                Row() {
                  Text(`#${m.senderId}`).fontSize(11).fontColor('#7A706A')
                  Blank()
                  Text(m.ts.length >= 16 ? m.ts.substring(5, 16) : '').fontSize(10).fontColor('#7A706A')
                }.width('100%')
                if (m.deleted) {
                  Text(`该消息已被管理员删除${m.deletedReason.length > 0 ? '：' + m.deletedReason : ''}`)
                    .fontSize(12).fontColor('#8C3B2E')
                } else {
                  Text(m.content).fontSize(14).fontColor('#2B2622')
                }
              }
              .alignItems(HorizontalAlign.Start)
              .width('100%').padding(10).backgroundColor(Color.White).borderRadius(8)
            }
          }, (m: ChatMsg) => `${m.id}`)
        }
        .padding({ left: 12, right: 12 }).layoutWeight(1)

        if (this.msg.length > 0) {
          Text(this.msg).fontSize(12).fontColor('#8C3B2E').padding({ left: 12, right: 12, bottom: 4 })
        }

        Row({ space: 8 }) {
          TextInput({ text: this.input, placeholder: '说点什么…' })
            .layoutWeight(1)
            .onChange((v: string) => { this.input = v; })
          Button('发送').backgroundColor('#8C3B2E').onClick(() => { this.send(); })
        }
        .width('100%').padding(12).backgroundColor(Color.White)
      }
    }
    .width('100%').height('100%').backgroundColor('#FBF7F0')
  }
}
