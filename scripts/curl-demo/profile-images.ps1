param(
    [Parameter(Mandatory)][string]$Image,
    [Parameter(Mandatory)][string]$ProfileJson,
    [string]$BaseUrl = 'http://127.0.0.1:18097/api',
    [ValidateSet('register', 'profile', 'admin')][string]$Mode = 'profile',
    [long]$UserId
)
# Use a test profile JSON file. The request saves all three image fields.
$profile = Get-Content -Raw -Encoding UTF8 -LiteralPath $ProfileJson | ConvertFrom-Json
$endpoint = '/user/profile/update'
$headers = @()
if ($Mode -eq 'register') {
    $endpoint = '/auth/register'
} else {
    if (!$env:SNAPBUY_TEST_TOKEN) { throw 'Set SNAPBUY_TEST_TOKEN for the test user or administrator.' }
    $headers = @('-H', "Authorization: Bearer $env:SNAPBUY_TEST_TOKEN")
    if ($Mode -eq 'admin') {
        if ($UserId -le 0) { throw 'Set UserId for the test user.' }
        $endpoint = '/admin/users/update'
        $profile = @{ id = $UserId; data = $profile }
    }
}
$result = $profile | ConvertTo-Json -Depth 6 -Compress | curl.exe -fsS -X POST @headers "$BaseUrl$endpoint" -F "profile=@-;type=application/json" -F "avatarUrl=@$Image" -F "wechatCode=@$Image" -F "alipayCode=@$Image" | ConvertFrom-Json
if ($LASTEXITCODE -or $result.code -ne 0) { throw 'Saving profile failed.' }
$profileData = $result.data
if ($Mode -eq 'register') {
    $headers = @('-H', "Authorization: Bearer $($result.data.token)")
    $profileData = $result.data.user
}
foreach ($field in 'avatarUrl','wechatCode','alipayCode') {
    $path = $profileData.$field
    if ($path -notmatch '^/api/user/profile/images/[0-9]+/[0-9a-f-]+\.[a-z]+$') { throw "Invalid $field" }
    @{ id = [long]$path.Split('/')[-2]; filename = $path.Split('/')[-1] } | ConvertTo-Json -Compress | curl.exe -fsS @headers "$BaseUrl/user/profile/images" -H "Content-Type: application/json" --data-binary '@-' -o NUL
    if ($LASTEXITCODE) { throw "Reading $field failed." }
    Write-Output "$field OK"
}
