import { webSocket } from '@kit.NetworkKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppConfig } from './Config';
import { Store } from './Store';

export type SocketListener = (type: string, payload: string) => void;

/**
 * 长连接封装
 *
 * v0.2.15：连上后第一帧发 AUTH，令牌不进 URL；服务端收到 AUTH 前拒绝 CHAT/DM
 * v0.2.14：令牌拼在 /ws?token=…（旧服务端才需要，靠 AppConfig.WS_AUTH_FRAME 切）
 */
export class Socket {
  private ws: webSocket.WebSocket | null = null;
  private heartbeat: number = -1;
  private retryTimer: number = -1;
  private retry: boolean = false;
  private listeners: SocketListener[] = [];

  async connect(): Promise<void> {
    const token = await Store.token();
    if (token.length === 0) {
      return;
    }
    this.closeQuietly();
    this.retry = true;

    const base = await Store.baseUrl();
    let url = base.replace('https://', 'wss://').replace('http://', 'ws://') + '/ws';
    if (!AppConfig.WS_AUTH_FRAME) {
      url = `${url}?token=${encodeURIComponent(token)}`;
    }

    const ws = webSocket.createWebSocket();
    this.ws = ws;

    ws.on('open', () => {
      if (AppConfig.WS_AUTH_FRAME) {
        ws.send(JSON.stringify({ type: 'AUTH', token: token }), (err: BusinessError) => {
          if (err) {
            this.closeQuietly();
          }
        });
      }
      this.startHeartbeat();
    });

    ws.on('message', (err: BusinessError, value: string | ArrayBuffer) => {
      if (err) {
        return;
      }
      if (typeof value !== 'string') {
        return;
      }
      let type = '';
      try {
        const o = JSON.parse(value) as Record<string, string>;
        type = o.type;
      } catch (e) {
        type = '';
      }
      if (type === 'PONG') {
        return;
      }
      this.listeners.forEach((fn: SocketListener) => fn(type, value));
    });

    ws.on('close', () => {
      this.stopHeartbeat();
      this.scheduleReconnect();
    });

    ws.on('error', () => {
      this.stopHeartbeat();
      this.scheduleReconnect();
    });

    await ws.connect(url);
  }

  onMessage(fn: SocketListener): void {
    this.listeners.push(fn);
  }

  send(obj: Object): void {
    if (this.ws == null) {
      return;
    }
    this.ws.send(JSON.stringify(obj), () => {
    });
  }

  disconnect(): void {
    this.retry = false;
    this.stopHeartbeat();
    this.closeQuietly();
  }

  private startHeartbeat(): void {
    this.stopHeartbeat();
    this.heartbeat = setInterval(() => {
      this.send({ type: 'PING' });
    }, AppConfig.HEARTBEAT_MS);
  }

  private stopHeartbeat(): void {
    if (this.heartbeat >= 0) {
      clearInterval(this.heartbeat);
      this.heartbeat = -1;
    }
  }

  private scheduleReconnect(): void {
    if (!this.retry) {
      return;
    }
    if (this.retryTimer >= 0) {
      clearTimeout(this.retryTimer);
    }
    this.retryTimer = setTimeout(() => {
      this.retryTimer = -1;
      this.connect();
    }, AppConfig.RECONNECT_MS);
  }

  private closeQuietly(): void {
    const ws = this.ws;
    this.ws = null;
    if (ws != null) {
      ws.close({ code: 1000, reason: 'bye' }, () => {
      });
    }
  }
}

export const socket: Socket = new Socket();
