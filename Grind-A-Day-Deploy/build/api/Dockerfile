# ⓪ 빌드용 컨테이너 (API) — 소스를 받아 app.jar 를 만든다. 실행되는 이미지가 아니다
#
#   ./build.sh 가 이렇게 부른다 (빌드 컨텍스트 = Grind-A-Day-API 폴더):
#   docker build -f build/api/Dockerfile --output type=local,dest=artifacts/api ../Grind-A-Day-API
#
# JDK·Gradle 은 이 안에만 있다 → 빌드하는 PC 에는 Docker 만 있으면 된다.
# 컨테이너가 보는 것은 Dockerfile.dockerignore 가 허락한 소스뿐이다. Docker 소켓, 호스트 폴더, .env 는 들어오지 않는다.
# 테스트는 여기서 하지 않는다. Testcontainers 가 Docker 를 필요로 해서, 여기서 돌리려면 소켓을 넘겨야 한다 (test.sh 가 맡음)

FROM eclipse-temurin:25-jdk-noble AS build

# 한글이 든 파일 이름·소스를 컴파일러가 제대로 읽게 한다
ENV LANG=C.UTF-8 LC_ALL=C.UTF-8

WORKDIR /src
COPY . .

# --mount=type=cache: 내려받은 Gradle 과 라이브러리를 다음 빌드에서 다시 쓴다 (이미지에는 남지 않는다)
# sh gradlew: Windows 에서 받은 소스는 실행 권한이 빠질 수 있어서 sh 로 부른다
# --no-daemon: 빌드가 끝나면 컨테이너도 끝나므로 Gradle 을 띄워 둘 이유가 없다
# bootJar 만 돌리므로 build/libs 에는 jar 가 하나다. 둘 이상이면 cp 가 실패해 바로 드러난다
RUN --mount=type=cache,id=grindaday-gradle,target=/root/.gradle,sharing=locked \
    sh ./gradlew --no-daemon bootJar \
 && mkdir /out \
 && cp build/libs/*.jar /out/app.jar

# 결과물만 담은 빈 단계. --output 은 마지막 단계의 파일을 호스트로 꺼낸다 → JDK 나 소스는 나오지 않는다
FROM scratch
COPY --from=build /out/ /
