@echo off
setlocal

pushd "%~dp0"

set "JAVA_EXE=C:\Program Files\Java\jdk-17\bin\java.exe"
set "APP_JAR="
set "DEEPSEEK_API_KEY=sk-2ebf848a37a24d61b2f3bf1e375b23e0"

if not exist "%JAVA_EXE%" set "JAVA_EXE=java"

for %%F in ("target\campus-trade-backend-*.jar") do (
    if exist "%%~fF" (
        set "APP_JAR=%%~sfF"
        goto run
    )
)

echo [ERROR] No packaged backend jar found under "%cd%\target".
echo [ERROR] Run "mvn -q -DskipTests package" in the backend directory first.
popd
exit /b 1

:run
"%JAVA_EXE%" -jar "%APP_JAR%" --server.port=18081 --app.cors.allowed-origins=http://localhost:5173,http://127.0.0.1:5173,http://localhost:5174,http://127.0.0.1:5174,campus-trade://app,null,https://*.cpolar.cn,https://*.cpolar.com,http://*.cpolar.cn,http://*.cpolar.com
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
