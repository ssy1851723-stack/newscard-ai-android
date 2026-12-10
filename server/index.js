import 'dotenv/config';
import express from 'express';
import cors from 'cors';
import OpenAI from 'openai';

const app = express();
app.use(cors({ origin: process.env.CORS_ORIGIN ? process.env.CORS_ORIGIN.split(',') : true }));
app.use(express.json({ limit: '12mb' }));
const port = Number(process.env.PORT || 3000);
const textModel = process.env.OPENAI_TEXT_MODEL || 'gpt-6.2-astra';
const imageModel = process.env.OPENAI_IMAGE_MODEL || 'gpt-image-2.6-flare';
const client = process.env.OPENAI_API_KEY ? new OpenAI({ apiKey: process.env.OPENAI_API_KEY }) : null;

app.get('/health', (_req, res) => res.json({ ok: true, service: 'NewsCard AI', textModel, imageModel, date: new Date().toISOString() }));

app.use('/api', (req, res, next) => {
  const expected = process.env.APP_ACCESS_TOKEN;
  const supplied = req.get('X-App-Token') || '';
  if (!expected) return res.status(503).json({ error: '서버에 APP_ACCESS_TOKEN이 설정되지 않았습니다.' });
  if (supplied.length !== expected.length || supplied !== expected) {
    return res.status(401).json({ error: '앱 접속 토큰이 올바르지 않습니다.' });
  }
  next();
});

function cleanJson(raw) {
  let text = String(raw || '').trim().replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/, '').trim();
  const first = text.indexOf('{');
  const last = text.lastIndexOf('}');
  if (first >= 0 && last > first) text = text.slice(first, last + 1);
  return JSON.parse(text);
}

app.get('/api/trending-topics', async (req, res) => {
  try {
    if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: '서버에 OPENAI_API_KEY가 설정되지 않았습니다.' });
    const category = String(req.query.category || '종합 뉴스').slice(0, 40);
    const prompt = `현재 날짜 기준으로 한국 사용자가 관심을 가질 만한 최신 ${category} 뉴스 이슈 6개를 웹 검색으로 조사하세요. 오늘 또는 최근 며칠 내 실제 보도된 이슈를 우선하고, 과거 이슈를 현재 뉴스처럼 표현하지 마세요. 서로 다른 이슈를 골라 카드뉴스 주제로 바로 사용할 수 있는 짧고 중립적인 제목으로 작성하세요. 검색 근거가 부족한 주제는 제외하세요. JSON만 반환: {"topics":[{"topic":"짧은 주제","why":"한 문장 설명","sourceName":"매체 또는 기관","sourceUrl":"실제 원문 URL","publishedAt":"게시일"}]}`;
    const response = await client.responses.create({
      model: textModel,
      tools: [{ type: 'web_search', search_context_size: 'high', external_web_access: true }],
      tool_choice: 'required',
      text: { format: { type: 'json_object' } },
      input: prompt
    });
    const data = cleanJson(response.output_text);
    const topics = Array.isArray(data.topics) ? data.topics.slice(0, 8) : [];
    res.json({ topics, updatedAt: new Date().toISOString() });
  } catch (err) {
    console.error('trending-topics error:', err);
    res.status(500).json({ error: err.message || '최신 이슈를 불러오지 못했습니다.' });
  }
});

