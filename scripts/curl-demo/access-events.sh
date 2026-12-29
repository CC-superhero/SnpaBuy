#!/usr/bin/env bash
set -eu
: "${TOKEN:?请设置当前标签页的访问令牌}"
# 连接后从另一个会话修改此账号的角色，观察 ready、changed 和心跳 ping。
curl -fsSN -X POST -H 'Accept: text/event-stream' -H 'Content-Type: application/json' \
  --config - --data '{}' "${BASE_URL:-http://127.0.0.1:8080}/api/auth/access-events" <<EOF
header = "Authorization: Bearer $TOKEN"
EOF
