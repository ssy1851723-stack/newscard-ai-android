package com.example.newscardai

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.LinearGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Html
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private data class NewsCard(
    val title: String,
    val body: String,
    val sourceName: String = "",
    val sourceUrl: String = "",
    val publishedAt: String = "",
    val imageBase64: String = ""
)

private data class DesignTemplate(
    val name: String,
    val start: Color,
    val end: Color,
    val accent: Color,
    val text: Color = Color.White
)

private val templates = listOf(
    DesignTemplate("속보 블루", Color(0xFF081B3A), Color(0xFF1769AA), Color(0xFF53C8FF)),
    DesignTemplate("모던 블랙", Color(0xFF101114), Color(0xFF343943), Color(0xFFFFD166)),
    DesignTemplate("경제 네이비", Color(0xFF061A2C), Color(0xFF174B68), Color(0xFF54D6B2)),
    DesignTemplate("테크 퍼플", Color(0xFF211044), Color(0xFF6639A6), Color(0xFFFF9BE8)),
    DesignTemplate("클린 화이트", Color(0xFFF3F5F8), Color(0xFFDCE5EF), Color(0xFF2457D6), Color(0xFF172033)),
    DesignTemplate("비즈니스 그린", Color(0xFF092D28), Color(0xFF176B55), Color(0xFFB8F28B)),
    DesignTemplate("에디토리얼 레드", Color(0xFF3A1017), Color(0xFF9E2636), Color(0xFFFFC0B8)),
    DesignTemplate("미드나잇", Color(0xFF090D20), Color(0xFF28345B), Color(0xFF8EA8FF)),
    DesignTemplate("샌드 베이지", Color(0xFFF1E7D5), Color(0xFFD7C2A2), Color(0xFF8B5E34), Color(0xFF30251B)),
    DesignTemplate("코발트", Color(0xFF092B9B), Color(0xFF2875E8), Color(0xFFFFE36E)),
    DesignTemplate("민트 뉴스", Color(0xFF073B3A), Color(0xFF3C9386), Color(0xFFC7FFE9)),
    DesignTemplate("코랄", Color(0xFF642A35), Color(0xFFDB6C68), Color(0xFFFFE1C6)),
    DesignTemplate("라벤더", Color(0xFF342B5B), Color(0xFF9385C7), Color(0xFFE9E0FF)),
    DesignTemplate("그레이 저널", Color(0xFF20252B), Color(0xFF68727D), Color(0xFFE2E8F0)),
    DesignTemplate("오렌지 포커스", Color(0xFF4A2108), Color(0xFFB85C18), Color(0xFFFFD28A)),
    DesignTemplate("딥 레드", Color(0xFF310B18), Color(0xFF8B1736), Color(0xFFFF8BA7)),
    DesignTemplate("아이스 블루", Color(0xFFE5F2FA), Color(0xFFB8D6E8), Color(0xFF17618E), Color(0xFF102C3C)),
    DesignTemplate("포레스트", Color(0xFF102B20), Color(0xFF426B4B), Color(0xFFD6E8A8)),
    DesignTemplate("골드 프리미엄", Color(0xFF17130D), Color(0xFF514027), Color(0xFFE7C77A)),
    DesignTemplate("뉴스 페이퍼", Color(0xFFECE7DC), Color(0xFFD5CCBA), Color(0xFF9A3D2F), Color(0xFF28241E))
)

private data class CanvasFormat(val label: String, val width: Int, val height: Int) {
    val ratio: Float get() = width.toFloat() / height.toFloat()
}
private val formats = listOf(
    CanvasFormat("3:4 피드", 1080, 1440),
    CanvasFormat("4:5 피드", 1080, 1350),
    CanvasFormat("1:1 정사각", 1080, 1080),
    CanvasFormat("9:16 스토리", 1080, 1920)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NewsCardApp() }
    }
}

