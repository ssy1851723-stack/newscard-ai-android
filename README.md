# NewsCard AI — Android News Carousel Studio

Android Studio project for turning current, web-researched news into editable Instagram carousel cards. This is a source project, not a prebuilt APK.

## Included in this build

- **Live topic discovery:** `GET /api/trending-topics` uses Responses API + live `web_search` and returns up to six current story ideas.
- **Eight-card news generation:** `POST /api/news-cards` researches the topic, structures a story, and attaches source name, original URL, and publication date to each card.
- **Editable content:** card title and body can be edited on the phone; original-source links can be opened from the editor.
- **20 design presets:** 20 editorial color systems and accent colors, with live preview.
- **Typography controls:** font family (sans / serif / condensed), type scale, text alignment, and vertical text position.
- **Four export sizes:** 1080×1440 (3:4), 1080×1350 (4:5), 1080×1080 (1:1), and 1080×1920 (9:16).
- **AI background generation:** `POST /api/generate-background` uses the configured GPT Image model. Generated art is background-only so Korean text remains crisp as editable overlay.
- **Export:** save the current card as PNG to Pictures/NewsCardAI; export all cards into a ZIP with a source manifest and open Android's share sheet.

## Requirements

- Android Studio with Android SDK 36 and JDK 17+
- Android 10 / API 29 or newer (the ZIP export uses MediaStore Downloads)
- Node.js 20+
- An OpenAI API key with Responses API web-search access and image-generation access
- Network access from the phone to the backend

## 1. Configure and run the backend

```bash
cd server
cp .env.example .env
# Add your API key to .env; never put it in Android source code.
npm install
npm run dev
```

The API listens on `0.0.0.0:3000` by default. Verify it with `http://localhost:3000/health`.

Environment variables:

- `OPENAI_API_KEY`: required; backend only.
- `OPENAI_TEXT_MODEL`: defaults to `gpt-6.2-astra` for Responses API web research.
- `OPENAI_IMAGE_MODEL`: defaults to `gpt-image-2.6-flare`.
- `PORT`: defaults to `3000`.
- `CORS_ORIGIN`: optional comma-separated allowed origins for production. Android native requests do not send browser CORS preflights.

Image generation may require organization verification and image-generation access in the OpenAI API project. API usage is billed separately from a ChatGPT subscription.

## 2. Open and run Android

1. Open the `android/` directory in Android Studio.
2. Allow Gradle sync and install the required Android SDK / build tools if prompted.
3. Start an emulator or connect a Galaxy phone with USB debugging enabled.
4. Start the backend first.
5. In the app's **Settings**, use:
   - Android Emulator: `http://10.0.2.2:3000`
   - Physical phone: `http://<your-PC-LAN-IP>:3000` (phone and PC must be on the same Wi-Fi)
6. Tap **새로고침** under live topic recommendations, select a current topic, and create the eight cards.

The manifest currently allows cleartext HTTP for local development. Before public release, deploy the backend behind HTTPS and set `android:usesCleartextTraffic="false"`.

## 3. API routes

- `GET /health` — backend status and configured model names.
- `GET /api/trending-topics?category=AI%2F%EA%B8%B0%EC%88%A0` — current story ideas.
- `POST /api/news-cards` — JSON body `{ "topic": "...", "category": "..." }`.
- `POST /api/generate-background` — JSON body `{ "prompt": "..." }`.

## Editorial and verification notes

The app instructs the model to separate confirmed facts from analysis, distinguish event dates from publication dates, avoid unsupported figures/quotes, and attach original source URLs. This is an editorial safeguard, not a guarantee of factual accuracy. Always open the original sources and verify time-sensitive claims before posting. Some stories may have only one directly relevant source; the model is instructed to disclose uncertainty rather than fabricate corroboration.

## Production work still required

- Build and test a signed APK/AAB on a real Galaxy device.
- Deploy the backend with HTTPS, authentication, rate limiting, API spend limits, monitoring, and secrets management.
- Add persistence / project library and user accounts if multi-device sync is needed.
- Review copyright, publisher terms, attribution, privacy policy, and Play Store disclosures before public distribution.

This source bundle has not been device-tested or signed in this environment. No APK installation or Play Store publication is claimed.


## v1.3.0 업데이트
- 앱 서버 주소와 접속 토큰을 앱 내부 설정에 저장해 다음 실행에도 유지합니다.
- 뉴스 추천과 카드 생성 요청은 Responses API 웹 검색 도구를 필수로 호출하도록 설정했습니다.
- 앱 백업을 비활성화해 저장된 서버 접속 토큰이 Android 백업으로 옮겨지지 않도록 했습니다.
