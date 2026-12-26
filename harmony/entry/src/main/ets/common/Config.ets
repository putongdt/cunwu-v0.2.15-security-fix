/**
 * 全局配置
 *
 * 服务端地址可在登录页修改，默认留空，由扫码/手输写入，避免把某个域名硬编码进包里。
 */
export class AppConfig {
  /** 默认服务端地址（正式部署时改成自己的 https 域名） */
  static readonly DEFAULT_BASE_URL: string = 'https://your-domain.cn';

  /**
   * WebSocket 鉴权方式，与服务端版本匹配：
   *  - true  ：v0.2.15 起，连上后发 {"type":"AUTH","token":…}，令牌不进 URL
   *  - false ：v0.2.14 及更早，令牌拼在 /ws?token=… 上
   */
  static readonly WS_AUTH_FRAME: boolean = true;

  /** 单条消息与服务端一致：2000 字截断，单聊 1000 字 */
  static readonly MAX_TEXT: number = 2000;

  /** 心跳间隔（毫秒），服务端 90 秒无心跳判离线 */
  static readonly HEARTBEAT_MS: number = 25000;

  /** 断线重连间隔 */
  static readonly RECONNECT_MS: number = 5000;

  /** 演示模式：不连服务器，用内置假数据把界面跑起来 */
  static readonly DEMO: boolean = false;
}
