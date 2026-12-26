#!/bin/sh
# 每天 03:00 备份数据库 + 附件目录，保留最近 7 份
#
# 修复点（2026-12-27）：
#  - 原来只备份 MySQL，附件目录完全没备（附件才是占空间的大头）
#  - 原来 mysqldump 失败时仍会留下 0 字节文件，看起来"有备份"，恢复时才发现是空的
#    现在先写 .tmp，校验非空后再改名；失败会打印错误并保留 .tmp 供排查
set -u

BACKUP_DIR=/backup
STORAGE_DIR=/data/storage
KEEP=7

while true; do
  NOW=$(date +%Y%m%d_%H%M)
  SQL_TMP="$BACKUP_DIR/.village_$NOW.sql.tmp"
  SQL="$BACKUP_DIR/village_$NOW.sql"

  if mysqldump -h mysql -u village village --single-transaction --routines > "$SQL_TMP" 2>"$BACKUP_DIR/.dump.err"; then
    if [ -s "$SQL_TMP" ]; then
      mv "$SQL_TMP" "$SQL"
      echo "[$(date)] db backup ok $NOW ($(wc -c < "$SQL") bytes)"
    else
      echo "[$(date)] db backup EMPTY, keep $SQL_TMP for inspection" >&2
    fi
  else
    echo "[$(date)] db backup FAILED: $(cat "$BACKUP_DIR/.dump.err")" >&2
  fi

  # 附件目录打包（存在才备；打包失败不留半截文件）
  if [ -d "$STORAGE_DIR" ]; then
    TAR_TMP="$BACKUP_DIR/.storage_$NOW.tar.gz.tmp"
    if tar -czf "$TAR_TMP" -C "$STORAGE_DIR" . 2>/dev/null && [ -s "$TAR_TMP" ]; then
      mv "$TAR_TMP" "$BACKUP_DIR/storage_$NOW.tar.gz"
      echo "[$(date)] storage backup ok $NOW"
    else
      echo "[$(date)] storage backup FAILED" >&2
      rm -f "$TAR_TMP"
    fi
  fi

  # 只保留最近 7 份（序号按文件名时间戳排序，.tmp 与日志不参与）
  ls -1t "$BACKUP_DIR"/village_*.sql 2>/dev/null | tail -n +$((KEEP + 1)) | xargs -r rm -f
  ls -1t "$BACKUP_DIR"/storage_*.tar.gz 2>/dev/null | tail -n +$((KEEP + 1)) | xargs -r rm -f
  rm -f "$BACKUP_DIR"/.dump.err

  sleep 86400
done
