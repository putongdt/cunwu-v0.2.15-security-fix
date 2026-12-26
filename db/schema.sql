-- =====================================================================
-- 村民议事 · 服务端权威建表脚本（MySQL 8.0）
--
-- 生成方式：java -jar village-server-0.1.0.jar --spring.profiles.active=ddl
-- 本文件由实体注解生成，勿手改表结构；改实体后重新生成再覆盖本文件。
--
-- 2026-12-27 修复审计口径：原来的 schema 是 Hibernate 直接导出、零唯一约束，
-- 同一个手机号能注册两遍、同一人能给同一议题投两票。现在补齐：
--   uk_member_phone        member.phone
--   uk_device_id           device.device_id
--   uk_admin_username      admin_user.username
--   uk_migrate_code        migrate_code.code
--   uk_session_member      session_member(session_id, member_id)
--   uk_agenda_member       vote(agenda_id, member_id)
--   uk_feed_member         feed_vote(feed_id, member_id)
--   uk_request_member      del_ballot(request_id, member_id)
-- 末尾追加的索引用于高频查询（不是实体生成，重生成后需重新追加）。
-- =====================================================================

create table admin_pass_reset (confirmed_at datetime(6), confirmed_by bigint, id bigint not null auto_increment, requested_at datetime(6), requested_by bigint not null, target_admin_id bigint not null, confirmed_by_name varchar(255), requested_by_name varchar(255), state varchar(255), target_name varchar(255), temp_hash varchar(255), primary key (id)) engine=InnoDB;
create table admin_user (is_super integer not null, must_change_pass integer not null, created_at datetime(6), id bigint not null auto_increment, member_id bigint, password_changed_at datetime(6), display_name varchar(255), password_hash varchar(255), username varchar(255), primary key (id)) engine=InnoDB;
create table agenda (created_at datetime(6), created_by bigint not null, end_at datetime(6), id bigint not null auto_increment, org_id bigint, start_at datetime(6), village_id bigint not null, title varchar(120), category varchar(255), content TEXT, disclaimer varchar(255), status varchar(255), voter_scope varchar(255), primary key (id)) engine=InnoDB;
create table agenda_option (sort integer not null, agenda_id bigint not null, id bigint not null auto_increment, label varchar(255), primary key (id)) engine=InnoDB;
create table alert (active integer not null, id bigint not null auto_increment, unit_id bigint, updated_at datetime(6), updated_by bigint not null, village_id bigint not null, title varchar(120), body TEXT, kind varchar(255), names varchar(255), primary key (id)) engine=InnoDB;
create table application (assignee_id bigint, created_at datetime(6), done_at datetime(6), id bigint not null auto_increment, member_id bigint not null, village_id bigint not null, form_json TEXT, remark varchar(255), status varchar(255), type varchar(255), primary key (id)) engine=InnoDB;
create table archive_batch (file_count integer not null, exported_at datetime(6), exported_by bigint not null, from_time datetime(6), id bigint not null auto_increment, org_id bigint, purge_at datetime(6), size_bytes bigint not null, to_time datetime(6), village_id bigint not null, batch_no varchar(255), checksum varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table attachment (archive_batch_id bigint, biz_id bigint not null, created_at datetime(6), file_size bigint not null, id bigint not null auto_increment, uploader_id bigint not null, biz_type varchar(255), file_name varchar(255), file_path varchar(255), md5 varchar(255), primary key (id)) engine=InnoDB;
create table audit_grant_log (created_at datetime(6), id bigint not null auto_increment, member_id bigint not null, operator_id bigint not null, action varchar(255), groups varchar(255), scope varchar(255), primary key (id)) engine=InnoDB;
create table audit_log (acting_org_id bigint, actor_id bigint, created_at datetime(6), id bigint not null auto_increment, target_id bigint, detail varchar(1000), acting_post varchar(255), action varchar(255), actor_type varchar(255), ip varchar(255), target_type varchar(255), primary key (id)) engine=InnoDB;
create table channel (created_at datetime(6), group_id bigint, id bigint not null auto_increment, org_id bigint, village_id bigint not null, name varchar(255), type varchar(255), primary key (id)) engine=InnoDB;
create table chat_message (deleted integer not null, channel_id bigint not null, created_at datetime(6), deleted_at datetime(6), id bigint not null auto_increment, sender_id bigint not null, content TEXT, deleted_by varchar(255), deleted_reason TEXT, msg_type varchar(255), primary key (id)) engine=InnoDB;
create table chat_session (locked integer not null, channel_id bigint, closed_at datetime(6), created_at datetime(6), id bigint not null auto_increment, owner_id bigint not null, peer_id bigint, unit_id bigint, village_id bigint not null, kind varchar(255), name varchar(255), state varchar(255), primary key (id)) engine=InnoDB;
create table del_ballot (created_at datetime(6), id bigint not null auto_increment, member_id bigint not null, request_id bigint not null, decision varchar(255), primary key (id)) engine=InnoDB;
create table del_request (required integer not null, closed_at datetime(6), created_at datetime(6), created_by bigint not null, id bigint not null auto_increment, target_id bigint not null, village_id bigint not null, reason varchar(255), status varchar(255), target_type varchar(255), primary key (id)) engine=InnoDB;
create table device (revoked integer not null, bound_at datetime(6), id bigint not null auto_increment, last_seen_at datetime(6), member_id bigint not null, device_id varchar(255), device_name varchar(255), revoke_reason varchar(255), token_hash varchar(255), primary key (id)) engine=InnoDB;
create table edit_request (created_at datetime(6), handled_at datetime(6), handled_by bigint, id bigint not null auto_increment, member_id bigint not null, field varchar(255), new_value varchar(255), note varchar(255), old_value varchar(255), reason varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table event_report (event_date date, tables integer, created_at datetime(6), id bigint not null auto_increment, member_id bigint not null, reviewer_id bigint, village_id bigint not null, event_type varchar(255), place varchar(255), review_note varchar(255), standard varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table feed_item (need_vote integer not null, created_at datetime(6), created_by bigint not null, end_at datetime(6), id bigint not null auto_increment, org_id bigint, start_at datetime(6), unit_id bigint, village_id bigint not null, withdrawn_at datetime(6), title varchar(120), body TEXT, category varchar(255), level varchar(255), status varchar(255), withdraw_reason varchar(255), primary key (id)) engine=InnoDB;
create table feed_opinion (created_at datetime(6), feed_id bigint not null, id bigint not null auto_increment, member_id bigint not null, text TEXT, primary key (id)) engine=InnoDB;
create table feed_option (sort integer not null, feed_id bigint not null, id bigint not null auto_increment, label varchar(255), primary key (id)) engine=InnoDB;
create table feed_vote (created_at datetime(6), feed_id bigint not null, id bigint not null auto_increment, member_id bigint not null, option_id bigint not null, opinion varchar(1000), primary key (id)) engine=InnoDB;
create table finance_item (amount decimal(38,2), published integer not null, attachment_id bigint, created_at datetime(6), created_by bigint not null, id bigint not null auto_increment, org_id bigint not null, category varchar(255), kind varchar(255), period varchar(255), summary varchar(255), primary key (id)) engine=InnoDB;
create table idea (deleted integer not null, created_at datetime(6), deleted_by bigint, id bigint not null auto_increment, member_id bigint not null, village_id bigint not null, delete_reason varchar(255), kind varchar(255), text TEXT, primary key (id)) engine=InnoDB;
create table idea_comment (deleted integer not null, created_at datetime(6), id bigint not null auto_increment, idea_id bigint not null, member_id bigint not null, text TEXT, primary key (id)) engine=InnoDB;
create table ledger (published integer not null, created_at datetime(6), created_by bigint not null, id bigint not null auto_increment, org_id bigint, village_id bigint not null, title varchar(120), kind varchar(255), period varchar(255), rows_json TEXT, primary key (id)) engine=InnoDB;
create table member (birth_year integer not null, gender integer not null, is_auditor integer not null, created_at datetime(6), group_id bigint, household_id bigint, id bigint not null auto_increment, updated_at datetime(6), verified_at datetime(6), verified_by bigint, village_id bigint not null, auditor_groups varchar(255), auditor_scope varchar(255), avatar_url varchar(255), email varchar(255), intro varchar(255), nickname varchar(255), phone varchar(255), real_name varchar(255), reject_reason varchar(255), social_account varchar(255), status varchar(255), verify_method varchar(255), primary key (id)) engine=InnoDB;
create table member_perm (granted_at datetime(6), granted_by bigint not null, id bigint not null auto_increment, member_id bigint not null, perm varchar(255), primary key (id)) engine=InnoDB;
create table member_unit (active integer not null, is_leader integer not null, id bigint not null auto_increment, member_id bigint not null, unit_id bigint not null, updated_at datetime(6), post varchar(255), primary key (id)) engine=InnoDB;
create table migrate_code (attempts integer not null, used integer not null, created_at datetime(6), expire_at datetime(6), id bigint not null auto_increment, member_id bigint not null, code varchar(255), primary key (id)) engine=InnoDB;
create table mod_action (actor_id bigint not null, at datetime(6), id bigint not null auto_increment, target_id bigint not null, village_id bigint not null, action varchar(255), actor_name varchar(255), excerpt TEXT, reason TEXT, target_label varchar(255), target_type varchar(255), primary key (id)) engine=InnoDB;
create table mod_ban (active integer not null, days integer not null, by_admin_id bigint not null, id bigint not null auto_increment, lifted_at datetime(6), member_id bigint not null, start_at datetime(6), until_at datetime(6), village_id bigint not null, by_name varchar(255), kind varchar(255), lift_note varchar(255), reason TEXT, primary key (id)) engine=InnoDB;
create table notice (need_receipt integer not null, group_id bigint, id bigint not null auto_increment, org_id bigint, published_at datetime(6), publisher_id bigint not null, village_id bigint not null, title varchar(120), content TEXT, level varchar(255), primary key (id)) engine=InnoDB;
create table notice_read (id bigint not null auto_increment, member_id bigint not null, notice_id bigint not null, read_at datetime(6), primary key (id)) engine=InnoDB;
create table org (founded_at date, id bigint not null auto_increment, legal_person_id bigint, village_id bigint not null, code varchar(255), name varchar(255), org_type varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table org_member (is_leader integer not null, is_shareholder integer not null, share_count decimal(38,2), term_end date, term_start date, id bigint not null auto_increment, member_id bigint not null, org_id bigint not null, member_no varchar(255), post varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table population_event (happen_date date, created_at datetime(6), id bigint not null auto_increment, member_id bigint, reporter_id bigint not null, village_id bigint not null, note varchar(255), person_name varchar(255), type varchar(255), primary key (id)) engine=InnoDB;
create table post_catalog (exclusive integer not null, sort integer not null, id bigint not null auto_increment, level varchar(255), name varchar(255), primary key (id)) engine=InnoDB;
create table role_perm (id bigint not null auto_increment, perm varchar(255), post varchar(255), primary key (id)) engine=InnoDB;
create table seal_request (created_at datetime(6), created_by bigint not null, handled_at datetime(6), handled_by bigint, id bigint not null auto_increment, log_from bigint not null, log_to bigint not null, public_until datetime(6), village_id bigint not null, reason varchar(255), status varchar(255), primary key (id)) engine=InnoDB;
create table session_member (id bigint not null auto_increment, joined_at datetime(6), member_id bigint not null, session_id bigint not null, state varchar(255), primary key (id)) engine=InnoDB;
create table unit_node (shareholding integer not null, sort integer not null, created_at datetime(6), id bigint not null auto_increment, parent_id bigint, village_id bigint not null, name varchar(255), org_kind varchar(255), type varchar(255), primary key (id)) engine=InnoDB;
create table vgroup (sort integer not null, id bigint not null auto_increment, village_id bigint not null, name varchar(255), primary key (id)) engine=InnoDB;
create table vote (agenda_id bigint not null, created_at datetime(6), id bigint not null auto_increment, member_id bigint not null, option_id bigint not null, device_id varchar(255), ip varchar(255), primary key (id)) engine=InnoDB;
alter table admin_user add constraint uk_admin_username unique (username);
alter table del_ballot add constraint uk_request_member unique (request_id, member_id);
alter table device add constraint uk_device_id unique (device_id);
alter table feed_vote add constraint uk_feed_member unique (feed_id, member_id);
alter table member add constraint uk_member_phone unique (phone);
create index idx_migrate_member on migrate_code (member_id);
alter table migrate_code add constraint uk_migrate_code unique (code);
alter table session_member add constraint uk_session_member unique (session_id, member_id);
alter table vote add constraint uk_agenda_member unique (agenda_id, member_id);

-- ---------------------------------------------------------------------
-- 高频查询索引（实体未声明，手工追加；重新生成 ddl 后请一并补回）
-- ---------------------------------------------------------------------
create index idx_device_token on device (token_hash);
create index idx_device_member on device (member_id, revoked);
create index idx_chat_channel on chat_message (channel_id, id);
create index idx_attachment_batch on attachment (archive_batch_id);
create index idx_attachment_biz on attachment (biz_type, biz_id);
create index idx_mod_ban_member on mod_ban (member_id, active);
create index idx_audit_actor on audit_log (actor_id, id);
create index idx_member_unit_member on member_unit (member_id, active);
create index idx_session_channel on chat_session (channel_id);
