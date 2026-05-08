$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$script:BaseUrl = 'http://127.0.0.1:18081'
$script:Results = New-Object System.Collections.Generic.List[object]
$script:SeedUsernamesById = @{
    96  = 'admin'
    98  = '\u5f20\u540c\u5b66'
    99  = '\u674e\u540c\u5b66'
    100 = '\u738b\u540c\u5b66'
    101 = '\u9648\u540c\u5b66'
    102 = '\u8d75\u540c\u5b66'
    103 = '\u5468\u540c\u5b66'
    104 = '\u5434\u540c\u5b66'
    105 = '\u90d1\u540c\u5b66'
    106 = '\u5b59\u540c\u5b66'
    107 = '\u5218\u540c\u5b66'
    108 = '\u9ec4\u540c\u5b66'
    109 = '\u9a6c\u540c\u5b66'
    110 = '\u4f55\u540c\u5b66'
    111 = '\u6797\u540c\u5b66'
    112 = '\u8bb8\u540c\u5b66'
    113 = '\u9093\u540c\u5b66'
    114 = '\u51af\u540c\u5b66'
    115 = '\u8c22\u540c\u5b66'
}

function Write-Step {
    param([string]$Message)
    Write-Host ""
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Add-Result {
    param(
        [string]$Name,
        [string]$Status,
        [string]$Detail
    )

    $script:Results.Add([pscustomobject]@{
            Name   = $Name
            Status = $Status
            Detail = $Detail
        })
}

function Assert-True {
    param(
        [bool]$Condition,
        [string]$Message
    )

    if (-not $Condition) {
        throw $Message
    }
}

function To-Array {
    param($Value)

    if ($null -eq $Value) {
        return @()
    }
    if ($Value -is [System.Array]) {
        return $Value
    }
    return @($Value)
}

function Read-ErrorBody {
    param($Exception)

    if ($null -eq $Exception -or $null -eq $Exception.Response) {
        return ''
    }

    try {
        $stream = $Exception.Response.GetResponseStream()
        if ($null -eq $stream) {
            return ''
        }
        $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
        return $reader.ReadToEnd()
    } catch {
        return ''
    }
}

function Invoke-Api {
    param(
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Path,
        [string]$Token,
        [AllowNull()][string]$JsonBody = $null,
        [int]$TimeoutSec = 120
    )

    $params = @{
        Method      = $Method
        Uri         = "$($script:BaseUrl)$Path"
        TimeoutSec  = $TimeoutSec
        ErrorAction = 'Stop'
    }

    if ($Token) {
        $params.Headers = @{ Authorization = "Bearer $Token" }
    }

    if ($PSBoundParameters.ContainsKey('JsonBody') -and $null -ne $JsonBody) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes($JsonBody)
    }

    try {
        return Invoke-RestMethod @params
    } catch {
        $errorBody = Read-ErrorBody $_.Exception
        throw "API $Method $Path failed: $($_.Exception.Message)`n$errorBody"
    }
}

function Invoke-Download {
    param(
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][string]$Token
    )

    try {
        return Invoke-WebRequest -UseBasicParsing -Method Get -Uri "$($script:BaseUrl)$Path" -Headers @{ Authorization = "Bearer $Token" } -TimeoutSec 120 -ErrorAction Stop
    } catch {
        $errorBody = Read-ErrorBody $_.Exception
        throw "DOWNLOAD GET $Path failed: $($_.Exception.Message)`n$errorBody"
    }
}

function Login-User {
    param(
        [Parameter(Mandatory = $true)][string]$EscapedUsername,
        [string]$Password = '123456'
    )

    $body = "{""username"":""$EscapedUsername"",""password"":""$Password""}"
    return Invoke-Api -Method Post -Path '/api/auth/login' -JsonBody $body
}

function Login-UserRaw {
    param(
        [Parameter(Mandatory = $true)][string]$Username,
        [string]$Password = '123456'
    )

    $body = @{
        username = $Username
        password = $Password
    } | ConvertTo-Json -Compress
    return Invoke-Api -Method Post -Path '/api/auth/login' -JsonBody $body
}

function Get-SeedUsernameByUserId {
    param([long]$UserId)

    $normalizedUserId = [int]$UserId
    if ($script:SeedUsernamesById.ContainsKey($normalizedUserId)) {
        return $script:SeedUsernamesById[$normalizedUserId]
    }
    return $null
}

