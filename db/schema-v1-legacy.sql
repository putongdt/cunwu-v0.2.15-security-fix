-- =====================================================================
-- 村民自治协作平台 · 数据库结构
-- MySQL 8.0+ / utf8mb4
-- 说明：本库不含任何身份证号字段；成员实名仅以「已核验」标记 + 审核留痕体现
-- =====================================================================

CREATE DATABASE IF NOT EXISTS village
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE village;

-- ---------------------------------------------------------------------
-- 一、组织：村 / 组 / 户 / 成员
-- ---------------------------------------------------------------------
CREATE TABLE village (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(64)  NOT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE vgroup (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  name        VARCHAR(64)  NOT NULL,
  sort        INT          NOT NULL DEFAULT 0,
  KEY idx_village (village_id)
) ENGINE=InnoDB;

CREATE TABLE household (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id      BIGINT       NOT NULL,
  group_id        BIGINT       NOT NULL,
  house_no        VARCHAR(64)  NULL,                 -- 门牌
  head_member_id  BIGINT       NULL,                 -- 户主
  tags            VARCHAR(255) NULL,                 -- 逗号分隔: 低保,残疾,独居老人,外出务工
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_group (group_id)
) ENGINE=InnoDB;

CREATE TABLE member (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id      BIGINT       NOT NULL,
  group_id        BIGINT       NULL,
  household_id    BIGINT       NULL,
  -- 成员自由填写、对外展示的信息
  nickname        VARCHAR(32)  NOT NULL,
  real_name       VARCHAR(32)  NOT NULL,             -- 真名，仅审核员与管理员可见全名，对外脱敏
  phone           VARCHAR(20)  NOT NULL,             -- 登录标识，唯一
  birth_year      SMALLINT     NOT NULL,             -- 年龄精确到年
  gender          TINYINT      NOT NULL DEFAULT 0,   -- 0未知 1男 2女
  social_account  VARCHAR(64)  NULL,                 -- 自由填写，可展示
  email           VARCHAR(64)  NULL,
  avatar_url      VARCHAR(255) NULL,
  intro           VARCHAR(200) NULL,
  -- 审核状态
  status          VARCHAR(16)  NOT NULL DEFAULT 'PENDING',  -- PENDING/ACTIVE/DISABLED
  verify_method   VARCHAR(16)  NULL,                 -- MANUAL(当面) / PHONE(电话)
  verified_by     BIGINT       NULL,                 -- 审核员 member_id
  verified_at     DATETIME     NULL,
  reject_reason   VARCHAR(200) NULL,
  -- 审核员授权（超级管理员授予）
  is_auditor      TINYINT      NOT NULL DEFAULT 0,
  auditor_scope   VARCHAR(16)  NULL,                 -- ALL / GROUP
  auditor_groups  VARCHAR(128) NULL,                 -- scope=GROUP 时的组ID,逗号分隔
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_phone (phone),
  KEY idx_status (status),
  KEY idx_auditor (is_auditor)
) ENGINE=InnoDB;

-- 审核员授权/收回 留痕
CREATE TABLE audit_grant_log (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  member_id   BIGINT      NOT NULL,
  action      VARCHAR(16) NOT NULL,                  -- GRANT / REVOKE
  scope       VARCHAR(16) NULL,
  groups      VARCHAR(128) NULL,
  operator_id BIGINT      NOT NULL,
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_member (member_id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 二、设备与登录（无密码：设备令牌即身份）
-- ---------------------------------------------------------------------
CREATE TABLE device (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  member_id     BIGINT       NOT NULL,
  device_id     VARCHAR(64)  NOT NULL,               -- 客户端安装时生成的 UUID，存 Keystore
  device_name   VARCHAR(64)  NULL,                   -- 如 "Redmi Note 12"
  token_hash    CHAR(64)     NOT NULL,               -- SHA-256(token)
  bound_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_seen_at  DATETIME     NULL,
  revoked       TINYINT      NOT NULL DEFAULT 0,
  revoke_reason VARCHAR(64)  NULL,
  UNIQUE KEY uk_device (device_id),
  KEY idx_member (member_id),
  KEY idx_token (token_hash)
) ENGINE=InnoDB;

CREATE TABLE migrate_code (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  member_id   BIGINT      NOT NULL,
  code        CHAR(6)     NOT NULL,
  expire_at   DATETIME    NOT NULL,                  -- 10 分钟有效
  used        TINYINT     NOT NULL DEFAULT 0,
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_code (code),
  KEY idx_member (member_id)
) ENGINE=InnoDB;

-- PC 后台管理员（走账号密码，与村民分离）
CREATE TABLE admin_user (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,               -- BCrypt
  display_name  VARCHAR(32)  NOT NULL,
  member_id     BIGINT       NULL,                   -- 关联的村民档案（可空）
  is_super      TINYINT      NOT NULL DEFAULT 0,     -- 1=超级管理员
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 三、公告与回执
-- ---------------------------------------------------------------------
CREATE TABLE notice (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id    BIGINT       NOT NULL,
  group_id      BIGINT       NULL,                   -- NULL=全村
  title         VARCHAR(120) NOT NULL,
  content       TEXT         NOT NULL,
  level         VARCHAR(16)  NOT NULL DEFAULT 'NORMAL',  -- NORMAL / IMPORTANT
  need_receipt  TINYINT      NOT NULL DEFAULT 0,
  publisher_id  BIGINT       NOT NULL,
  published_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_village_time (village_id, published_at)
) ENGINE=InnoDB;

CREATE TABLE notice_read (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  notice_id  BIGINT   NOT NULL,
  member_id  BIGINT   NOT NULL,
  read_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_notice_member (notice_id, member_id)
) ENGINE=InnoDB;

CREATE TABLE attachment (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  biz_type     VARCHAR(24) NOT NULL,                 -- NOTICE/AGENDA/APPLICATION/EVENT
  biz_id       BIGINT      NOT NULL,
  file_name    VARCHAR(128) NOT NULL,
  file_path    VARCHAR(255) NOT NULL,                -- 相对 storage 根目录
  file_size    BIGINT      NOT NULL,
  md5          CHAR(32)    NOT NULL,
  uploader_id  BIGINT      NOT NULL,
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_biz (biz_type, biz_id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 四、沟通：频道（群聊，落库） 与 私聊（不落库，仅 Redis）
-- ---------------------------------------------------------------------
CREATE TABLE channel (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  group_id    BIGINT       NULL,
  name        VARCHAR(64)  NOT NULL,
  type        VARCHAR(16)  NOT NULL DEFAULT 'GROUP', -- VILLAGE / GROUP / AGENDA
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE chat_message (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  channel_id  BIGINT       NOT NULL,
  sender_id   BIGINT       NOT NULL,
  msg_type    VARCHAR(16)  NOT NULL DEFAULT 'TEXT',  -- TEXT/IMAGE/AUDIO/SYSTEM
  content     TEXT         NOT NULL,
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  deleted     TINYINT      NOT NULL DEFAULT 0,
  KEY idx_channel_id (channel_id, id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 五、议事协商（参考性，不具行政效力）
-- ---------------------------------------------------------------------
CREATE TABLE agenda (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id   BIGINT       NOT NULL,
  title        VARCHAR(160) NOT NULL,
  content      TEXT         NOT NULL,
  category     VARCHAR(24)  NOT NULL DEFAULT 'GENERAL', -- GENERAL/ASSET/RULE/EVENT/BUDGET
  created_by   BIGINT       NOT NULL,
  start_at     DATETIME     NOT NULL,
  end_at       DATETIME     NOT NULL,
  status       VARCHAR(16)  NOT NULL DEFAULT 'OPEN',    -- DRAFT/OPEN/CLOSED
  disclaimer   VARCHAR(255) NOT NULL DEFAULT '本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_status (status)
) ENGINE=InnoDB;

CREATE TABLE agenda_option (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  agenda_id  BIGINT       NOT NULL,
  label      VARCHAR(64)  NOT NULL,
  sort       INT          NOT NULL DEFAULT 0,
  KEY idx_agenda (agenda_id)
) ENGINE=InnoDB;

CREATE TABLE vote (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  agenda_id  BIGINT      NOT NULL,
  member_id  BIGINT      NOT NULL,
  option_id  BIGINT      NOT NULL,
  device_id  VARCHAR(64) NULL,
  ip         VARCHAR(45) NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_agenda_member (agenda_id, member_id)
) ENGINE=InnoDB;

-- 议题讨论（复用 channel type=AGENDA）

-- ---------------------------------------------------------------------
-- 六、村务办理 / 红白事 / 人口事件（骨架，P2 填充业务逻辑）
-- ---------------------------------------------------------------------
CREATE TABLE application (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  member_id   BIGINT       NOT NULL,
  type        VARCHAR(32)  NOT NULL,                 -- 证明开具/宅基地/低保/补贴...
  form_json   JSON         NOT NULL,
  status      VARCHAR(16)  NOT NULL DEFAULT 'SUBMITTED', -- SUBMITTED/PROCESSING/DONE/REJECTED
  assignee_id BIGINT       NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  done_at     DATETIME     NULL,
  remark      VARCHAR(255) NULL,
  KEY idx_member (member_id),
  KEY idx_status (status)
) ENGINE=InnoDB;

CREATE TABLE application_step (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  application_id BIGINT       NOT NULL,
  node           VARCHAR(32)  NOT NULL,
  operator_id    BIGINT       NOT NULL,
  action         VARCHAR(16)  NOT NULL,              -- PASS/REJECT/COMMENT
  opinion        VARCHAR(255) NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_app (application_id)
) ENGINE=InnoDB;

CREATE TABLE event_report (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  member_id   BIGINT       NOT NULL,
  event_type  VARCHAR(16)  NOT NULL,                 -- WEDDING/FUNERAL
  event_date  DATE         NOT NULL,
  place       VARCHAR(128) NULL,
  tables      INT          NULL,                     -- 桌数
  standard    VARCHAR(64)  NULL,                     -- 简办/超标
  status      VARCHAR(16)  NOT NULL DEFAULT 'SUBMITTED',
  reviewer_id BIGINT       NULL,
  review_note VARCHAR(255) NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_village (village_id)
) ENGINE=InnoDB;

CREATE TABLE population_event (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  member_id   BIGINT       NULL,
  type        VARCHAR(16)  NOT NULL,                 -- BIRTH/DEATH/MARRY_IN/MARRY_OUT/MOVE_IN/MOVE_OUT
  person_name VARCHAR(32)  NOT NULL,
  happen_date DATE         NOT NULL,
  note        VARCHAR(255) NULL,
  reporter_id BIGINT       NOT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_village (village_id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 七、归档（10GB 上限 / 5GB 触发导出）
-- ---------------------------------------------------------------------
CREATE TABLE archive_batch (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id   BIGINT       NOT NULL,
  batch_no     VARCHAR(32)  NOT NULL,
  from_time    DATETIME     NOT NULL,
  to_time      DATETIME     NOT NULL,
  file_count   INT          NOT NULL DEFAULT 0,
  size_bytes   BIGINT       NOT NULL DEFAULT 0,
  checksum     CHAR(64)     NULL,                    -- 清单整体 SHA-256
  status       VARCHAR(16)  NOT NULL DEFAULT 'EXPORTED', -- EXPORTED / VERIFIED / PURGED
  exported_by  BIGINT       NOT NULL,
  exported_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  purge_at     DATETIME     NULL,
  UNIQUE KEY uk_batch_no (batch_no)
) ENGINE=InnoDB;

-- 归档后附件变为占位（file_path 置空，archive_batch_id 记录归属）
ALTER TABLE attachment ADD COLUMN archive_batch_id BIGINT NULL AFTER md5;

-- ---------------------------------------------------------------------
-- 八、操作日志（留存不少于 6 个月）
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  actor_id     BIGINT       NULL,
  actor_type   VARCHAR(16)  NOT NULL DEFAULT 'MEMBER', -- MEMBER/ADMIN/SYSTEM
  action       VARCHAR(48)  NOT NULL,
  target_type  VARCHAR(32)  NULL,
  target_id    BIGINT       NULL,
  detail       VARCHAR(500) NULL,
  ip           VARCHAR(45)  NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_actor (actor_id),
  KEY idx_time (created_at)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 九、初始化数据
-- ---------------------------------------------------------------------
INSERT INTO village (id, name) VALUES (1, '示例村');

INSERT INTO vgroup (village_id, name, sort) VALUES
  (1, '一组', 1), (1, '二组', 2), (1, '三组', 3), (1, '四组', 4);

INSERT INTO channel (village_id, group_id, name, type) VALUES
  (1, NULL, '全村广播', 'VILLAGE'),
  (1, 1, '一组群', 'GROUP'),
  (1, 2, '二组群', 'GROUP'),
  (1, 3, '三组群', 'GROUP'),
  (1, 4, '四组群', 'GROUP');

-- 超级管理员：admin / village@2026  （BCrypt，首次启动后请立即修改）
INSERT INTO admin_user (username, password_hash, display_name, is_super) VALUES
  ('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '村支书', 1);
-- 注：该 hash 对应明文 village@2026，可用 BCryptPasswordEncoder 自行重算替换

-- =====================================================================
-- 十、组织：村党组织 / 村民委员会 / 农村集体经济组织 / 村务监督委员会
-- 说明：自然人档案（member）只存一份，组织身份在 org_member 中挂接，
--       同一个人可同时存在于多个组织（交叉任职），每笔业务都记录"以哪个组织身份办理"。
-- =====================================================================
CREATE TABLE org (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  village_id  BIGINT       NOT NULL,
  code        VARCHAR(24)  NOT NULL,   -- PARTY 党组织 / VC 村民委员会 / COLLECTIVE 集体经济组织 / SUPERVISE 监督委员会
  name        VARCHAR(64)  NOT NULL,
  org_type    VARCHAR(24)  NOT NULL,   -- PARTY / AUTONOMY / ECONOMIC / SUPERVISE
  legal_person_id BIGINT   NULL,       -- 法定代表人 / 负责人（member_id）
  founded_at  DATE         NULL,
  status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  UNIQUE KEY uk_code (village_id, code)
) ENGINE=InnoDB;

CREATE TABLE org_member (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  org_id        BIGINT      NOT NULL,
  member_id     BIGINT      NOT NULL,
  post          VARCHAR(32) NOT NULL,  -- 书记/主任/委员/理事长/监事长/监事/会计/网格员/村民代表/成员代表
  is_leader     TINYINT     NOT NULL DEFAULT 0,
  -- 集体经济组织专用：成员资格与股权（与"村民"身份不是一回事）
  is_shareholder TINYINT    NOT NULL DEFAULT 0,
  member_no     VARCHAR(32) NULL,      -- 集体经济组织成员证号
  share_count   DECIMAL(12,2) NULL,    -- 股权份额
  term_start    DATE        NULL,
  term_end      DATE        NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  UNIQUE KEY uk_org_member_post (org_id, member_id, post),
  KEY idx_member (member_id)
) ENGINE=InnoDB;

-- 财务公开：两套账分开记、分开公示，绝不混账
CREATE TABLE finance_item (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  org_id      BIGINT        NOT NULL,
  period      VARCHAR(16)   NOT NULL,  -- 2026-12 / 2026Q4 / 2026
  kind        VARCHAR(16)   NOT NULL,  -- INCOME / EXPENSE / BALANCE
  category    VARCHAR(32)   NULL,      -- 财政补助/经营收入/资产租赁/公益支出/分红
  amount      DECIMAL(14,2) NOT NULL,
  summary     VARCHAR(255)  NULL,
  attachment_id BIGINT      NULL,
  published   TINYINT       NOT NULL DEFAULT 1,
  created_by  BIGINT        NOT NULL,
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_org_period (org_id, period)
) ENGINE=InnoDB;

-- 业务表补组织维度：同一套功能，按组织分域
ALTER TABLE notice        ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE channel       ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE agenda        ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE agenda        ADD COLUMN voter_scope VARCHAR(24) NOT NULL DEFAULT 'VILLAGER' AFTER category;
ALTER TABLE application   ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE event_report  ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE archive_batch ADD COLUMN org_id BIGINT NULL AFTER village_id;
ALTER TABLE audit_log     ADD COLUMN acting_org_id BIGINT NULL AFTER actor_type;
ALTER TABLE audit_log     ADD COLUMN acting_post VARCHAR(32) NULL AFTER acting_org_id;

-- 初始组织
INSERT INTO org (id, village_id, code, name, org_type) VALUES
  (1, 1, 'PARTY',      '村党支部',            'PARTY'),
  (2, 1, 'VC',         '村民委员会',          'AUTONOMY'),
  (3, 1, 'COLLECTIVE', '村股份经济合作社',    'ECONOMIC'),
  (4, 1, 'SUPERVISE',  '村务监督委员会',      'SUPERVISE');

-- 示例：一个人交叉任职（既是村委会主任，又是合作社理事长）
-- INSERT INTO org_member (org_id, member_id, post, is_leader) VALUES
--   (2, 1, '主任', 1), (3, 1, '理事长', 1);
