# Run only against an isolated test backend with local SMS enabled.
param([Parameter(Mandatory)][string]$BaseUrl)
$ErrorActionPreference = 'Stop'

function Post($path, $body, $token) {
    $argsList = @('--silent', '--show-error', '--fail-with-body', '-X', 'POST',
                  '-H', 'Content-Type: application/json', '--data-binary', '@-', "$BaseUrl/$path")
    if ($token) { $argsList += @('-H', "Authorization: Bearer $token") }
    $raw = ($body | ConvertTo-Json -Compress -Depth 5) | curl.exe @argsList
    if ($LASTEXITCODE -ne 0) { throw "$path failed: $raw" }
    $result = $raw | ConvertFrom-Json
    if ($result.code -ne 0) { throw "$path failed: $($result.message)" }
    return $result.data
}

function Register {
    $phone = '139' + (Get-Random -Minimum 10000000 -Maximum 99999999)
    return (Post 'auth/register' @{ phone=$phone; password='SnapBuy123'; nickname='交易测试';
        inviteCode='SNAPADMIN'; verificationCode='123456' }).token
}

$admin = (Post 'auth/login' @{ phone='13800000000'; password=$env:SNAPBUY_TEST_ADMIN_PASSWORD }).token
$a = Register
$b = Register
$p = Post 'admin/products/create' @{ name='Payment test'; price=80; quantity=2; imageUrl='sample.png';
    saleStartAt=(Get-Date).AddMinutes(-2).ToString('yyyy-MM-ddTHH:mm:ss') } $admin
$flash = @{ requestId=[guid]::NewGuid().ToString(); orderType=1; targetId=$p.id; quantity=2; expectedPrice=80 }
$first = Post 'user/payments/reserve' $flash $a
if ($first.status -ne 1 -or $first.payable -ne 160 -or $first.id -isnot [string]) { throw 'Incorrect hold' }
if ((Post 'user/payments/reserve' $flash $a).id -ne $first.id) { throw 'Duplicate hold' }
if ((Post 'products/detail' @{id=$p.id} $b).remainingQuantity -ne 0) { throw 'Stock was not held' }
if ((Post 'user/payments/pending' @{} $a).id -ne $first.id) { throw 'Missing pending order' }
if ((Post 'user/payments/cancel' @{ id=$first.id } $a).status -ne 3) { throw 'Cancellation failed' }
if ((Post 'products/detail' @{id=$p.id} $b).remainingQuantity -ne 2) { throw 'Stock was not released' }
$flash.requestId = [guid]::NewGuid().ToString()
$hold = Post 'user/payments/reserve' $flash $a
$paid = Post 'user/payments/pay' @{ id=$hold.id } $a
if ($paid.status -ne 2 -or $paid.pointsBalance -ne 1600) { throw 'Flash sale failed' }
$item = (Post 'user/warehouse' @{} $a).items[0]
$listing = Post 'user/inventory/list' @{ id=$item.id; data=@{ price=100; rewardType=1; quantity=2 } } $a
$quote = Post 'market/detail' @{ id=$listing.id } $b
$market = @{ requestId=[guid]::NewGuid().ToString(); orderType=2; targetId=$listing.id;
    quantity=2; expectedPrice=$quote.listingPrice; expectedUpdatedAt=$quote.updatedAt }
$hold = Post 'user/payments/reserve' $market $b
if ($hold.status -ne 1 -or $hold.payable -ne 200) { throw 'Marketplace hold failed' }
$paid = Post 'user/payments/pay' @{id=$hold.id} $b
$check = Post 'user/payments/status' @{requestId=$market.requestId} $b
if ($check.orderId -ne $paid.orderId) { throw 'Wrong linked order' }
$retry = Post 'user/payments/pay' @{id=$hold.id} $b
$orders = @((Post 'user/orders' @{} $b).items)
if ($paid.status -ne 2 -or $retry.status -ne 2 -or $orders.Count -ne 1 -or $orders[0].id -ne $paid.orderId -or $paid.orderId -eq $hold.id) {
    throw 'Marketplace settlement was not idempotent'
}
if ((Post 'user/warehouse' @{} $b).items[0].quantity -ne 2) { throw 'Missing delivery' }
'PASS: reserve, duplicate, pending, cancellation, flash payment, marketplace payment, retry and delivery'
