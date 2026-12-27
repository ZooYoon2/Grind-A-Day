# ⓪ 빌드용 컨테이너 (WEB) — 소스를 받아 dist/ 를 만든다. 실행되는 이미지가 아니다
#
#   ./build.sh 가 이렇게 부른다 (빌드 컨텍스트 = Grind-A-Day-Web 폴더):
#   docker build -f build/web/Dockerfile --output type=local,dest=artifacts/web ../Grind-A-Day-Web
#
# npm 패키지의 설치 스크립트도 이 컨테이너 안에서만 돈다 → 호스트 파일이나 비밀값에 닿지 않는다.

FROM node:24-slim AS build

WORKDIR /src

# 패키지 목록만 먼저 복사한다. 목록이 그대로면 Docker 가 npm ci 결과를 다시 쓴다 (소스만 고친 빌드가 빨라짐)
COPY package.json package-lock.json ./
RUN --mount=type=cache,id=grindaday-npm,target=/root/.npm npm ci

COPY . .
# VITE_API_BASE_URL=/ : 웹이 API 를 같은 주소의 /api/... 로 부르게 한다 (nginx 가 Spring 으로 넘겨줌)
RUN VITE_API_BASE_URL=/ npm run build

# 결과물만 담은 빈 단계 (--output 이 이 파일들을 꺼낸다)
FROM scratch
COPY --from=build /src/dist/ /
