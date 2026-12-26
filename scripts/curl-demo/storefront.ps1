param([string]$BaseUrl = 'http://127.0.0.1:5173/api')
$result = @{ page = 1; minPrice = 0; saleStartFrom = '2000-01-01T00:00' } | ConvertTo-Json -Compress | curl.exe -fsS "$BaseUrl/products/storefront" -H "Content-Type: application/json" --data-binary '@-' | ConvertFrom-Json
if ($LASTEXITCODE -or $result.code -ne 0 -or $result.data.size -ne 6 -or $result.data.items.Count -gt 6) { throw '商品分页异常' }
if ($result.data.featured | Where-Object { $_.saleStatus -ne 'ON_SALE' -or $_.remainingQuantity -lt 1 }) { throw '轮播商品状态异常' }
$result.data | Select-Object page, size, totalElements, totalPages

$live = @{ status = 'ON_SALE' } | ConvertTo-Json -Compress | curl.exe -fsS "$BaseUrl/products/storefront" -H "Content-Type: application/json" --data-binary '@-' | ConvertFrom-Json
if ($LASTEXITCODE -or $live.code -ne 0 -or ($live.data.items | Where-Object { $_.saleStatus -ne 'ON_SALE' })) { throw 'Invalid sale filter' }
if ($env:SNAPBUY_TEST_TOKEN) {
  $market = @{ status = 'LISTED'; page = 1 } | ConvertTo-Json -Compress | curl.exe -fsS "$BaseUrl/market/page" -H "Authorization: Bearer $env:SNAPBUY_TEST_TOKEN" -H "Content-Type: application/json" --data-binary '@-' | ConvertFrom-Json
  if ($LASTEXITCODE -or $market.code -ne 0 -or $market.data.size -ne 6 -or ($market.data.items | Where-Object { $_.status -ne 'LISTED' -or $_.quantity -lt 1 })) { throw 'Invalid marketplace page' }
  $market.data | Select-Object page, size, totalElements, totalPages
}
