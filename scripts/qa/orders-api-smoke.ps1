$ErrorActionPreference = 'Stop'
$serverRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\server')).Path
Push-Location $serverRoot
$process = $null
$saved = @{}
try {
  $saved.SNAPBUY_DATA_KEY = $env:SNAPBUY_DATA_KEY
  $saved.SNAPBUY_JWT_SECRET = $env:SNAPBUY_JWT_SECRET
  $saved.SPRING_DATASOURCE_URL = $env:SPRING_DATASOURCE_URL
  $report = [xml](Get-Content -Raw 'target/surefire-reports/TEST-com.snapbuy.PurchaseFlowTests.xml')
  $cp = ($report.testsuite.properties.property | Where-Object name -eq 'java.class.path').value
  $libs = $cp.Split(';') | Where-Object { $_ -like '*.jar' -and $_ -notmatch 'spring-boot-test|junit|mockito|assertj|spring-test|json-path|xmlunit|hamcrest|byte-buddy-agent' }
  $runtimePath = 'target\classes;' + ($libs -join ';')
  $port = 18747
  $env:SNAPBUY_DATA_KEY = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes('0123456789abcdef0123456789abcdef'))
  $env:SNAPBUY_JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
  $env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:snapbuy_orders_smoke;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE'
  $process = Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin\java.exe') `
    -ArgumentList @('-cp', $runtimePath, 'com.snapbuy.SnapbuyApplication', '--snapbuy.sms.mode=local', '--server.address=127.0.0.1', "--server.port=$port") `
    -WorkingDirectory $serverRoot -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $env:TEMP 'snapbuy-orders-smoke.out.log') `
    -RedirectStandardError (Join-Path $env:TEMP 'snapbuy-orders-smoke.err.log')

  $base = "http://127.0.0.1:$port"
  $ready = $false
  for ($i = 0; $i -lt 60; $i++) {
    if ($process.HasExited) { throw '独立后端提前退出，请检查 snapbuy-orders-smoke.err.log' }
    try {
      $null = Invoke-RestMethod -Uri "$base/api/products" -Method Post -ContentType 'application/json' -Body '{}'
      $ready = $true
      break
    } catch { Start-Sleep -Milliseconds 500 }
  }
  if (-not $ready) { throw '独立后端启动超时' }

  $loginBody = @{ phone = '13800000000'; password = 'SnapBuy@123' } | ConvertTo-Json -Compress
  $login = Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post -ContentType 'application/json' -Body $loginBody
  if (-not $login.data.token) { throw '隔离管理员登录失败' }
  $response = Invoke-WebRequest -Uri "$base/api/user/orders" -Method Post -ContentType 'application/json' `
    -Headers @{ Authorization = "Bearer $($login.data.token)" } -Body '{}'
  $orders = $response.Content | ConvertFrom-Json
  if ($orders.code -ne 0 -or $orders.message -ne 'success' -or -not ($orders.data.items -is [array])) {
    throw '订单接口包装或数据格式不符合前端约定'
  }
  $adminResponse = Invoke-WebRequest -Uri "$base/api/admin/orders" -Method Post -ContentType 'application/json' `
    -Headers @{ Authorization = "Bearer $($login.data.token)" } -Body '{}'
  $adminOrders = $adminResponse.Content | ConvertFrom-Json
  if ($adminOrders.code -ne 0 -or $adminOrders.message -ne 'success' -or -not ($adminOrders.data.items -is [array])) {
    throw '管理员订单接口包装或数据格式不符合前端约定'
  }
  $filterBody = @{ orderId = '999999'; orderType = 1; productName = '不存在的商品'; sellerNickname = '不存在的卖家' } | ConvertTo-Json -Compress
  $filteredResponse = Invoke-WebRequest -Uri "$base/api/admin/orders" -Method Post -ContentType 'application/json' `
    -Headers @{ Authorization = "Bearer $($login.data.token)" } -Body $filterBody
  $filteredOrders = $filteredResponse.Content | ConvertFrom-Json
  if ($filteredOrders.code -ne 0 -or -not ($filteredOrders.data.items -is [array]) -or $filteredOrders.data.totalElements -ne 0) {
    throw '管理员订单筛选接口验证失败'
  }
  "订单接口通过：用户 HTTP=$([int]$response.StatusCode)，管理员 HTTP=$([int]$adminResponse.StatusCode)，筛选 HTTP=$([int]$filteredResponse.StatusCode)，隔离库订单数=$($adminOrders.data.totalElements)"
} finally {
  if ($process) { Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue }
  foreach ($name in @('SNAPBUY_DATA_KEY', 'SNAPBUY_JWT_SECRET', 'SPRING_DATASOURCE_URL')) {
    if ($null -eq $saved[$name]) { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
    else { Set-Item "Env:$name" $saved[$name] }
  }
  Pop-Location
}
