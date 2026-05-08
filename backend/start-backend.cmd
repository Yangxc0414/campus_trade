@echo off
setlocal
pushd "%~dp0"
set "DEEPSEEK_API_KEY=sk-2ebf848a37a24d61b2f3bf1e375b23e0"
for %%F in ("target\campus-trade-backend-1.0.0.jar") do set "APP_JAR=%%~sfF"
"C:\Program Files\Java\jdk-17\bin\java.exe" -jar "%APP_JAR%" --server.port=18081 --app.cors.allowed-origins=http://localhost:5173,http://127.0.0.1:5173,http://localhost:5174,http://127.0.0.1:5174,https://*.cpolar.cn,https://*.cpolar.com,http://*.cpolar.cn,http://*.cpolar.com > backend-live.out 2> backend-live.err
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%

