@echo off
echo =================================
echo Kafka 실시간 투표 시스템 시작
echo =================================

echo.
echo 1. Kafka 환경 확인 중...
docker-compose ps | findstr kafka
if errorlevel 1 (
    echo Kafka가 실행되지 않았습니다. 먼저 start-kafka.bat을 실행하세요.
    pause
    exit /b 1
)

echo 2. 포트 8080 확인 및 정리...
call kill-port.bat 8080

echo.
echo 3. Spring Boot 애플리케이션 시작...
echo 브라우저에서 http://localhost:8080 으로 접속하세요
echo.

gradlew.bat bootRun

pause