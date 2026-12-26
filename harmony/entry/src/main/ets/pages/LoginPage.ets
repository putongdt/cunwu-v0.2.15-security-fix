import { router } from '@kit.ArkUI';
import { Store } from '../common/Store';
import { Http } from '../common/Http';
import { LoginStatus } from '../common/Model';

/**
 * 登录 / 注册 / 迁移
 *
 * 本平台不给村民设密码：靠"手机号 + 人工审核"绑定设备，审核通过后设备令牌只下发一次，
 * 换机用 8 位迁移码接管（错 5 次作废，v0.2.15 起）。
 */
@Entry
@Component
struct LoginPage {
  @State baseUrl: string = '';
  @State nickname: string = '';
  @State realName: string = '';
  @State phone: string = '';
  @State birthYear: string = '';
  @State migrateCode: string = '';
  @State mode: number = 0; // 0=注册 1=查状态 2=迁移码
  @State msg: string = '';
  @State busy: boolean = false;

  async aboutToAppear(): Promise<void> {
    this.baseUrl = await Store.baseUrl();
  }

  private async doRegister(): Promise<void> {
    if (this.phone.length !== 11) {
      this.msg = '请填 11 位手机号';
      return;
    }
    this.busy = true;
    try {
      await Store.setBaseUrl(this.baseUrl);
      const deviceId = await Store.deviceId();
      const r = await Http.post<Record<string, Object>>('/api/auth/register', {
        nickname: this.nickname,
        realName: this.realName,
        phone: this.phone,
        birthYear: Number(this.birthYear),
        gender: 0,
        deviceId: deviceId,
        deviceName: '鸿蒙设备'
      });
      this.msg = (r['msg'] as string).length > 0 ? r['msg'] as string : '已提交，等待村干部审核';
      this.mode = 1;
    } catch (e) {
      this.msg = `提交失败：${(e as Error).message}`;
    }
    this.busy = false;
  }

  private async checkStatus(): Promise<void> {
    this.busy = true;
    try {
      const deviceId = await Store.deviceId();
      const r = await Http.get<LoginStatus>(`/api/auth/status?deviceId=${encodeURIComponent(deviceId)}`);
      if (r.status === 'ACTIVE' && r.token !== undefined) {
        await Store.setToken(r.token);
        if (r.memberId !== undefined) {
          await Store.setMemberId(r.memberId);
        }
        router.replaceUrl({ url: 'pages/Index' });
        return;
      }
      this.msg = r.msg !== undefined && r.msg.length > 0 ? r.msg : `当前状态：${r.status}`;
    } catch (e) {
      this.msg = `查询失败：${(e as Error).message}`;
    }
    this.busy = false;
  }

  private async doMigrate(): Promise<void> {
    if (this.migrateCode.length < 8) {
      this.msg = '迁移码是 8 位字母数字';
      return;
    }
    this.busy = true;
    try {
      await Store.setBaseUrl(this.baseUrl);
      const deviceId = await Store.deviceId();
      const r = await Http.post<Record<string, Object>>('/api/auth/migrate', {
        phone: this.phone,
        code: this.migrateCode.toUpperCase(),
        deviceId: deviceId,
        deviceName: '鸿蒙设备'
      });
      const token = r['token'] as string;
      if (token.length > 0) {
        await Store.setToken(token);
        router.replaceUrl({ url: 'pages/Index' });
      } else {
        this.msg = '迁移未返回令牌，请查状态';
        this.mode = 1;
      }
    } catch (e) {
      this.msg = `迁移失败：${(e as Error).message}`;
    }
    this.busy = false;
  }

  build() {
    Scroll() {
      Column({ space: 12 }) {
        Text('村民议事').fontSize(28).fontWeight(FontWeight.Bold).fontColor('#8C3B2E').margin({ top: 48 })
        Text('村里的事，村里人一起议').fontSize(13).fontColor('#7A706A')

        Row() {
          this.modeTab(0, '注册')
          this.modeTab(1, '查状态')
          this.modeTab(2, '迁移码')
        }
        .margin({ top: 24 })

        Column({ space: 10 }) {
          Text('服务器地址').fontSize(12).fontColor('#7A706A').width('100%')
          TextInput({ text: this.baseUrl, placeholder: 'https://your-domain.cn' })
            .onChange((v: string) => { this.baseUrl = v; })

          if (this.mode !== 2) {
            TextInput({ text: this.nickname, placeholder: '昵称（村里怎么称呼你）' })
              .onChange((v: string) => { this.nickname = v; })
            TextInput({ text: this.realName, placeholder: '真名（审核用，对外脱敏）' })
              .onChange((v: string) => { this.realName = v; })
            TextInput({ text: this.birthYear, placeholder: '出生年份，如 1980' }).type(InputType.Number)
              .onChange((v: string) => { this.birthYear = v; })
          }
          TextInput({ text: this.phone, placeholder: '手机号' }).type(InputType.PhoneNumber)
            .onChange((v: string) => { this.phone = v; })
          if (this.mode === 2) {
            TextInput({ text: this.migrateCode, placeholder: '旧手机生成的 8 位迁移码' })
              .onChange((v: string) => { this.migrateCode = v; })
          }
        }
        .width('86%')

        Button(this.busy ? '处理中…' : (this.mode === 0 ? '提交注册' : (this.mode === 1 ? '查询审核状态' : '用迁移码接管')))
          .width('86%')
          .backgroundColor('#8C3B2E')
          .enabled(!this.busy)
          .onClick(() => {
            if (this.mode === 0) {
              this.doRegister();
            } else if (this.mode === 1) {
              this.checkStatus();
            } else {
              this.doMigrate();
            }
          })

        if (this.msg.length > 0) {
          Text(this.msg).fontSize(12).fontColor('#8C3B2E').width('86%')
        }

        Text('说明：本平台不设密码。注册后由村干部人工核验并把你的位置放进组织架构，通过后本机长期在线；换手机请用迁移码。聊天里不要发证件、银行卡、密码等私密内容。')
          .fontSize(11).fontColor('#7A706A').width('86%').margin({ top: 12 })
      }
      .width('100%')
    }
    .backgroundColor('#FBF7F0')
    .width('100%')
    .height('100%')
  }

  @Builder
  modeTab(idx: number, label: string) {
    Text(label)
      .fontSize(13)
      .fontColor(this.mode === idx ? Color.White : '#7A706A')
      .backgroundColor(this.mode === idx ? '#8C3B2E' : '#EFE8DF')
      .borderRadius(14)
      .padding({ left: 14, right: 14, top: 6, bottom: 6 })
      .margin({ right: 8 })
      .onClick(() => { this.mode = idx; this.msg = ''; })
  }
}
