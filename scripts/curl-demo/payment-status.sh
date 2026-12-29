#!/usr/bin/env sh
set -eu
: "${TOKEN:?需要登录令牌}" "${PAYMENT_ID:?需要本人支付号}"
curl -fsS -X POST "${BASE_URL:-http://localhost:8080}/api/user/payments/status" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data "{\"id\":\"$PAYMENT_ID\"}"
