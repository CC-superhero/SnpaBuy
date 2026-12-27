param([string]$BaseUrl = 'http://127.0.0.1:8080/api')
$ErrorActionPreference = 'Stop'

$phone = if ($env:SNAPBUY_ADMIN_PHONE) { $env:SNAPBUY_ADMIN_PHONE } else { '13800000000' }
$password = if ($env:SNAPBUY_ADMIN_PASSWORD) { $env:SNAPBUY_ADMIN_PASSWORD } else { 'SnapBuy@123' }
$loginBody = @{ phone = $phone; password = $password } | ConvertTo-Json -Compress
$login = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method Post -ContentType 'application/json' -Body $loginBody
if ($login.code -ne 0 -or -not $login.data.token) { throw '管理员登录失败' }

$headers = @{ Authorization = "Bearer $($login.data.token)" }
$result = Invoke-RestMethod -Uri "$BaseUrl/admin/dashboard/charts" -Method Post -Headers $headers `
  -ContentType 'application/json' -Body '{}'
if ($result.code -ne 0) { throw '图表接口返回错误' }
if ($result.data.lastSevenDays.Count -ne 7) { throw "近七天数据应返回 7 天，实际为 $($result.data.lastSevenDays.Count) 天" }
if ($null -eq $result.data.spendingRanking -or $null -eq $result.data.userComposition) { throw '图表接口缺少排行榜或用户构成数据' }

$result.data | ConvertTo-Json -Depth 8
