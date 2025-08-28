@echo off
echo Kafka 투표 시스템 간단 실행
echo ==============================

echo 1. Java 버전 확인
java -version

echo.
echo 2. 컴파일 중...
mkdir build\classes 2>nul

echo 3. 라이브러리 없이 기본 클래스만 컴파일 시도
javac -d build\classes src\main\java\com\example\kafka\*.java 2>nul

if errorlevel 1 (
    echo Spring Boot 라이브러리가 필요합니다.
    echo Maven이나 완전한 Gradle 환경이 필요합니다.
    echo.
    echo 해결 방법:
    echo 1. IntelliJ IDEA나 Eclipse에서 프로젝트 열기
    echo 2. Maven wrapper 사용
    echo 3. Docker 환경 구성
    pause
    exit /b 1
)

echo 컴파일 완료!
pause