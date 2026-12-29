$ErrorActionPreference = 'Stop'
$baseUrl = if ($env:SNAPBUY_BASE_URL) { $env:SNAPBUY_BASE_URL } else { 'http://127.0.0.1:18746' }
$phone = if ($env:SNAPBUY_ADMIN_PHONE) { $env:SNAPBUY_ADMIN_PHONE } else { '13800000000' }
$password = if ($env:SNAPBUY_ADMIN_PASSWORD) { $env:SNAPBUY_ADMIN_PASSWORD } else { 'SnapBuy@123' }
$loginBody = @{ phone = $phone; password = $password } | ConvertTo-Json -Compress
$login = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post -ContentType 'application/json' -Body $loginBody
$response = Invoke-RestMethod -Uri "$baseUrl/api/admin/orders" -Method Post -ContentType 'application/json' `
  -Headers @{ Authorization = "Bearer $($login.data.token)" } -Body '{}'
if ($response.code -ne 0 -or -not ($response.data.items -is [array])) { throw '管理员订单接口返回格式不正确' }
$response.data.items | Format-Table id, orderType, buyerNickname, sellerNickname, productName, quantity, amount, simulatedPaid, createdAt
