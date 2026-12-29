#!/usr/bin/env bash
set -eu
: "${TOKEN:?请先设置管理员访问令牌}"
base="${BASE_URL:-http://127.0.0.1:8080}/api/admin/system"
post() {
  curl -fsS -X POST -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
    --data-binary "$2" "$base/$1"
}
post roles/list '{}'
post menus/tree '{}'
for path in login-logs logs/api logs/business logs/error; do
  post "$path/page" '{"page":1,"size":10}'
done
# 仅显式传入接口和 JSON 文件时执行写操作。删除示例（请使用测试数据的实际 ID 和版本）：
# bash system.sh roles/remove role.json  {"ids":["101"],"versions":{"101":1}}
# bash system.sh menus/remove menus.json {"ids":["201","202"],"versions":{"201":1,"202":3}}
case "${1:-}" in
  roles/save|roles/remove|roles/grants|roles/grant|menus/save|menus/remove|users/roles|users/grant|sessions/revoke|logs/api/detail|logs/business/detail|logs/error/detail)
    post "$1" "@${2:?需提供 JSON 文件路径}" ;;
esac
