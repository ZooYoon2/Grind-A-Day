# ② 앱 이미지 (API) — API 베이스 위에 jar 만 올린다
#
#   ./build.sh 가 artifacts/api/app.jar 를 채운 뒤 빌드한다 (빌드 컨텍스트 = 저장소 루트).
#
# 이 컨테이너는 java 프로세스 하나만 돈다. 같은 이미지로 컨테이너를 여러 개 띄울 수 있다:
#   docker compose up -d --scale api=3

ARG BASE_IMAGE=grindaday-base-api:1
FROM ${BASE_IMAGE}

COPY --chown=app:app artifacts/api/app.jar /srv/grindaday/api/app.jar

WORKDIR /srv/grindaday/api
# root 가 아닌 app 계정으로 실행 (베이스에서 만든 계정)
USER app

# 컨테이너 안에서는 0.0.0.0:8080 으로 받는다. 대신 compose 에서 이 포트를 호스트로 열지 않으므로
# 바깥에서는 닿지 않고, 같은 compose 네트워크의 web(nginx)만 들어올 수 있다.
EXPOSE 8080

# exec 형식(["java", ...])으로 써야 java 가 PID 1 이 되어 docker stop 의 SIGTERM 을 직접 받는다.
#  → Spring Boot 가 처리 중인 요청을 마무리하고 종료한다(graceful shutdown). 무중단 배포의 전제
# (셸 형식 `ENTRYPOINT java -jar ...` 은 sh 가 PID 1 이 되어 신호가 java 까지 안 가고, 10초 뒤 강제 종료된다)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
