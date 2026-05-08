$ErrorActionPreference = 'Stop'

$logFile = Join-Path $PSScriptRoot 'test-oracle-feature-api.log'
Set-Content -Path $logFile -Value ''

$backendJob = Start-Job -ScriptBlock {
    & 'C:\Program Files\Java\jdk-17\bin\java.exe' `
        -jar "$using:PSScriptRoot\target\campus-trade-backend-1.0.0.jar" `
        --server.port=18081 `
        --app.cors.allowed-origins=http://localhost:5173,http://127.0.0.1:5173,http://localhost:5174,http://127.0.0.1:5174 `
        *>> "$using:logFile"
}

try {
    $ready = $false
    for ($i = 0; $i -lt 60; $i += 1) {
        try {
            $response = Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18081/api/products' -TimeoutSec 5
            if ($response.StatusCode -eq 200) {
                $ready = $true
                break
            }
        } catch {
            Start-Sleep -Seconds 2
        }
    }

    if (-not $ready) {
        throw 'backend not ready within timeout'
    }

    Start-Sleep -Seconds 5

    $loginPayload = @{
        username = 'admin'
        password = '123456'
    } | ConvertTo-Json

    $loginResponse = Invoke-RestMethod -Method Post `
        -Uri 'http://127.0.0.1:18081/api/auth/login' `
        -ContentType 'application/json' `
        -Body $loginPayload

    $token = $loginResponse.token
    if (-not $token) {
        throw 'admin login did not return token'
    }

    $headers = @{ Authorization = "Bearer $token" }

    $before = $null
    $lastEndpointError = ''
    for ($i = 0; $i -lt 10; $i += 1) {
        try {
            $before = Invoke-RestMethod -Headers $headers -Uri 'http://127.0.0.1:18081/api/admin/database/oracle-features'
            break
        } catch {
            $lastEndpointError = $_.Exception.Message
            Start-Sleep -Seconds 2
        }
    }

    if (-not $before) {
        throw ('oracle feature endpoint failed after retries: ' + $lastEndpointError)
    }

    Invoke-RestMethod -Method Post -Headers $headers -Uri 'http://127.0.0.1:18081/api/admin/database/refresh-trade-snapshot' | Out-Null
    $after = Invoke-RestMethod -Headers $headers -Uri 'http://127.0.0.1:18081/api/admin/database/oracle-features'
    $mviewSummaries = $before.schedulerSnapshot.materializedViews | ForEach-Object {
        '' + $_.viewName + ':' + $_.staleness
    }
    $jobSummaries = $before.schedulerSnapshot.schedulerJobs | ForEach-Object {
        $lastRunStatus = if ($_.lastRunStatus) { $_.lastRunStatus } else { 'NONE' }
        '' + $_.jobName + ':' + $_.state + ':' + $lastRunStatus
    }

    "schema=$($before.connectionUser.currentSchemaUser)"
    "users=$($before.securityLayer.databaseUsers -join ',')"
    "roles=$($before.securityLayer.roles -join ',')"
    "auditLogs=$($before.auditFeature.totalLogCount)"
    "mviews=$(($mviewSummaries) -join ',')"
    "jobs=$(($jobSummaries) -join ',')"
    "snapshotPreviewRows=$($after.schedulerSnapshot.snapshotPreview.Count)"
    "runtimeSnapshotRows=$($after.runtimeUsage.tradeSnapshotRowCount)"
} finally {
    if (Test-Path $logFile) {
        Get-Content -Path $logFile -Tail 80
    }
    Stop-Job -Job $backendJob -ErrorAction SilentlyContinue | Out-Null
    Remove-Job -Job $backendJob -Force -ErrorAction SilentlyContinue | Out-Null
}
