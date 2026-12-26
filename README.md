# 村民议事 · v0.2.15 安全修复版（安卓 + 服务端）

面向 3000 人以下自然村的村民自治协作平台。本仓库是 **v0.2.14 基线 + 安全审计修复**后的完整交付：安卓客户端源码与安装包、服务端源码与安装包、部署脚本、数据库脚本、说明文档。

相对基线（v0.2.14）的改动，见 `docs/08-安全修复记录.md`，要点：

- 一次性设备令牌改为**取走即删 + 7 天过期 + 轮询限速**；设备令牌按 `token-ttl-days` 真正判过期
- 迁移码改 8 位字母数字，**错 5 次作废**，按手机号 + 设备双维度限速
- 附件上传 `bizType` 白名单 + 扩展名白名单 + 路径断言；下载改走带鉴权的 `/api/files/{id}`，nginx `/files/` 改 `internal`
- 数据库补齐 **8 条唯一约束**（手机号、设备、管理员名、迁移码、会话成员、议题票、意见票、删除表决票）
- 禁言统一收口：单聊、REST 频道、WebSocket 三条路都拦
- 新增 `ChannelAccess`：频道读写按会话成员校验，解散/关闭只能读历史
- 全链路去明文：nginx 443 + HSTS，安卓禁明文，**WebSocket 改 AUTH 帧**（令牌不进 URL）
- 管理令牌与村民令牌分离（`Caller.kind`），管理令牌不能读私聊/会话/附件
- 归档 purge / 用量统计 / 流式摘要 / 审计日志分页 / 改密吊销旧会话 / 真实 HTTP 状态码 / 备份含附件

> 仍有三处未修（如实记录在 `docs/08`）：二维码需要证书 pinning、归档包含明文个人信息、安卓私聊无跨设备同步。

## 目录结构

```
android/            安卓客户端源码（Kotlin + Jetpack Compose）
server/             服务端源码（Spring Boot 3.3.5 + Kotlin 1.9.25）
db/schema.sql       权威建表脚本（44 表 + 8 unique + 9 索引）
deploy/             nginx.conf（含 TLS）/ docker-compose.yml / backup.sh / build.sh
docs/               说明文档 01～08
apk/                安装包
server-jar/         服务端可执行 jar
```

## 安装包

| 文件 | 说明 | 大小 | SHA-256 |
|---|---|---|---|
| `apk/村民议事-v0.2.15-演示版.apk` | 演示包，包名 `com.village.app.demo`，内置模拟数据、免注册直接进，**不连服务器** | 16.2 MB | `1845760fafa514cfb2aef010a08058e7f8846f475b9faabfc9f2d7e91d56f328` |
| `apk/村民议事-v0.2.15-正式版.apk` | 正式包，包名 `com.village.app`，连真实服务器（地址在 App 内配置） | 10.5 MB | `736084a1ad36b2ec056485535482d7ad735744c69dd242debc37d79c7660a04b` |
| `server-jar/village-server-v1.1.jar` | 服务端 jar（含本次全部修复） | 56.8 MB | `9a459fc739a2671f7855d52d7ef8e26892abe700bd17d6a08c1715c49832caad` |

两个 APK 用同一把测试签名（`CN=Demo Village`），与基线版签名一致，可直接覆盖升级；正式对外发布请自行用自有 keystore 重新签名（`-PstorePassword=… -PkeyPassword=…`）。

## 快速启动（服务端）

```bash
# 演示模式：H2 内存库，一个 jar 直接起（H2 控制台默认关闭）
java -jar server-jar/village-server-v1.1.jar --spring.profiles.active=demo --server.port=18091

# 正式模式：MySQL 8.0，先导入 db/schema.sql
export DB_HOST=127.0.0.1 DB_NAME=village DB_USER=village DB_PASSWORD=***
export CORS_ORIGINS=https://your-domain.cn PUBLIC_BASE_URL=https://your-domain.cn
java -jar server-jar/village-server-v1.1.jar
```

## 上线前三件事（务必）

1. **换证书**：`deploy/nginx.conf` 里的 `your-domain.cn` 和 `deploy/certs/` 换成自己的（明文已禁用，没有 HTTPS 连不上）。
2. **配白名单**：`CORS_ORIGINS`、`PUBLIC_BASE_URL` 设成自己的域名。
3. **重建数据库**：用本仓库的 `db/schema.sql`；老库先备份，再用 `ALTER TABLE` 补 8 条唯一约束（见 `docs/08`）。

## 自己编译

```bash
# 服务端（JDK 17）
cd server && gradle bootJar

# 安卓（JDK 17 + Android SDK 35/36）
cd android
gradle assembleDebug -Pdemo=true                        # 演示包
gradle assembleRelease -Pdemo=false \
  -PstorePassword=你的口令 -PkeyPassword=你的口令        # 正式包
# 混淆默认关闭，确认真机跑通后再加 -Pminify=true
```

## 华为（鸿蒙）与苹果（iOS）版

**本仓库不含华为、苹果版源码——这两端尚未开发。** 当前交付范围是"先定稿安卓，其他端随后"，所以只有安卓客户端与服务端。

服务端是标准 REST + WebSocket，接口见 `docs/07`，任何一端实现同一套接口即可接入，无需改服务端。鸿蒙端可复用安卓的接口层（HTTP/WS 封装），iOS 需单独实现。

## 文档

| 文件 | 内容 |
|---|---|
| `docs/01-架构与组织模型.md` | 四类主体、交叉任职、表决无行政效力 |
| `docs/02-部署与备案清单.md` | 上线步骤、备案、证书 |
| `docs/03-接口清单.md` | 接口索引（指向 07） |
| `docs/04-使用说明.md` | 安装、上手、排障 |
| `docs/05-源码审核说明.md` | 九条已定口径 + 端间差距 |
| `docs/06-安卓客户端源码说明.md` | 模块图、编译、对接点 |
| `docs/07-服务端源码与接口说明.md` | 启动、结构、鉴权、接口、表结构、配置 |
| `docs/08-安全修复记录.md` | 本次审计逐条修复对照 + 未修项 + 实测记录 |

## 许可与数据

代码可自由用于本村自建。仓库内文档与演示数据均为虚构示例，不含任何真实村民信息。
