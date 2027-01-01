#!/bin/sh
# 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
set -eu
export COMPOSE_PROJECT_NAME="${QA_PROJECT:-staffdesk20qa}"
export COMPOSE_ENV_FILES=.env.qa
file=$(node scripts/database.js backup)
export COMPOSE_PROJECT_NAME=staffdesk20restore
export COMPOSE_ENV_FILES=.env.restore
docker compose up -d --wait mysql
node scripts/database.js restore-new "$file"
mkdir -p review/v3
if node scripts/database.js restore-new "$file" >review/v3/deny.log 2>&1; then
  echo '异常：非空库允许恢复'
  exit 1
fi
grep -q '仅可恢复到全新数据库' review/v3/deny.log
echo '二次恢复被拒绝'
docker compose up -d --build --wait --wait-timeout 180
node test/restore.js
