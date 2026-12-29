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

$login = Post 'auth/login' @{ phone='13800000000'; password=$env:SNAPBUY_TEST_ADMIN_PASSWORD }
$context = Post 'auth/context' @{} $login.token
if ($context.user.id -isnot [string] -or !$context.access.home) { throw 'Bad context' }
$next = Post 'auth/refresh' @{refreshToken=$login.refreshToken}
if ($next.token -eq $login.token -or $next.refreshToken -eq $login.refreshToken) { throw 'Bad rotation' }
$member = Register
$account = Post 'auth/context' @{} $member
$count = Post 'admin/system/sessions/revoke' @{ userId=$account.user.id; reason='Smoke test' } $next.token
if ($count -ne 1) { throw 'Revoke failed' }
$null = Post 'auth/logout' @{} $next.token
'PASS: login, context, refresh, revoke, logout'
