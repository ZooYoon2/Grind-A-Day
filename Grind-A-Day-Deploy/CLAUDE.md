# CLAUDE.md — Grind-A-Day-Deploy

배포 이미지 전용 저장소다. 앱 코드는 없고, 다른 두 저장소의 **빌드 결과물**(jar, dist)만 가져다 쓴다.
상세 설명 문서는 API 저장소 `../Grind-A-Day-API/docs/deploy/deployment.md`에 둔다 (문서는 API 저장소 docs/에 모은다).

- 구성: WEB(`app/web`, nginx) – WAS(`app/api`, Spring Boot, `--scale`로 여러 대) – DB(PostgreSQL). 컨테이너 하나에 프로세스 하나.
- 빌드(Gradle, npm)는 이미지 밖에서 한다. `app/*/Dockerfile`은 COPY만 한다. 이미지 안에 JDK·Node·소스를 넣지 않는다.
- `base/*/Dockerfile`을 바꾸면 `build.sh`의 `BASE_API`/`BASE_WEB` 태그 숫자를 올린다 (`latest` 쓰지 않음).
- api 컨테이너는 호스트로 포트를 열지 않는다 (`--scale` 충돌 방지 + nginx 경유 강제). 바깥 포트는 web의 80 하나.
- 컨테이너 안에서 쓰는 파일(`*.sh`, `*.conf`, `Dockerfile`)은 LF (`.gitattributes`). Windows에서 스크립트로 파일을 고치면 CRLF가 섞이지 않았는지 확인한다.
- 웹은 `VITE_API_BASE_URL=/`로 빌드한다 (nginx가 같은 출처로 묶음 → CORS 불필요).
- DB 백업은 `backup.sh`(pg_dump -Fc) / `restore.sh`(`--test`는 임시 컨테이너). `backups/`는 커밋하지 않는다. 설명 문서는 API 저장소 `docs/db/backup.md`.
- 설명과 주석은 한국어. 사용자는 학습 중이므로 바꾼 이유를 설명한다.
