function Decode-Text($value) {
  if ($null -eq $value) { return $null }
  $s = [string]$value
  $bytes = [System.Text.Encoding]::GetEncoding(28591).GetBytes($s)
  return [System.Text.Encoding]::UTF8.GetString($bytes)
}

$ErrorActionPreference = 'Stop'
$adminLogin = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/auth/login' -ContentType 'application/json' -Body (@{ username='admin'; password='123456' } | ConvertTo-Json)
$adminHeaders = @{ Authorization = 'Bearer ' + $adminLogin.token }

$suffix = Get-Date -Format 'HHmmss'
$userName = 'agent_test_' + $suffix
$phone = '139' + (Get-Random -Minimum 10000000 -Maximum 99999999)
$userRegister = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/auth/register' -ContentType 'application/json' -Body (@{ username=$userName; password='123456'; email=($userName + '@campus.local'); phone=$phone } | ConvertTo-Json)
$userHeaders = @{ Authorization = 'Bearer ' + $userRegister.token }

$conversation = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/support/conversations' -Headers $userHeaders -ContentType 'application/json' -Body (@{ message='我的订单已经支付，但页面状态还没更新，想让客服帮我确认一下。'; aiAssistantEnabled=$true } | ConvertTo-Json)
$conversationId = $conversation.conversation.conversationId

$pendingProducts = Invoke-RestMethod -Method Get -Uri 'http://127.0.0.1:18081/api/products/pending' -Headers $adminHeaders
if ($pendingProducts -isnot [System.Array]) { $pendingProducts = @($pendingProducts) }
if ($pendingProducts.Count -eq 0) { throw 'No pending products available for audit-assistant/product test' }
$productId = $pendingProducts[0].productId

$pendingReports = Invoke-RestMethod -Method Get -Uri 'http://127.0.0.1:18081/api/admin/reports?status=%E5%BE%85%E5%A4%84%E7%90%86' -Headers $adminHeaders
if ($pendingReports -isnot [System.Array]) { $pendingReports = @($pendingReports) }
if ($pendingReports.Count -eq 0) {
  $allProducts = Invoke-RestMethod -Method Get -Uri 'http://127.0.0.1:18081/api/products?sortBy=createTime&sortDir=desc' -Headers $userHeaders
  if ($allProducts -isnot [System.Array]) { $allProducts = @($allProducts) }
  $targetProduct = $allProducts | Where-Object { $_.sellerName -ne $userRegister.user.username } | Select-Object -First 1
  if ($null -eq $targetProduct) { throw 'No suitable product available to create a report' }
  $newReport = Invoke-RestMethod -Method Post -Uri ("http://127.0.0.1:18081/api/products/{0}/reports" -f $targetProduct.productId) -Headers $userHeaders -ContentType 'application/json' -Body (@{ reason='商品描述信息不够完整，想请管理员复核。' } | ConvertTo-Json)
  $reportId = $newReport.reportId
} else {
  $reportId = $pendingReports[0].reportId
}

$results = @()

$publish = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/publish-assistant/draft' -Headers $userHeaders -ContentType 'application/json' -Body (@{ productName='高数教材'; description='九成新，带少量笔记'; price=28.5; categoryId=33; listingType='SALE'; singleItem=$true; hasImage=$false } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='publish-assistant'; ok=([string]::IsNullOrWhiteSpace($publish.model) -eq $false); model=$publish.model; note=(Decode-Text $publish.suggestedTitle) }

$support = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/support-assistant/reply' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ conversationId=$conversationId; replyGoal='先让用户补充订单号和支付截图，再说明会继续核对'; } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='support-assistant'; ok=([string]::IsNullOrWhiteSpace($support.model) -eq $false); model=$support.model; note=(Decode-Text $support.issueSummary) }

$productAudit = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/audit-assistant/product' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ productId=$productId; decisionGoal='请给出审核建议并说明原因'; } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='audit-assistant-product'; ok=([string]::IsNullOrWhiteSpace($productAudit.model) -eq $false); model=$productAudit.model; note=$productAudit.recommendedAction }

$reportAudit = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/audit-assistant/report' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ reportId=$reportId; decisionGoal='请给出处理建议并说明依据'; } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='audit-assistant-report'; ok=([string]::IsNullOrWhiteSpace($reportAudit.model) -eq $false); model=$reportAudit.model; note=$reportAudit.recommendedAction }

$productInsight = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/product-insight-assistant/summary' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ focusQuestion='请总结当前商品冷热分布，并指出需要管理员跟进的库存信号' } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='product-insight-assistant'; ok=([string]::IsNullOrWhiteSpace($productInsight.model) -eq $false); model=$productInsight.model; note=(Decode-Text $productInsight.confidence) }

$sellerInsight = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/seller-insight-assistant/summary' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ focusQuestion='请总结哪些卖家更稳定，哪些需要重点复核'; role='USER' } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='seller-insight-assistant'; ok=([string]::IsNullOrWhiteSpace($sellerInsight.model) -eq $false); model=$sellerInsight.model; note=(Decode-Text $sellerInsight.confidence) }

$oracleInsight = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:18081/api/ai/oracle-insight-assistant/query' -Headers $adminHeaders -ContentType 'application/json' -Body (@{ question='请总结当前 Oracle 业务快照里最值得管理员关注的商品、卖家和风险信号'; scope='ALL' } | ConvertTo-Json)
$results += [pscustomobject]@{ endpoint='oracle-insight-assistant'; ok=([string]::IsNullOrWhiteSpace($oracleInsight.model) -eq $false); model=$oracleInsight.model; note=(Decode-Text $oracleInsight.confidence) }

$summary = [pscustomobject]@{
  adminUser = $adminLogin.user.username
  tempUser = $userRegister.user.username
  supportConversationId = $conversationId
  productId = $productId
  reportId = $reportId
  results = $results
}
$summary | ConvertTo-Json -Depth 6
