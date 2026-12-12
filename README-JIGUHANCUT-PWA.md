# 지구한컷 스튜디오 PWA v3 배포 브랜치

이 브랜치는 기존 Android 프로젝트의 main 브랜치를 변경하지 않고, Netlify용 PWA v3를 별도로 배포하기 위한 브랜치입니다.

## 먼저 할 일
1. 저장소의 `jiguhancut-pwa-v3` 브랜치로 이동합니다.
2. 저장소 루트에 `jiguhancut_studio_v3.zip` 파일을 업로드합니다. 다운로드한 v3 ZIP 원본을 그대로 사용하세요.
3. Netlify 사이트의 Build settings에서 Production branch를 `jiguhancut-pwa-v3`로 지정하고 저장합니다.
4. Netlify 환경변수에 `OPENAI_API_KEY`를 저장합니다. 키는 GitHub에 업로드하지 마세요.
5. Deploys에서 새 배포를 실행합니다.

이 브랜치의 `netlify.toml`은 ZIP을 풀어 정적 사이트와 Netlify Function을 각각 배치하도록 설정되어 있습니다. 함수 코드는 공개 정적 폴더 밖에 배치됩니다.