app.post('/api/news-cards', async (req, res) => {
  try {
    if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: '서버에 OPENAI_API_KEY가 설정되지 않았습니다.' });
    const topic = String(req.body?.topic || '').trim().slice(0, 240);
    const category = String(req.body?.category || '종합 뉴스').slice(0, 40);
    if (!topic) return res.status(400).json({ error: '뉴스 주제를 입력하세요.' });

    const prompt = `오늘 날짜 기준으로 최신 정보를 실시간 웹 검색해 한국어 인스타그램 뉴스 카드뉴스 8장을 작성하세요. 주제: ${topic}. 분야: ${category}.
반드시 web_search로 최근 원문을 확인하고, 핵심 사실은 가능하면 서로 독립적인 신뢰도 높은 출처 2개 이상으로 교차 확인하세요. 기사 게시일과 사건 발생일을 구분하세요. 검색으로 확인되지 않는 숫자, 인용, 기관 발표, 전망은 절대 만들지 마세요. 출처 URL은 검색으로 확인한 실제 원문 주소만 사용하세요. 날짜를 확인할 수 없으면 '게시일 확인 불가'라고 쓰세요. 정치·경제·사회 이슈는 확인된 사실과 분석·전망을 분리하고 선정적 표현을 피하세요. 논쟁이 있는 내용은 각 당사자의 입장과 불확실성을 함께 표시하세요.

응답은 JSON 객체만 반환하세요. 키는 headline, summary, updatedAt, cards, disclaimer. cards는 정확히 8개이며 각 항목은 title, body, sourceName, sourceUrl, publishedAt를 포함합니다.
카드 구성: 1 표지(핵심 훅), 2 한눈에 보는 요약, 3 사건의 배경, 4 확인된 주요 사실, 5 데이터·쟁점, 6 우리에게 미치는 영향, 7 전망과 불확실성, 8 핵심 정리와 독자 행동. 각 카드 제목은 짧게, 본문은 모바일에서 읽기 쉽게 2~4문장으로 작성하세요. 출처가 직접 뒷받침하지 않는 카드 내용은 '추가 확인 필요'라고 표시하세요. 마지막 disclaimer에는 정보 제공 목적이며 게시 전 원문과 최신 공지를 확인하라는 안내를 넣으세요.`;

    const response = await client.responses.create({
      model: textModel,
      tools: [{ type: 'web_search', search_context_size: 'high', external_web_access: true }],
      tool_choice: 'required',
      text: { format: { type: 'json_object' } },
      input: prompt
    });
    const data = cleanJson(response.output_text);
    if (!Array.isArray(data.cards) || data.cards.length !== 8) throw new Error('AI 응답 카드 수가 8장이 아닙니다. 다시 시도해 주세요.');
    data.cards = data.cards.map((card) => ({
      title: String(card.title || '').slice(0, 120),
      body: String(card.body || '').slice(0, 1400),
      sourceName: String(card.sourceName || '출처 확인 필요').slice(0, 120),
      sourceUrl: /^https?:\/\//i.test(String(card.sourceUrl || '')) ? String(card.sourceUrl) : '',
      publishedAt: String(card.publishedAt || '게시일 확인 불가').slice(0, 80)
    }));
    data.updatedAt = data.updatedAt || new Date().toISOString();
    res.json(data);
  } catch (err) {
    console.error('news-cards error:', err);
    res.status(500).json({ error: err.message || '뉴스 카드뉴스 생성에 실패했습니다.' });
  }
});

app.post('/api/generate-background', async (req, res) => {
  try {
    if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: '서버에 OPENAI_API_KEY가 설정되지 않았습니다.' });
    const prompt = String(req.body?.prompt || '').trim().slice(0, 1800);
    if (!prompt) return res.status(400).json({ error: '배경 이미지 설명을 입력하세요.' });
    const result = await client.images.generate({
      model: imageModel,
      prompt: `Create a premium editorial background image for a Korean news Instagram carousel, portrait 3:4 composition. ${prompt}. No text, no letters, no numbers, no logos, no watermark. Keep a calm readable area for Korean typography overlay.`,
      size: '1024x1536',
      quality: 'high',
      output_format: 'png'
    });
    const image = result.data?.[0]?.b64_json;
    if (!image) throw new Error('이미지 결과가 비어 있습니다. 이미지 모델 접근 권한과 조직 인증을 확인하세요.');
    res.json({ imageBase64: image, model: imageModel });
  } catch (err) {
    console.error('generate-background error:', err);
    res.status(500).json({ error: err.message || '배경 이미지 생성에 실패했습니다.' });
  }
});

app.listen(port, '0.0.0.0', () => console.log(`NewsCard AI server listening on ${port}; text=${textModel}; image=${imageModel}`));
