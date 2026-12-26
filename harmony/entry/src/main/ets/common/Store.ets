import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import { AppConfig } from './Config';

/**
 * 本机存储：令牌、设备号、服务端地址
 *
 * 与安卓/苹果端保持一致的口径：
 *  - 令牌只存本机，卸载即失效（需重新核验或迁移码）
 *  - 不存密码（本平台村民不设密码）
 */
export class Store {
  private static pref: preferences.Preferences | null = null;

  static async init(ctx: common.UIAbilityContext): Promise<void> {
    if (Store.pref == null) {
      Store.pref = await preferences.getPreferences(ctx, 'cunwu');
    }
  }

  private static async get(key: string): Promise<string> {
    if (Store.pref == null) {
      return '';
    }
    return (await Store.pref.get(key, '')) as string;
  }

  private static async put(key: string, value: string): Promise<void> {
    if (Store.pref == null) {
      return;
    }
    await Store.pref.put(key, value);
    await Store.pref.flush();
  }

  static async baseUrl(): Promise<string> {
    const v = await Store.get('baseUrl');
    return v.length > 0 ? v : AppConfig.DEFAULT_BASE_URL;
  }

  static async setBaseUrl(v: string): Promise<void> {
    let url = v.trim();
    while (url.endsWith('/')) {
      url = url.substring(0, url.length - 1);
    }
    await Store.put('baseUrl', url);
  }

  static async token(): Promise<string> {
    return await Store.get('token');
  }

  static async setToken(v: string): Promise<void> {
    await Store.put('token', v);
  }

  static async memberId(): Promise<number> {
    const v = await Store.get('memberId');
    return v.length > 0 ? Number(v) : 0;
  }

  static async setMemberId(v: number): Promise<void> {
    await Store.put('memberId', `${v}`);
  }

  /** 设备号：首次启动生成，卸载重装会变（正好触发重新核验） */
  static async deviceId(): Promise<string> {
    let v = await Store.get('deviceId');
    if (v.length === 0) {
      v = `hm-${Date.now()}-${Math.floor(Math.random() * 1000000)}`;
      await Store.put('deviceId', v);
    }
    return v;
  }

  static async clearSession(): Promise<void> {
    await Store.put('token', '');
    await Store.put('memberId', '0');
  }
}
