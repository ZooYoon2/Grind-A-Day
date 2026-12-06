# ① 베이스 이미지 (웹 서버 = WEB) — "nginx 가 깔린 Linux 서버"
#
#   docker build -t grindaday-base-web:1 base/web
#
# 앱 파일·설정은 없다. nginx·OS 같은 운영 환경이 바뀔 때만 다시 빌드하고 태그 숫자를 올린다.
# (실무에서는 공식 nginx:alpine 이미지를 바로 쓰는 경우가 많다. 여기서는 API 쪽과 같은 Ubuntu 위에
#  apt 로 직접 설치해서 "서버에 nginx 를 깐다"는 과정을 그대로 보이게 했다)

FROM ubuntu:24.04

RUN apt-get update \
 && apt-get install -y --no-install-recommends nginx tzdata curl \
 && rm -rf /var/lib/apt/lists/* \
 # nginx 기본 환영 페이지 사이트를 끈다 (앱 이미지가 자기 설정을 넣는다)
 && rm -f /etc/nginx/sites-enabled/default \
 && mkdir -p /srv/grindaday/web

ENV TZ=Asia/Seoul \
    LANG=C.UTF-8

LABEL org.opencontainers.image.title="grindaday-base-web" \
      org.opencontainers.image.description="Grind-A-Day 웹 서버 실행 환경 (Ubuntu 24.04 + nginx)"