try {
    Write-Step 'Login as admin, buyer, seller'
    $adminLogin = Login-User 'admin'
    $buyerLogin = Login-User '\u5218\u540c\u5b66'

    Assert-True ($null -ne $adminLogin.token) 'Admin login did not return a token.'
    Assert-True ($null -ne $buyerLogin.token) 'Buyer login did not return a token.'

    Write-Step 'Smoke public endpoints'
    $products = To-Array (Invoke-Api -Method Get -Path '/api/products')
    $categories = To-Array (Invoke-Api -Method Get -Path '/api/categories')
    $notices = To-Array (Invoke-Api -Method Get -Path '/api/notices')

    Assert-True ($products.Count -gt 0) 'Public products list is empty.'
    Assert-True ($categories.Count -gt 0) 'Category list is empty.'
    Add-Result 'Public browse' 'PASS' "products=$($products.Count), categories=$($categories.Count), notices=$($notices.Count)"

    $saleProduct = $products | Where-Object {
        $_.listingType -eq 'SALE' -and $_.sellerId -ne $buyerLogin.user.userId -and $_.availableQuantity -ge 1
    } | Select-Object -First 1
    Assert-True ($null -ne $saleProduct) 'No available SALE listing was found for the seller smoke account.'

    $productDetail = Invoke-Api -Method Get -Path "/api/products/$($saleProduct.productId)" -Token $buyerLogin.token
    Assert-True ($productDetail.productId -eq $saleProduct.productId) 'Product detail returned an unexpected product.'
    $sellerUsername = Get-SeedUsernameByUserId $productDetail.seller.userId
    Assert-True ([string]::IsNullOrWhiteSpace($sellerUsername) -eq $false) "No scripted seller username mapping was found for userId=$($productDetail.seller.userId)."
    $sellerLogin = Login-User $sellerUsername
    Assert-True ($null -ne $sellerLogin.token) 'Seller login did not return a token.'
    Add-Result 'Auth login' 'PASS' "admin=$($adminLogin.user.userId), buyer=$($buyerLogin.user.userId), seller=$($sellerLogin.user.userId)"
    Add-Result 'Product detail' 'PASS' "productId=$($saleProduct.productId), available=$($saleProduct.availableQuantity)"

    Write-Step 'Run publish assistant with DeepSeek'
    $publishBody = '{"productName":"\u5bbf\u820d USB \u5c0f\u53f0\u706f","description":"\u4e09\u6863\u4eae\u5ea6\uff0c\u9002\u5408\u5bbf\u820d\u665a\u95f4\u5b66\u4e60\uff0c\u9644 USB \u4f9b\u7535\u7ebf","price":39.9,"categoryId":35,"listingType":"SALE","singleItem":true,"totalQuantity":1,"hasImage":false}'
    $publishDraft = Invoke-Api -Method Post -Path '/api/ai/publish-assistant/draft' -Token $buyerLogin.token -JsonBody $publishBody
    Assert-True ($publishDraft.model -eq 'deepseek-chat') 'Publish assistant did not use deepseek-chat.'
    Assert-True ([string]::IsNullOrWhiteSpace($publishDraft.suggestedTitle) -eq $false) 'Publish assistant returned an empty title.'
    Add-Result 'AI publish assistant' 'PASS' "model=$($publishDraft.model), needsHumanReview=$($publishDraft.needsHumanReview)"

    Write-Step 'Exercise chat contact, message, and negotiation flow'
    $chatConversation = Invoke-Api -Method Post -Path "/api/chat/product/$($saleProduct.productId)/contact" -Token $buyerLogin.token -JsonBody '{"message":"\u4f60\u597d\uff0c\u6211\u60f3\u5148\u770b\u4e00\u4e0b\u5b9e\u9645\u4f7f\u7528\u60c5\u51b5\u3002"}'
    $conversationId = $chatConversation.conversation.conversationId
    Assert-True ($null -ne $conversationId) 'Chat contact did not return a conversation ID.'

    $chatConversation = Invoke-Api -Method Post -Path "/api/chat/conversations/$conversationId/messages" -Token $buyerLogin.token -JsonBody '{"message":"\u4eca\u5929\u665a\u4e0a\u80fd\u5728\u5bbf\u820d\u697c\u4e0b\u9762\u4ea4\u6613\u5417\uff1f"}'
    $chatConversation = Invoke-Api -Method Post -Path "/api/chat/conversations/$conversationId/offers" -Token $buyerLogin.token -JsonBody ("{""price"":35.0,""quantity"":1,""note"":""\u6211\u60f3\u5f53\u9762\u6d4b\u4e00\u4e0b\u98ce\u529b\u518d\u53d6\uff0c\u53ef\u4ee5\u7684\u8bdd\u6211\u4eca\u5929\u5c31\u6765\u62ff"",""productId"":$($saleProduct.productId)}")

    $offerMessage = To-Array($chatConversation.messages) | Where-Object {
        $null -ne $_.negotiation -and $_.senderId -eq $buyerLogin.user.userId
    } | Sort-Object messageId -Descending | Select-Object -First 1
    Assert-True ($null -ne $offerMessage) 'Offer message was not created.'

    $acceptedConversation = Invoke-Api -Method Put -Path "/api/chat/messages/$($offerMessage.messageId)/offer/accept" -Token $sellerLogin.token
    $acceptedOffer = To-Array($acceptedConversation.messages) | Where-Object { $_.messageId -eq $offerMessage.messageId } | Select-Object -First 1
    $orderId = $acceptedOffer.negotiation.orderId
    Assert-True ($null -ne $orderId) 'Accepting an offer did not create an order.'
    Add-Result 'Chat negotiation' 'PASS' "conversationId=$conversationId, offerMessageId=$($offerMessage.messageId), orderId=$orderId"

    Write-Step 'Exercise order lifecycle'
    $paidOrder = Invoke-Api -Method Put -Path "/api/orders/$orderId/pay" -Token $buyerLogin.token
    Assert-True ($paidOrder.orderId -eq $orderId) 'Order pay returned an unexpected order.'

    $sellerOrders = To-Array (Invoke-Api -Method Get -Path '/api/orders/sales' -Token $sellerLogin.token)
    Assert-True (@($sellerOrders | Where-Object { $_.orderId -eq $orderId }).Count -eq 1) 'Seller order list does not include the negotiated order.'

    $deliveredOrder = Invoke-Api -Method Put -Path "/api/orders/$orderId/seller-delivered" -Token $sellerLogin.token
    Assert-True ($deliveredOrder.sellerMarkedDelivered -eq $true) 'Seller delivery flag was not set.'

    $completedOrder = Invoke-Api -Method Put -Path "/api/orders/$orderId/complete" -Token $buyerLogin.token
    Assert-True ($completedOrder.orderId -eq $orderId) 'Order completion returned an unexpected order.'

    $buyerOrders = To-Array (Invoke-Api -Method Get -Path '/api/orders/my' -Token $buyerLogin.token)
    Assert-True (@($buyerOrders | Where-Object { $_.orderId -eq $orderId }).Count -eq 1) 'Buyer order list does not include the completed order.'
    Add-Result 'Order lifecycle' 'PASS' "orderId=$orderId"

    Write-Step 'Create and verify a review'
    $reviewsBefore = To-Array (Invoke-Api -Method Get -Path "/api/products/$($saleProduct.productId)/reviews")
    $existingBuyerReview = $reviewsBefore | Where-Object { $_.userId -eq $buyerLogin.user.userId } | Select-Object -First 1
    if ($null -ne $existingBuyerReview) {
        Add-Result 'Review create' 'PASS' "productId=$($saleProduct.productId), existingReviewId=$($existingBuyerReview.reviewId)"
    } else {
        $reviewBody = '{"rating":5,"descriptionMatchScore":5,"communicationScore":5,"punctualityScore":5,"comment":"\u5f53\u9762\u4ea4\u6613\u4f53\u9a8c\u4e0d\u9519\uff0c\u4e1c\u897f\u72b6\u6001\u548c\u63cf\u8ff0\u57fa\u672c\u4e00\u81f4\u3002"}'
        $review = Invoke-Api -Method Post -Path "/api/products/$($saleProduct.productId)/reviews" -Token $buyerLogin.token -JsonBody $reviewBody
        $reviewsAfter = To-Array (Invoke-Api -Method Get -Path "/api/products/$($saleProduct.productId)/reviews")
        $buyerReviewAfterCreate = $reviewsAfter | Where-Object { $_.userId -eq $buyerLogin.user.userId } | Select-Object -First 1

        Assert-True ($null -ne $review.reviewId) 'Review creation did not return a review ID.'
        Assert-True ($null -ne $buyerReviewAfterCreate) 'Review list does not contain the buyer review after creation.'
        Add-Result 'Review create' 'PASS' "productId=$($saleProduct.productId), reviewId=$($review.reviewId)"
    }

    Write-Step 'Create and process a report'
    $adminReports = To-Array (Invoke-Api -Method Get -Path '/api/admin/reports' -Token $adminLogin.token)
    $buyerReportedProductIds = @($adminReports | Where-Object { $_.reporterId -eq $buyerLogin.user.userId } | Select-Object -ExpandProperty productId)
    $reportProduct = $products | Where-Object {
        $_.sellerId -ne $buyerLogin.user.userId -and $_.productId -ne $saleProduct.productId -and ($buyerReportedProductIds -notcontains $_.productId)
    } | Select-Object -First 1
    Assert-True ($null -ne $reportProduct) 'No product was available for report flow smoke testing.'

    $reportBody = '{"reason":"\u60f3\u8bf7\u7ba1\u7406\u5458\u518d\u5e2e\u5fd9\u6838\u5bf9\u4e00\u4e0b\u5546\u54c1\u63cf\u8ff0\u662f\u5426\u8db3\u591f\u5b8c\u6574\u3002"}'
    $createdReport = Invoke-Api -Method Post -Path "/api/products/$($reportProduct.productId)/reports" -Token $buyerLogin.token -JsonBody $reportBody
    Assert-True ($null -ne $createdReport.reportId) 'Report creation did not return a report ID.'

    $reportAi = Invoke-Api -Method Post -Path '/api/ai/audit-assistant/report' -Token $adminLogin.token -JsonBody ("{""reportId"":$($createdReport.reportId),""decisionGoal"":""\u8bf7\u7ed9\u51fa\u5904\u7406\u5efa\u8bae\u548c\u5907\u6ce8\u8349\u7a3f""}")
    Assert-True ($reportAi.model -eq 'deepseek-chat') 'Report audit assistant did not use deepseek-chat.'

    $processedReport = Invoke-Api -Method Put -Path "/api/admin/reports/$($createdReport.reportId)/process" -Token $adminLogin.token -JsonBody '{"approved":false,"note":"\u7ecf\u6838\u67e5\uff0c\u5f53\u524d\u63cf\u8ff0\u4ecd\u5728\u5408\u7406\u8303\u56f4\u5185\uff0c\u6682\u4e0d\u8ba4\u5b9a\u4e3a\u8fdd\u89c4\u3002"}'
    Assert-True ($processedReport.reportId -eq $createdReport.reportId) 'Report processing returned an unexpected report.'
    Add-Result 'Report flow' 'PASS' "productId=$($reportProduct.productId), reportId=$($createdReport.reportId), aiModel=$($reportAi.model)"

    Write-Step 'Exercise support conversation, AI auto-reply, and support assistant'
    $supportDetail = Invoke-Api -Method Post -Path '/api/support/conversations' -Token $buyerLogin.token -JsonBody '{"message":"\u6211\u60f3\u786e\u8ba4\u4e00\u4e0b\u8ba2\u5355\u4ea4\u6613\u5b8c\u6210\u540e\uff0c\u5728\u54ea\u91cc\u53ef\u4ee5\u627e\u5230\u8bc4\u4ef7\u5165\u53e3\uff1f","aiAssistantEnabled":true}'
    $supportConversationId = $supportDetail.conversation.conversationId
    Assert-True ($null -ne $supportConversationId) 'Support conversation did not return a conversation ID.'

    $supportMessages = To-Array($supportDetail.messages)
    Assert-True ($supportMessages.Count -ge 2) 'Support AI auto-reply did not append a response message.'

    $buyerSupportUnread = Invoke-Api -Method Get -Path '/api/support/unread-count' -Token $buyerLogin.token
    $buyerSupportDetail = Invoke-Api -Method Get -Path "/api/support/conversations/$supportConversationId" -Token $buyerLogin.token
    Assert-True ($buyerSupportDetail.conversation.conversationId -eq $supportConversationId) 'Buyer support detail returned an unexpected conversation.'

    $adminSupportList = To-Array (Invoke-Api -Method Get -Path '/api/support/conversations' -Token $adminLogin.token)
    Assert-True (@($adminSupportList | Where-Object { $_.conversationId -eq $supportConversationId }).Count -eq 1) 'Admin support list does not include the user conversation.'

    $supportDraft = Invoke-Api -Method Post -Path '/api/ai/support-assistant/reply' -Token $adminLogin.token -JsonBody ("{""conversationId"":$supportConversationId,""replyGoal"":""\u7528\u7b80\u6d01\u53e3\u543b\u544a\u8bc9\u7528\u6237\u5728\u54ea\u91cc\u53ef\u4ee5\u627e\u5230\u8bc4\u4ef7\u5165\u53e3""}")
    Assert-True ([string]::IsNullOrWhiteSpace($supportDraft.replyDraft) -eq $false) 'Support assistant returned an empty reply draft.'

    $adminSupportReply = Invoke-Api -Method Post -Path "/api/support/conversations/$supportConversationId/messages" -Token $adminLogin.token -JsonBody '{"message":"\u4f60\u597d\uff0c\u8ba2\u5355\u5b8c\u6210\u540e\uff0c\u53ef\u4ee5\u5728\u8ba2\u5355\u4e2d\u5fc3\u5bf9\u5e94\u8ba2\u5355\u7684\u8be6\u60c5\u533a\u57df\u8fdb\u884c\u8bc4\u4ef7\u3002"}'
    Assert-True ($adminSupportReply.conversation.conversationId -eq $supportConversationId) 'Admin support reply did not return the expected conversation.'
    Add-Result 'Support flow' 'PASS' "conversationId=$supportConversationId, buyerUnreadBeforeRead=$($buyerSupportUnread.unreadCount), aiModel=$($supportDraft.model)"

    Write-Step 'Verify notification read flow'
    $buyerNotificationCount = Invoke-Api -Method Get -Path '/api/notifications/unread-count' -Token $buyerLogin.token
    $buyerNotifications = To-Array (Invoke-Api -Method Get -Path '/api/notifications?limit=10' -Token $buyerLogin.token)
    Assert-True ($buyerNotifications.Count -gt 0) 'Buyer notification list is empty after order/support/report flows.'

    $firstNotification = $buyerNotifications | Select-Object -First 1
    $readNotification = Invoke-Api -Method Put -Path "/api/notifications/$($firstNotification.notificationId)/read" -Token $buyerLogin.token
    Assert-True ($readNotification.notificationId -eq $firstNotification.notificationId) 'Notification read did not return the expected item.'

    Invoke-Api -Method Put -Path '/api/notifications/read-all' -Token $buyerLogin.token | Out-Null
    Add-Result 'Notification flow' 'PASS' "beforeUnread=$($buyerNotificationCount.unreadCount), listed=$($buyerNotifications.Count)"

    Write-Step 'Run admin AI audit and insight endpoints'
    $productAudit = Invoke-Api -Method Post -Path '/api/ai/audit-assistant/product' -Token $adminLogin.token -JsonBody '{"productId":142,"decisionGoal":"\u8bf7\u7ed9\u51fa\u5ba1\u6838\u5efa\u8bae\u3001\u98ce\u9669\u8981\u70b9\u548c\u5907\u6ce8\u8349\u7a3f"}'
    $productInsight = Invoke-Api -Method Post -Path '/api/ai/product-insight-assistant/summary' -Token $adminLogin.token -JsonBody '{"focusQuestion":"\u8bf7\u603b\u7ed3\u8fd1\u671f\u7ad9\u5185\u5546\u54c1\u7684\u70ed\u9500\u548c\u6ede\u9500\u7279\u5f81"}'
    $sellerInsight = Invoke-Api -Method Post -Path '/api/ai/seller-insight-assistant/summary' -Token $adminLogin.token -JsonBody '{"focusQuestion":"\u8bf7\u603b\u7ed3\u5356\u5bb6\u4fe1\u8a89\u753b\u50cf\u4e2d\u503c\u5f97\u5173\u6ce8\u7684\u4eba\u548c\u98ce\u9669"}'

    Assert-True ($productAudit.model -eq 'deepseek-chat') 'Product audit assistant did not use deepseek-chat.'
    Assert-True ($productInsight.model -eq 'deepseek-chat') 'Product insight assistant did not use deepseek-chat.'
    Assert-True ($sellerInsight.model -eq 'deepseek-chat') 'Seller insight assistant did not use deepseek-chat.'
    Add-Result 'AI admin insights' 'PASS' "productAuditModel=$($productAudit.model), productInsightModel=$($productInsight.model), sellerInsightModel=$($sellerInsight.model)"

    Write-Step 'Smoke admin dashboard and export endpoints'
    $dashboard = Invoke-Api -Method Get -Path '/api/admin/dashboard' -Token $adminLogin.token
    $users = To-Array (Invoke-Api -Method Get -Path '/api/admin/users' -Token $adminLogin.token)
    $allOrders = To-Array (Invoke-Api -Method Get -Path '/api/admin/orders' -Token $adminLogin.token)
    $allReports = To-Array (Invoke-Api -Method Get -Path '/api/admin/reports' -Token $adminLogin.token)
    $hotProducts = To-Array (Invoke-Api -Method Get -Path '/api/admin/stats/hot-products' -Token $adminLogin.token)
    $userTradeStats = To-Array (Invoke-Api -Method Get -Path '/api/admin/stats/user-trade' -Token $adminLogin.token)
    $categorySales = To-Array (Invoke-Api -Method Get -Path '/api/admin/stats/category-sales' -Token $adminLogin.token)
    $oracleFeatures = Invoke-Api -Method Get -Path '/api/admin/database/oracle-features' -Token $adminLogin.token

    $exportUsers = Invoke-Download -Path '/api/admin/export/users' -Token $adminLogin.token
    $exportProducts = Invoke-Download -Path '/api/admin/export/products' -Token $adminLogin.token
    $exportOrders = Invoke-Download -Path '/api/admin/export/orders' -Token $adminLogin.token
    $exportReports = Invoke-Download -Path '/api/admin/export/reports' -Token $adminLogin.token
    $exportStats = Invoke-Download -Path '/api/admin/export/stats' -Token $adminLogin.token

    Assert-True ($null -ne $dashboard.userCount) 'Admin dashboard did not return userCount.'
    Assert-True ($users.Count -gt 0) 'Admin users list is empty.'
    Assert-True ($allOrders.Count -gt 0) 'Admin orders list is empty.'
    Assert-True ($allReports.Count -gt 0) 'Admin reports list is empty.'
    Assert-True ($hotProducts.Count -gt 0) 'Hot products stats are empty.'
    Assert-True ($userTradeStats.Count -gt 0) 'User trade stats are empty.'
    Assert-True ($categorySales.Count -gt 0) 'Category sales stats are empty.'
    Assert-True ($null -ne $oracleFeatures.connectionUser.currentSchemaUser) 'Oracle feature summary did not return schema information.'
    Assert-True ($exportUsers.StatusCode -eq 200) 'Export users failed.'
    Assert-True ($exportProducts.StatusCode -eq 200) 'Export products failed.'
    Assert-True ($exportOrders.StatusCode -eq 200) 'Export orders failed.'
    Assert-True ($exportReports.StatusCode -eq 200) 'Export reports failed.'
    Assert-True ($exportStats.StatusCode -eq 200) 'Export stats failed.'
    Add-Result 'Admin dashboard and exports' 'PASS' "users=$($users.Count), orders=$($allOrders.Count), reports=$($allReports.Count), schema=$($oracleFeatures.connectionUser.currentSchemaUser)"

    Write-Step 'Smoke user profile endpoints'
    $me = Invoke-Api -Method Get -Path '/api/users/me' -Token $buyerLogin.token
    $tradeSummary = Invoke-Api -Method Get -Path '/api/users/me/trade-summary' -Token $buyerLogin.token
    $sessions = To-Array (Invoke-Api -Method Get -Path '/api/users/me/sessions' -Token $buyerLogin.token)

    Assert-True ($me.userId -eq $buyerLogin.user.userId) 'User /me returned an unexpected user.'
    Assert-True ($null -ne $tradeSummary.buyerOrderCount) 'Trade summary did not return buyerOrderCount.'
    Add-Result 'User profile area' 'PASS' "sessions=$($sessions.Count), buyerOrders=$($tradeSummary.buyerOrderCount)"

    Write-Host ""
    Write-Host 'Smoke test summary:' -ForegroundColor Green
    $script:Results | Format-Table -AutoSize
    Write-Host ""
    Write-Host "All scripted smoke tests passed. Checked $($script:Results.Count) areas." -ForegroundColor Green
} catch {
    Add-Result 'Smoke test run' 'FAIL' $_.Exception.Message
    Write-Host ""
    Write-Host 'Smoke test summary:' -ForegroundColor Yellow
    $script:Results | Format-Table -AutoSize
    Write-Host ""
    Write-Error $_.Exception.Message
    exit 1
}
