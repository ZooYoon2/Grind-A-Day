# ① 베이스 이미지 (API 서버 = WAS) — "Java 앱을 돌리는 Linux 서버"
#
#   docker build -t grindaday-base-api:1 base/api
#
# 앱 코드는 없다. JRE·OS 같은 운영 환경이 바뀔 때만 다시 빌드하고 태그 숫자를 올린다.

# Ubuntu 24.04(noble) + Eclipse Temurin JRE 25. JDK(컴파일러)는 없다 — 실행만 한다
FROM eclipse-temurin:25-jre-noble

#  tzdata : TZ=Asia/Seoul 이 동작하려면 필요
#  curl   : 헬스체크용 (docker compose 가 /api/meta 를 주기적으로 찔러 본다)
RUN apt-get update \
 && apt-get install -y --no-install-recommends tzdata curl \
 && rm -rf /var/lib/apt/lists/* \
 # 앱 실행 전용 계정 (java 를 root 로 돌리지 않는다)
 && groupadd --system app \
 && useradd --system --gid app --home-dir /srv/grindaday --shell /usr/sbin/nologin app \
 && mkdir -p /srv/grindaday/api \
 && chown -R app:app /srv/grindaday

ENV TZ=Asia/Seoul \
    LANG=C.UTF-8

LABEL org.opencontainers.image.title="grindaday-base-api" \
      org.opencontainers.image.description="Grind-A-Day API 실행 환경 (Ubuntu 24.04 + JRE 25)"
