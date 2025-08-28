@echo off
echo Kafka 환경 시작 중...
echo 포트 9092, 2181, 6379 정리...

call kill-port.bat 9092
call kill-port.bat 2181  
call kill-port.bat 6379

echo Docker Compose로 Kafka 클러스터 시작...
docker-compose up -d

echo 서비스 상태 확인...
timeout /t 5 /nobreak > nul
docker-compose ps

echo Kafka 환경이 시작되었습니다!