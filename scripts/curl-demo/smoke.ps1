param([string]$BaseUrl = 'http://localhost:8080/api')
$ErrorActionPreference = 'Stop'

function Post-Json($uri, $body, $headers = @{}) {
  Invoke-RestMethod -Method Post -Uri $uri -Headers $headers -ContentType 'application/json' -Body ($body | ConvertTo-Json -Depth 6)
}

$imagePath = Join-Path ([IO.Path]::GetTempPath()) ("snapbuy-smoke-$([guid]::NewGuid()).png")
[IO.File]::WriteAllBytes($imagePath, [Convert]::FromBase64String('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO6ShxQAAAAASUVORK5CYII='))
try {
$adminLogin = Post-Json "$baseUrl/auth/login" @{ phone = '13800000000'; password = $(if ($env:SNAPBUY_TEST_ADMIN_PASSWORD) { $env:SNAPBUY_TEST_ADMIN_PASSWORD } else { 'SnapBuy@123' }) }
$adminHeaders = @{ Authorization = "Bearer $($adminLogin.data.token)" }
$admin = $adminLogin.data.user
$adminImage = curl.exe --fail-with-body --silent --show-error -X POST "$baseUrl/admin/products/image" -H "Authorization: Bearer $($adminLogin.data.token)" -F "file=@$imagePath;type=image/png" | ConvertFrom-Json
if ($LASTEXITCODE -ne 0 -or $adminImage.code -ne 0) { throw 'Admin image upload failed.' }
$starts = (Get-Date).AddMinutes(-2).ToString('yyyy-MM-ddTHH:mm:ss')
$newProduct = Post-Json "$baseUrl/admin/products/create" @{ name = 'Smoke Test Limited Item'; imageUrl = $adminImage.data.url; description = 'Created by local API smoke flow'; price = 1500; quantity = 3; saleStartAt = $starts; online = $true } $adminHeaders
$productId = $newProduct.data.id

$phoneA = '139' + (Get-Random -Minimum 10000000 -Maximum 99999999)
$bodyA = '{"phone":"' + $phoneA + '","verificationCode":"123456","password":"SnapBuy123","nickname":"\u793a\u4f8b\u7528\u6237\u7532","inviteCode":"SNAPADMIN","bankCard":"TEST-CARD-001","idCard":"TEST-ID-001"}'
$memberA = Invoke-RestMethod -Method Post -Uri "$baseUrl/auth/register" -ContentType 'application/json' -Body $bodyA
$headersA = @{ Authorization = "Bearer $($memberA.data.token)" }
$profileA = Post-Json "$baseUrl/user/profile" @{} $headersA
if ($profileA.data.bankCard -ne 'TEST-CARD-001' -or $profileA.data.idCard -ne 'TEST-ID-001') { throw 'Sensitive profile fields did not round-trip through the API.' }
$coupon = Post-Json "$baseUrl/admin/users/coupons" @{ id = $memberA.data.user.id; data = @{ amount = 20 } } $adminHeaders
Post-Json "$baseUrl/admin/users/points" @{ id = $memberA.data.user.id; data = @{ amount = 5000; memo = 'Smoke flow seed points' } } $adminHeaders | Out-Null
$purchase = Post-Json "$baseUrl/user/products/purchase" @{ id = $productId; data = @{ requestId = [guid]::NewGuid().ToString(); pointsToUse = 10; couponId = $coupon.data.id } } $headersA
if ([decimal]$purchase.data.simulatedPayable -ne [decimal]1479) { throw "Unexpected simulated amount: $($purchase.data.simulatedPayable)" }
$purchasedInventory = (Post-Json "$baseUrl/user/warehouse" @{} $headersA).data | Where-Object { $_.productId -eq $productId } | Select-Object -First 1
if (-not $purchasedInventory) { throw 'Flash purchase did not create an inventory item.' }
Post-Json "$baseUrl/admin/inventory/list" @{ id = $purchasedInventory.id } $adminHeaders | Out-Null
$marketItem = (Post-Json "$baseUrl/market" @{} $adminHeaders).data | Where-Object { $_.id -eq $purchasedInventory.id } | Select-Object -First 1
if (-not $marketItem) { throw 'Listing did not appear in the marketplace.' }

$phoneB = '139' + (Get-Random -Minimum 10000000 -Maximum 99999999)
$bodyB = '{"phone":"' + $phoneB + '","verificationCode":"123456","password":"SnapBuy123","nickname":"\u793a\u4f8b\u7528\u6237\u4e59","inviteCode":"' + $memberA.data.user.inviteCode + '"}'
$memberB = Invoke-RestMethod -Method Post -Uri "$baseUrl/auth/register" -ContentType 'application/json' -Body $bodyB
$headersB = @{ Authorization = "Bearer $($memberB.data.token)" }
if ($memberB.data.user.inviterId -ne $memberA.data.user.id) { throw 'Invite relationship was not recorded.' }
Post-Json "$baseUrl/market/buy" @{ id = $marketItem.id; data = @{ expectedUpdatedAt = $marketItem.updatedAt; quantity = 1 } } $headersB | Out-Null
$buyerInventory = (Post-Json "$baseUrl/user/warehouse" @{} $headersB).data | Where-Object { $_.productId -eq $productId } | Select-Object -First 1
if (-not $buyerInventory) { throw 'Marketplace purchase did not transfer inventory.' }

Post-Json "$baseUrl/admin/inventory/quantity" @{ id = $buyerInventory.id; data = @{ quantity = 2; reason = 'Smoke flow partial transfer' } } $adminHeaders | Out-Null
Post-Json "$baseUrl/admin/inventory/transfer" @{ id = $buyerInventory.id; data = @{ targetUserId = $memberA.data.user.id; quantity = 1; reason = 'Smoke flow transfer' } } $adminHeaders | Out-Null
$movedItem = (Post-Json "$baseUrl/admin/users/inventory" @{ id = $memberA.data.user.id } $adminHeaders).data | Where-Object { $_.productId -eq $productId -and $_.status -eq 'OWNED' } | Select-Object -First 1
Post-Json "$baseUrl/admin/inventory/list" @{ id = $movedItem.id } $adminHeaders | Out-Null
Post-Json "$baseUrl/admin/inventory/unlist" @{ id = $movedItem.id } $adminHeaders | Out-Null
Post-Json "$baseUrl/admin/inventory/delete" @{ id = $movedItem.id } $adminHeaders | Out-Null

$settings = (Post-Json "$baseUrl/admin/settings" @{} $adminHeaders).data
Post-Json "$baseUrl/admin/settings/update" $settings $adminHeaders | Out-Null
Post-Json "$baseUrl/admin/products/online" @{ id = $productId; data = $false } $adminHeaders | Out-Null
Post-Json "$baseUrl/admin/products/online" @{ id = $productId; data = $true } $adminHeaders | Out-Null
$adminUsers = Post-Json "$baseUrl/admin/users" @{ phone = $phoneA } $adminHeaders
$invited = Post-Json "$baseUrl/admin/users" @{ inviterId = $memberA.data.user.id } $adminHeaders
$messagesA = Post-Json "$baseUrl/user/messages" @{} $headersA
$messagesB = Post-Json "$baseUrl/user/messages" @{} $headersB
$dashboard = Post-Json "$baseUrl/admin/dashboard" @{} $adminHeaders
$operations = Post-Json "$baseUrl/admin/operations" @{} $adminHeaders

[pscustomobject]@{
  AdminLogin = $admin.nickname
  CreatedProductId = $productId
  RegisteredUsers = @($memberA.data.user.id, $memberB.data.user.id)
  InviteRelation = ($memberB.data.user.inviterId -eq $memberA.data.user.id)
  SimulatedPayable = $purchase.data.simulatedPayable
  FlashPurchaseRewardPoints = $purchase.data.pointsBalance
  TransferredInventoryNoticeCount = $messagesA.data.Count + $messagesB.data.Count
  AdminSearchResults = $adminUsers.data.Count
  InvitedMembers = $invited.data.Count
  DashboardUsers = $dashboard.data.users
  OperationLogCount = $operations.data.Count
} | ConvertTo-Json -Depth 5
} finally {
  Remove-Item -LiteralPath $imagePath -ErrorAction SilentlyContinue
}
