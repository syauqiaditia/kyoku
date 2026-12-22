package id.uqi.ytmmobile.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val GOOGLE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private val AuthBg = Color(0xFF0C0A0E)
private val AuthSurface = Color(0xFF1C1820)
private val AuthInk = Color(0xFFF2F0F5)
private val AuthMuted = Color(0xFFB2ACBA)
private val AuthAccent = Color(0xFFFF3048)
private val AuthAccentInk = Color(0xFFFF5C70)

private data class OnboardingPage(
    val title: String,
    val body: String,
    val detail: String,
)

private val ONBOARDING_PAGES = listOf(
    OnboardingPage(
        title = "Hemat kuota & ringan di RAM",
        body = "Memutar audio-only Opus tanpa beban browser atau video.",
        detail = "Buffer disk LRU 250 MB menyimpan lagu yang sudah diputar, jadi putar ulang dan seek tidak menyedot kuota lagi.",
    ),
    OnboardingPage(
        title = "Mode Perjalanan otomatis",
        body = "Deteksi Bluetooth mobil atau headset untuk beralih ke kontrol besar.",
        detail = "Lengkap dengan tombol Play, Next, Prev kontras tinggi, kontrol lock screen, notifikasi bar, dan satu baris lirik sinkron.",
    ),
    OnboardingPage(
        title = "Mulai bersama Kyoku",
        body = "Masuk akun YouTube Music untuk rekomendasi dan playlist pribadimu.",
        detail = "Atau lanjut sebagai tamu (Guest) dengan rekomendasi populer Indonesia, pencarian, lirik, dan playlist lokal.",
    ),
)

/** Crisp vector Kyoku brand mark matching the adaptive launcher icon. */
@Composable
fun KyokuMark(size: Dp, animated: Boolean = false) {
    val phase = if (animated) {
        val inf = rememberInfiniteTransition(label = "kyokuMark")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        ).value
    } else 0f

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.085f
        val pad = w * 0.14f
        val arcSize = Size(w - pad * 2, w - pad * 2)
        val topLeft = Offset(pad, pad)

        drawArc(
            color = AuthAccent,
            startAngle = -85f,
            sweepAngle = 225f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = AuthAccentInk,
            startAngle = 165f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        val baseHeights = floatArrayOf(0.18f, 0.34f, 0.44f, 0.28f, 0.16f)
        val barW = w * 0.068f
        val gap = w * 0.036f
        val totalW = baseHeights.size * barW + (baseHeights.size - 1) * gap
        val startX = (w - totalW) / 2f
        val cy = w / 2f

        baseHeights.forEachIndexed { i, h ->
            val wave = if (animated) (0.72f + 0.28f * sin(phase + i * 0.9f)) else 1f
            val bh = w * h * wave
            val color = if (i % 2 == 0) AuthInk else AuthAccent
            drawRoundRect(
                color = color,
                topLeft = Offset(startX + i * (barW + gap), cy - bh / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
private fun OnboardingWaveVisual() {
    val inf = rememberInfiniteTransition(label = "waveVis")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    val ringSweep by inf.animateFloat(
        initialValue = 40f,
        targetValue = 320f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep",
    )

    Canvas(modifier = Modifier.size(188.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = Color(0xFF2B1219), radius = size.minDimension * 0.46f, center = c)
        drawArc(
            color = AuthAccent,
            startAngle = -90f,
            sweepAngle = ringSweep,
            useCenter = false,
            topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
            size = Size(size.width * 0.84f, size.height * 0.84f),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = AuthSurface,
            startAngle = ringSweep - 80f,
            sweepAngle = 340f - ringSweep,
            useCenter = false,
            topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
            size = Size(size.width * 0.84f, size.height * 0.84f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )

        val bars = 9
        val bw = 8.dp.toPx()
        val gap = 7.dp.toPx()
        val startX = c.x - (bars * bw + (bars - 1) * gap) / 2f
        for (i in 0 until bars) {
            val dist = abs(i - bars / 2f) / (bars / 2f)
            val amp = (1f - dist * 0.55f) * (0.45f + 0.55f * ((sin(t + i * 0.72f) + 1f) / 2f))
            val bh = size.height * 0.42f * amp
            drawRoundRect(
                color = if (i % 2 == 0) AuthInk else AuthAccentInk,
                topLeft = Offset(startX + i * (bw + gap), c.y - bh / 2f),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f),
            )
        }
    }
}

@Composable
private fun OnboardingBluetoothVisual() {
    val inf = rememberInfiniteTransition(label = "btVis")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )

    Canvas(modifier = Modifier.size(188.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = Color(0xFF2B1219), radius = size.minDimension * 0.46f, center = c)
        for (i in 0..2) {
            val p = (pulse + i * 0.33f) % 1f
            val r = size.minDimension * (0.18f + 0.32f * p)
            drawCircle(
                color = AuthAccent.copy(alpha = (1f - p) * 0.65f),
                radius = r,
                center = c,
                style = Stroke(width = 3.dp.toPx()),
            )
        }
        drawCircle(color = AuthAccent, radius = size.minDimension * 0.19f, center = c)
        // Minimal Bluetooth rune inside hub (high contrast dark ink on crimson).
        val s = size.minDimension * 0.085f
        val ink = AuthBg
        val sw = 3.5.dp.toPx()
        drawLine(ink, Offset(c.x, c.y - s * 1.45f), Offset(c.x, c.y + s * 1.45f), sw, StrokeCap.Round)
        drawLine(ink, Offset(c.x, c.y - s * 1.45f), Offset(c.x + s * 0.9f, c.y - s * 0.65f), sw, StrokeCap.Round)
        drawLine(ink, Offset(c.x + s * 0.9f, c.y - s * 0.65f), Offset(c.x - s * 0.85f, c.y + s * 0.7f), sw, StrokeCap.Round)
        drawLine(ink, Offset(c.x, c.y + s * 1.45f), Offset(c.x + s * 0.9f, c.y + s * 0.65f), sw, StrokeCap.Round)
        drawLine(ink, Offset(c.x + s * 0.9f, c.y + s * 0.65f), Offset(c.x - s * 0.85f, c.y - s * 0.7f), sw, StrokeCap.Round)
    }
}

@Composable
private fun OnboardingVinylVisual() {
    val inf = rememberInfiniteTransition(label = "vinylVis")
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "rot",
    )

    Box(modifier = Modifier.size(188.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = rot }) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color(0xFF1F1A24), radius = size.minDimension * 0.46f, center = c)
            drawCircle(color = Color(0xFF332B3B), radius = size.minDimension * 0.37f, center = c, style = Stroke(2.dp.toPx()))
            drawCircle(color = Color(0xFF332B3B), radius = size.minDimension * 0.29f, center = c, style = Stroke(2.dp.toPx()))
            drawArc(
                color = AuthAccent.copy(alpha = 0.7f),
                startAngle = 20f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
                size = Size(size.width * 0.84f, size.height * 0.84f),
                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = AuthAccentInk.copy(alpha = 0.55f),
                startAngle = 200f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
                size = Size(size.width * 0.72f, size.height * 0.72f),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Box(
            modifier = Modifier.size(86.dp).clip(CircleShape).background(AuthBg),
            contentAlignment = Alignment.Center,
        ) {
            KyokuMark(size = 66.dp, animated = true)
        }
    }
}

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.88f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        scale.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        delay(480L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1118), AuthBg, AuthBg)))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.alpha(alpha.value).scale(scale.value),
        ) {
            KyokuMark(size = 96.dp, animated = true)
            Spacer(Modifier.height(16.dp))
            Text("Kyoku", color = AuthInk, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(4.dp))
            Text("Audio-only Opus • Ringan & Hemat Kuota", color = AuthMuted, fontSize = 13.sp)
        }
    }
}

