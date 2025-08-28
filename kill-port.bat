@echo off
if "%1"=="" (
    echo 사용법: kill-port.bat [포트번호]
    echo 예시: kill-port.bat 8080
    exit /b 1
)

echo %1번 포트를 사용하는 프로세스를 찾는 중...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr :%1') do (
    echo PID %%a를 종료하는 중...
    taskkill /PID %%a /F
)
echo %1번 포트 정리 완료!