@Composable
private fun NewsCardApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsPrefs = remember { context.getSharedPreferences("newscard_ai_settings", android.content.Context.MODE_PRIVATE) }
    var serverUrl by remember { mutableStateOf(settingsPrefs.getString("server_url", "") ?: "") }
    var appAccessToken by remember { mutableStateOf(settingsPrefs.getString("app_access_token", "") ?: "") }
    LaunchedEffect(serverUrl, appAccessToken) {
        settingsPrefs.edit()
            .putString("server_url", serverUrl)
            .putString("app_access_token", appAccessToken)
            .apply()
    }
    var topic by remember { mutableStateOf("오늘의 주요 AI·기술 뉴스") }
    var category by remember { mutableStateOf("AI·기술") }
    var cards by remember { mutableStateOf(listOf<NewsCard>()) }
    var headline by remember { mutableStateOf("AI 뉴스 카드뉴스") }
    var summary by remember { mutableStateOf("최신 자료를 검색해 카드뉴스를 만들어 보세요.") }
    var selected by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("오늘의 이슈를 추천받거나 주제를 직접 입력하세요.") }
    var showSettings by remember { mutableStateOf(false) }
    var selectedTemplate by remember { mutableIntStateOf(0) }
    var selectedFormat by remember { mutableIntStateOf(0) }
    var fontScale by remember { mutableFloatStateOf(1f) }
    var textPosition by remember { mutableFloatStateOf(.42f) }
    var textAlignment by remember { mutableStateOf("왼쪽") }
    var fontChoice by remember { mutableStateOf("고딕") }
    var trending by remember { mutableStateOf(listOf("생성형 AI 산업 동향", "국내 증시와 금리 전망", "반도체 공급망 이슈", "글로벌 기후·에너지 정책", "오늘의 주요 사회 뉴스")) }
    var trendingLoaded by remember { mutableStateOf(false) }
    val style = templates[selectedTemplate]
    val format = formats[selectedFormat]

    fun loadTrending() {
        trending = when (category) {
            "AI·기술" -> listOf("생성형 AI 최신 동향", "반도체·AI 데이터센터", "스마트폰·모바일 기술", "로봇·자율주행", "사이버 보안 이슈", "국내외 빅테크 소식")
            "경제" -> listOf("국내 증시 주요 이슈", "금리·물가 동향", "환율과 국제 금융", "부동산 시장 동향", "기업 실적과 산업 전망", "생활 물가 변화")
            "사회" -> listOf("오늘의 주요 사회 뉴스", "교육·노동 정책", "사건·사고와 안전", "복지·생활 정책", "지역사회 주요 이슈", "환경·기후 문제")
            "정치" -> listOf("국내 주요 정책 발표", "국회·정당 주요 현안", "정부 정책 변화", "지방자치 주요 소식", "외교·안보 현안", "선거·정치 제도 이슈")
            "국제" -> listOf("미국 주요 뉴스", "중국·아시아 동향", "유럽 주요 이슈", "국제 분쟁·외교", "세계 경제 동향", "글로벌 기후 정책")
            "생활" -> listOf("건강·생활 정보", "소비자 물가와 절약", "여행·문화 소식", "주거·부동산 생활정보", "교통·안전 정보", "생활 속 디지털 기술")
            else -> listOf("오늘의 주요 뉴스", "생성형 AI 산업 동향", "국내 증시와 금리 전망", "반도체 공급망 이슈", "글로벌 기후·에너지 정책", "생활·사회 주요 뉴스")
        }
        trendingLoaded = true
        status = "무료 추천 주제를 표시했습니다. 최신 기사 검색은 주제를 선택해 진행하세요."
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF315BFF), background = Color(0xFFF4F6FA), surface = Color.White)) {
        Scaffold(containerColor = Color(0xFFF4F6FA)) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("NEWSCARD AI", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF315BFF), letterSpacing = 2.sp)
                            Text("오늘의 뉴스를 디자인하다", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF171923))
                            Text("무료 뉴스 RSS · 카드뉴스 편집 · SNS 내보내기", fontSize = 12.sp, color = Color.Gray)
                        }
                        TextButton(onClick = { showSettings = !showSettings }) { Text("설정") }
                    }
                }
                if (showSettings) item {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("무료 사용 모드", fontWeight = FontWeight.Bold)
                            Text("별도 서버 주소, 앱 토큰, OpenAI API 결제 없이 Google 뉴스 RSS에서 기사를 가져옵니다. 카드 구성은 앱 내부 규칙으로 처리합니다.", fontSize = 13.sp, color = Color.DarkGray)
                            OutlinedButton(onClick = { loadTrending() }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("무료 추천 주제 새로고침") }
                        }
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 1.dp) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("01  오늘의 뉴스 주제", fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = topic, onValueChange = { topic = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, placeholder = { Text("예: 오늘 발표된 반도체 산업 정책") })
                            Text("분야 선택", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("종합 뉴스", "AI·기술", "경제", "사회", "정치", "국제", "생활").forEach { label ->
                                    FilterChip(selected = category == label, onClick = { category = label; trendingLoaded = false }, label = { Text(label) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("무료 추천 주제", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { loadTrending() }, enabled = !busy) { Text("새로고침") }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                trending.take(6).forEachIndexed { i, item ->
                                    Surface(color = Color(0xFFF3F5F9), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { topic = item }) {
                                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${i + 1}", color = Color(0xFF315BFF), fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(10.dp))
                                            Text(item, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                            Text("사용", color = Color(0xFF315BFF), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            Button(onClick = {
                                if (topic.isBlank()) { status = "뉴스 주제를 입력하세요."; return@Button }
                                busy = true; status = "무료 뉴스 RSS에서 기사를 가져와 카드뉴스를 구성하고 있습니다…"
                                scope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) { fetchFreeNews(topic) }
                                        if (result.isEmpty()) throw IllegalStateException("검색 결과가 없습니다. 주제를 조금 더 구체적으로 입력해 주세요.")
                                        headline = topic
                                        summary = "Google 뉴스 RSS에서 ${result.size}개 기사를 수집했습니다. 각 카드의 제목과 요약은 원문을 확인하세요."
                                        val cover = NewsCard(topic, "최근 관련 기사를 모았습니다. 아래 카드에서 기사별 핵심 내용을 확인하고, 게시 전 원문 링크를 눌러 사실과 날짜를 확인하세요.", "무료 뉴스 RSS", "", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(Date()))
                                        cards = listOf(cover) + result.take(7)
                                        selected = 0
                                        status = "완료: 무료 RSS 기사 ${result.size}건으로 카드뉴스 ${cards.size}장 구성. AI 생성이 아닌 원문 기반 자동 편집입니다."
                                    } catch (e: Exception) { status = "생성 실패: ${e.message ?: "서버 연결을 확인하세요."}" }
                                    finally { busy = false }
                                }
                            }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                                if (busy) CircularProgressIndicator(modifier = Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp) else Text("최신 뉴스로 카드뉴스 만들기", fontWeight = FontWeight.Bold)
                            }
                            Text(status, fontSize = 12.sp, color = Color(0xFF667085))
                        }
                    }
                }
                if (cards.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("02  카드 편집", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(headline, fontSize = 14.sp, color = Color.Gray)
                        }
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cards.forEachIndexed { index, _ ->
                                Surface(shape = RoundedCornerShape(12.dp), color = if (selected == index) Color(0xFF315BFF) else Color.White, modifier = Modifier.width(64.dp).clickable { selected = index }) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${index + 1}", color = if (selected == index) Color.White else Color.DarkGray, fontWeight = FontWeight.Bold)
                                        Text(if (index == 0) "표지" else if (index == 7) "마무리" else "뉴스", fontSize = 10.sp, color = if (selected == index) Color.White else Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                    item { CardPreview(cards[selected], selected, cards.size, style, fontScale, format, textPosition, textAlignment, fontChoice) }
                    item {
                        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("선택한 카드 문구 수정", fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = cards[selected].title, onValueChange = { value -> cards = cards.toMutableList().also { it[selected] = it[selected].copy(title = value) } }, label = { Text("제목") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = cards[selected].body, onValueChange = { value -> cards = cards.toMutableList().also { it[selected] = it[selected].copy(body = value) } }, label = { Text("본문") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                                Text("출처: ${cards[selected].sourceName.ifBlank { "확인 필요" }} · ${cards[selected].publishedAt}", fontSize = 11.sp, color = Color.Gray)
                                if (cards[selected].sourceUrl.isNotBlank()) {
                                    Text(cards[selected].sourceUrl, fontSize = 10.sp, color = Color(0xFF315BFF), modifier = Modifier.clickable {
                                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cards[selected].sourceUrl))) } catch (_: Exception) { status = "원문 링크를 열 수 없습니다." }
                                    })
                                }
                                OutlinedButton(onClick = {
                                    busy = true; status = "무료 디자인 배경을 적용하고 있습니다…"
                                    scope.launch {
                                        try {
                                            cards = cards.toMutableList().also { it[selected] = it[selected].copy(imageBase64 = "") }
                                            status = "무료 템플릿 배경을 적용했습니다. 디자인 스튜디오에서 색상 템플릿을 선택하세요."
                                        } catch (e: Exception) { status = "배경 생성 실패: ${e.message}" }
                                        finally { busy = false }
                                    }
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("무료 템플릿 배경 적용") }
                            }
                        }
                    }
                    item {
                        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("03  디자인 스튜디오", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text("20가지 무료 전문 템플릿 · 이미지 생성 API 불필요", fontSize = 12.sp, color = Color.Gray)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    templates.chunked(4).forEach { group ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            group.forEach { t ->
                                                val idx = templates.indexOf(t)
                                                Surface(
                                                    color = t.start,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = if (selectedTemplate == idx) androidx.compose.foundation.BorderStroke(3.dp, Color(0xFF315BFF)) else null,
                                                    modifier = Modifier.weight(1f).height(54.dp).clickable { selectedTemplate = idx }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) { Text(t.name, color = t.text, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                                                }
                                            }
                                            repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                                Text("글자 크기", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Slider(value = fontScale, onValueChange = { fontScale = it }, valueRange = .78f..1.28f)
                                Text("${(fontScale * 100).toInt()}%", fontSize = 11.sp, color = Color.Gray)
                                Text("글꼴", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("고딕", "명조", "좁은 고딕").forEach { f -> FilterChip(selected = fontChoice == f, onClick = { fontChoice = f }, label = { Text(f) }) }
                                }
                                Text("텍스트 정렬", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("왼쪽", "가운데", "오른쪽").forEach { a -> FilterChip(selected = textAlignment == a, onClick = { textAlignment = a }, label = { Text(a) }) }
                                }
                                Text("텍스트 세로 위치", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Slider(value = textPosition, onValueChange = { textPosition = it }, valueRange = .28f..0.56f)
                                Text("${(textPosition * 100).toInt()}%", fontSize = 11.sp, color = Color.Gray)
                                Text("내보내기 규격", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    formats.forEachIndexed { i, f -> FilterChip(selected = selectedFormat == i, onClick = { selectedFormat = i }, label = { Text(f.label) }) }
                                }
                                Text("선택: ${style.name} · ${format.width}×${format.height}px", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                    item {
                        Button(onClick = {
                            scope.launch {
                                busy = true; status = "선택한 카드 PNG를 저장하고 있습니다…"
                                try {
                                    withContext(Dispatchers.IO) { saveCardPng(context, cards[selected], selected, cards.size, headline, style, fontScale, format, textPosition, textAlignment, fontChoice) }
                                    status = "갤러리 Pictures/NewsCardAI에 PNG를 저장했습니다."
                                } catch (e: Exception) { status = "저장 실패: ${e.message}" }
                                finally { busy = false }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) { Text("현재 카드 PNG 저장") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            scope.launch {
                                busy = true; status = "8장 이미지를 ZIP으로 묶고 있습니다…"
                                try {
                                    val uri = withContext(Dispatchers.IO) { saveAllCardsZip(context, cards, headline, style, fontScale, format, textPosition, textAlignment, fontChoice) }
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "카드뉴스 ZIP 공유"))
                                    status = "전체 카드 ${cards.size}장을 ZIP으로 저장하고 공유 창을 열었습니다."
                                } catch (e: Exception) { status = "ZIP 저장 실패: ${e.message}" }
                                finally { busy = false }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("전체 카드 ZIP 저장 및 공유") }
                    }
                    item { Text("요약: $summary", fontSize = 12.sp, color = Color.Gray) }
                }
                item {
                    Text("뉴스 게시 전 원문 링크, 게시 시점, 수치와 인용을 확인하세요. AI 요약은 원문을 대체하지 않습니다.", fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun CardPreview(card: NewsCard, index: Int, total: Int, style: DesignTemplate, fontScale: Float, format: CanvasFormat, textPosition: Float, textAlignment: String, fontChoice: String) {
    val bitmap = remember(card.imageBase64) { decodeBase64(card.imageBase64) }
    Box(
        Modifier.fillMaxWidth().aspectRatio(format.ratio).clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(style.start, style.end)))
    ) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = "AI 생성 배경", modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(22.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("NEWS / BRIEF", color = style.text.copy(alpha = .82f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("${index + 1} / $total", color = style.text.copy(alpha = .82f), fontSize = 11.sp)
            }
            Spacer(Modifier.weight(textPosition))
            val horizontal = when (textAlignment) { "가운데" -> Alignment.CenterHorizontally; "오른쪽" -> Alignment.End; else -> Alignment.Start }
            val composeTextAlign = when (textAlignment) { "가운데" -> TextAlign.Center; "오른쪽" -> TextAlign.End; else -> TextAlign.Start }
            val family = when (fontChoice) { "명조" -> FontFamily.Serif; "좁은 고딕" -> FontFamily.SansSerif; else -> FontFamily.SansSerif }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = horizontal) {
                Text(card.title, color = style.text, fontSize = (25f * fontScale).sp, lineHeight = (32f * fontScale).sp, fontWeight = FontWeight.ExtraBold, fontFamily = family, textAlign = composeTextAlign, modifier = Modifier.fillMaxWidth())
                Box(Modifier.width(48.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(style.accent))
                Text(card.body, color = style.text.copy(alpha = .94f), fontSize = (14f * fontScale).sp, lineHeight = (21f * fontScale).sp, fontFamily = family, textAlign = composeTextAlign, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.weight(1f - textPosition))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(card.sourceName.ifBlank { "출처 확인 필요" }, color = style.text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("NEWS CARD AI  ·  ${card.publishedAt.ifBlank { "DATE NOT VERIFIED" }}", color = style.text.copy(alpha = .72f), fontSize = 8.sp, letterSpacing = .5.sp)
            }
        }
    }
}


private fun fetchFreeNews(topic: String): List<NewsCard> {
    val query = java.net.URLEncoder.encode(topic, "UTF-8")
    val url = URL("https://news.google.com/rss/search?q=$query&hl=ko&gl=KR&ceid=KR:ko")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 25000
        setRequestProperty("User-Agent", "NewsCardAI/1.0")
    }
    try {
        if (connection.responseCode !in 200..299) throw IllegalStateException("뉴스 RSS 연결 오류: HTTP \${connection.responseCode}")
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(connection.inputStream, "UTF-8")
        val articles = mutableListOf<NewsCard>()
        var event = parser.eventType
        var inItem = false
        var tag = ""
        var title = ""; var description = ""; var link = ""; var source = ""; var published = ""
        while (event != XmlPullParser.END_DOCUMENT && articles.size < 20) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.lowercase(Locale.ROOT)
                    if (tag == "item") {
                        inItem = true; title = ""; description = ""; link = ""; source = ""; published = ""
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inItem) {
                    val value = parser.text?.trim().orEmpty()
                    when (tag) {
                        "title" -> if (title.isBlank()) title = value
                        "description" -> if (description.isBlank()) description = value
                        "link" -> if (link.isBlank()) link = value
                        "source" -> if (source.isBlank()) source = value
                        "pubdate" -> if (published.isBlank()) published = value
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("item", true)) {
                    inItem = false
                    if (title.isNotBlank() && link.startsWith("http")) {
                        val cleanTitle = Html.fromHtml(title, Html.FROM_HTML_MODE_COMPACT).toString().trim()
                        val cleanDescription = Html.fromHtml(description, Html.FROM_HTML_MODE_COMPACT).toString()
                            .replace(Regex("\\s+"), " ").trim().take(420)
                        val publisher = source.ifBlank { cleanTitle.substringAfterLast(" - ", "뉴스 매체") }
                        val cardTitle = cleanTitle.substringBeforeLast(" - ").ifBlank { cleanTitle }
                        val date = try {
                            val input = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(input.parse(published) ?: Date())
                        } catch (_: Exception) { published.ifBlank { "게시일 확인 필요" } }
                        articles.add(NewsCard(cardTitle, cleanDescription.ifBlank { "기사 원문을 열어 상세 내용을 확인하세요." }, publisher, link, date))
                    }
                }
            }
            event = parser.next()
        }
        return articles.distinctBy { it.sourceUrl }.take(7)
    } finally {
        connection.disconnect()
    }
}

private fun getJson(url: String, appToken: String): JSONObject {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply { requestMethod = "GET"; connectTimeout = 15_000; readTimeout = 90_000; setRequestProperty("X-App-Token", appToken) }
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    val body = stream.bufferedReader().use { it.readText() }
    if (code !in 200..299) throw IllegalStateException(JSONObject(body).optString("error", "HTTP $code"))
    return JSONObject(body)
}

private fun postJson(url: String, payload: JSONObject, appToken: String): JSONObject {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"; connectTimeout = 30_000; readTimeout = 240_000; doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("X-App-Token", appToken)
    }
    connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    val body = stream.bufferedReader().use { it.readText() }
    if (code !in 200..299) throw IllegalStateException(JSONObject(body).optString("error", "HTTP $code"))
    return JSONObject(body)
}

private fun decodeBase64(value: String): Bitmap? = try {
    if (value.isBlank()) null else {
        val bytes = android.util.Base64.decode(value, android.util.Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
} catch (_: Exception) { null }

private fun renderCard(card: NewsCard, index: Int, total: Int, headline: String, style: DesignTemplate, fontScale: Float, format: CanvasFormat, textPosition: Float, textAlignment: String, fontChoice: String): ByteArray {
    val width = format.width; val height = format.height
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val bg = decodeBase64(card.imageBase64)
    if (bg != null) {
        canvas.drawBitmap(bg, Rect(0, 0, bg.width, bg.height), Rect(0, 0, width, height), Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.drawColor(android.graphics.Color.argb(105, 4, 10, 24))
        bg.recycle()
    } else {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), style.start.toArgbInt(), style.end.toArgbInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
    }
    val pad = width * .076f
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.text.toArgbInt(); typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.text.toArgbInt(); textSize = width * .027f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    canvas.drawText("NEWS / BRIEF", pad, height * .073f, small)
    canvas.drawText("${index + 1} / $total", width - pad - small.measureText("${index + 1} / $total"), height * .073f, small)
    val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.accent.toArgbInt() }
    canvas.drawRoundRect(pad, height * .105f, pad + width * .11f, height * .111f, 8f, 8f, accent)
    val typeFace = when (fontChoice) { "명조" -> "serif"; "좁은 고딕" -> "sans-serif-condensed"; else -> "sans-serif" }
    white.typeface = Typeface.create(typeFace, Typeface.BOLD)
    white.textSize = width * .071f * fontScale
    var y = height * textPosition
    y = drawWrapped(canvas, card.title, pad, y, width - 2 * pad, white, width * .086f * fontScale, 8, textAlignment)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.text.toArgbInt(); textSize = width * .037f * fontScale; typeface = Typeface.create(typeFace, Typeface.NORMAL) }
    y += height * .035f
    drawWrapped(canvas, card.body, pad, y, width - 2 * pad, bodyPaint, width * .052f * fontScale, 14, textAlignment)
    val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.text.toArgbInt(); textSize = width * .025f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    val source = card.sourceName.ifBlank { "출처 확인 필요" }
    canvas.drawText(source.take(55), pad, height * .91f, footer)
    canvas.drawText("${card.publishedAt.ifBlank { "게시일 확인 필요" }}  ·  NEWS CARD AI", pad, height * .945f, Paint(footer).apply { textSize = width * .018f; alpha = 210 })
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

private fun saveCardPng(context: android.content.Context, card: NewsCard, index: Int, total: Int, headline: String, style: DesignTemplate, fontScale: Float, format: CanvasFormat, textPosition: Float, textAlignment: String, fontChoice: String) {
    val bytes = renderCard(card, index, total, headline, style, fontScale, format, textPosition, textAlignment, fontChoice)
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val name = String.format(Locale.US, "NewsCard_%02d_%s.png", index + 1, stamp)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NewsCardAI")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("갤러리 파일 생성 실패")
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("이미지 저장 실패")
}

private fun saveAllCardsZip(context: android.content.Context, cards: List<NewsCard>, headline: String, style: DesignTemplate, fontScale: Float, format: CanvasFormat, textPosition: Float, textAlignment: String, fontChoice: String): Uri {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val name = "NewsCardAI_$stamp.zip"
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/NewsCardAI")
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("ZIP 파일 생성 실패")
    context.contentResolver.openOutputStream(uri)?.use { raw ->
        ZipOutputStream(raw).use { zip ->
            cards.forEachIndexed { i, card ->
                val bytes = renderCard(card, i, cards.size, headline, style, fontScale, format, textPosition, textAlignment, fontChoice)
                zip.putNextEntry(ZipEntry(String.format(Locale.US, "NewsCard_%02d.png", i + 1)))
                zip.write(bytes)
                zip.closeEntry()
            }
            val manifest = buildString {
                appendLine("$headline")
                appendLine("Template: ${style.name}")
                appendLine("Canvas: ${format.width}x${format.height}")
                appendLine("Generated: $stamp")
                cards.forEachIndexed { i, c ->
                    appendLine("${i + 1}. ${c.title}")
                    appendLine("Source: ${c.sourceName}")
                    appendLine("Published: ${c.publishedAt}")
                    appendLine("URL: ${c.sourceUrl}")
                }
            }
            zip.putNextEntry(ZipEntry("sources_and_info.txt"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    } ?: error("ZIP 데이터 쓰기 실패")
    return uri
}

private fun drawWrapped(canvas: AndroidCanvas, text: String, x: Float, startY: Float, maxWidth: Float, paint: Paint, lineHeight: Float, maxLines: Int, alignment: String = "왼쪽"): Float {
    var y = startY
    val lines = mutableListOf<String>()
    text.split("\n").forEach { paragraph ->
        var line = ""
        paragraph.forEach { char ->
            val candidate = line + char
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) { lines.add(line); line = char.toString() } else line = candidate
        }
        if (line.isNotEmpty()) lines.add(line)
    }
    lines.take(maxLines).forEach { line ->
        val lineX = when (alignment) { "가운데" -> x + (maxWidth - paint.measureText(line)) / 2f; "오른쪽" -> x + maxWidth - paint.measureText(line); else -> x }
        canvas.drawText(line, lineX, y, paint)
        y += lineHeight
    }
    return y
}