@Composable
fun OnboardingScreen(
    errorMessage: String?,
    onLoginWithGoogle: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGES.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == ONBOARDING_PAGES.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1118), AuthBg, AuthBg)))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KyokuMark(size = 32.dp)
                Spacer(Modifier.width(8.dp))
                Text("Kyoku", color = AuthInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            if (!isLastPage) {
                TextButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(ONBOARDING_PAGES.lastIndex) } },
                ) { Text("Lewati", color = AuthMuted, fontSize = 14.sp) }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { index ->
            val page = ONBOARDING_PAGES[index]
            val offset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
            val absOff = abs(offset)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 1f - (absOff * 0.45f)
                        scaleX = 1f - (absOff * 0.08f)
                        scaleY = 1f - (absOff * 0.08f)
                        translationX = offset * 36f
                    }
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(52.dp))
                Box(modifier = Modifier.size(188.dp), contentAlignment = Alignment.Center) {
                    when (index) {
                        0 -> OnboardingWaveVisual()
                        1 -> OnboardingBluetoothVisual()
                        else -> OnboardingVinylVisual()
                    }
                }
                Spacer(Modifier.height(34.dp))
                Text(
                    page.title,
                    color = AuthInk,
                    fontSize = 25.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    page.body,
                    color = AuthInk,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    page.detail,
                    color = AuthMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                if (index == ONBOARDING_PAGES.lastIndex && !errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(errorMessage, color = AuthAccentInk, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Fixed-position page indicator above a fixed-height CTA slot so all 3 pages stay locked.
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(ONBOARDING_PAGES.size) { i ->
                    val active = i == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (active) 24.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) AuthAccent else AuthSurface),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().height(152.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
            ) {
                if (isLastPage) {
                    Button(
                        onClick = onLoginWithGoogle,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AuthAccent, contentColor = AuthBg),
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Masuk dengan YouTube Music", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onContinueAsGuest,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.PersonOutline, contentDescription = null, tint = AuthInk, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lanjut sebagai Tamu (Guest)", fontSize = 15.sp, color = AuthInk)
                    }
                    Text(
                        "Cookie sesi disimpan terenkripsi lokal (Android Keystore).",
                        color = AuthMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Button(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AuthAccent, contentColor = AuthBg),
                    ) { Text("Lanjut", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    TextButton(
                        onClick = onContinueAsGuest,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Masuk sebagai Tamu sekarang", color = AuthMuted, fontSize = 13.sp) }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleWebViewLoginScreen(
    onCookieCaptured: (String) -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthBg)
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AuthSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup halaman login", tint = AuthInk)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Masuk YouTube Music", color = AuthInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("accounts.google.com", color = AuthMuted, fontSize = 11.sp)
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val target = url.orEmpty()
                            if (target.contains("music.youtube.com")) {
                                val cookie = CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
                                if (cookie.contains("SAPISID=") || cookie.contains("__Secure-3PAPISID=")) {
                                    onCookieCaptured(cookie)
                                }
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean = false
                    }
                    loadUrl(GOOGLE_LOGIN_URL)
                }
            },
        )
    }
}
