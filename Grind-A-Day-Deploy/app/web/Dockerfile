# ② 앱 이미지 (WEB) — 웹 베이스 위에 웹 파일과 nginx 설정만 올린다
#
#   ./build.sh 가 artifacts/web/ 을 채운 뒤 빌드한다 (빌드 컨텍스트 = 저장소 루트).

ARG BASE_IMAGE=grindaday-base-web:1
FROM ${BASE_IMAGE}

COPY app/web/nginx.conf /etc/nginx/conf.d/grindaday.conf
COPY artifacts/web/ /srv/grindaday/web/

EXPOSE 80

# daemon off: nginx 가 백그라운드로 빠지지 않고 PID 1 로 남는다.
# (빠지면 PID 1 이 끝난 것으로 보고 Docker 가 컨테이너를 바로 종료한다)
ENTRYPOINT ["nginx", "-g", "daemon off;"]
