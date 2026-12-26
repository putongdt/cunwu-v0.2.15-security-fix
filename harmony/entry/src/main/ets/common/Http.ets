import { http } from '@kit.NetworkKit';
import { Store } from './Store';

/** 统一返回体：code=0 成功 */
export interface ApiResp<T> {
  code: number;
  msg: string;
  data: T;
}

export class ApiError extends Error {
  code: number;

  constructor(code: number, msg: string) {
    super(msg);
    this.code = code;
  }
}

/**
 * HTTP 封装
 *
 * 与服务端的约定（见 docs/07）：
 *  - 村民接口：Authorization: Bearer <设备令牌>
 *  - 管理接口：X-Admin-Token: <管理令牌>（本客户端只用村民令牌）
 *  - 服务端自 v0.2.15 起返回真实 HTTP 状态码，这里按状态码 + body.code 双重判断
 */
export class Http {
  private static async send(method: http.RequestMethod, path: string, body?: Object): Promise<string> {
    const base = await Store.baseUrl();
    const token = await Store.token();
    const header: Record<string, string> = { 'Content-Type': 'application/json' };
    if (token.length > 0) {
      header['Authorization'] = `Bearer ${token}`;
    }
    const req = http.createHttp();
    try {
      const res = await req.request(`${base}${path}`, {
        method: method,
        header: header,
        extraData: body === undefined ? undefined : JSON.stringify(body),
        connectTimeout: 15000,
        readTimeout: 20000
      });
      const text = typeof res.result === 'string' ? res.result : JSON.stringify(res.result);
      if (res.responseCode < 200 || res.responseCode >= 300) {
        // 业务错误也带 JSON 体，优先取 msg
        const msg = Http.peekMsg(text);
        throw new ApiError(res.responseCode, msg.length > 0 ? msg : `网络异常（HTTP ${res.responseCode}）`);
      }
      return text;
    } finally {
      req.destroy();
    }
  }

  private static peekMsg(text: string): string {
    try {
      const o = JSON.parse(text) as ApiResp<Object>;
      return o.msg;
    } catch (e) {
      return '';
    }
  }

  static async get<T>(path: string): Promise<T> {
    const text = await Http.send(http.RequestMethod.GET, path);
    const o = JSON.parse(text) as ApiResp<T>;
    if (o.code !== 0) {
      throw new ApiError(o.code, o.msg);
    }
    return o.data;
  }

  static async post<T>(path: string, body: Object): Promise<T> {
    const text = await Http.send(http.RequestMethod.POST, path, body);
    const o = JSON.parse(text) as ApiResp<T>;
    if (o.code !== 0) {
      throw new ApiError(o.code, o.msg);
    }
    return o.data;
  }
}
