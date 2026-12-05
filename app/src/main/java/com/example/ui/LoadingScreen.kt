package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private data class LoadingSlide(
    val drawableRes: Int,
    val title: String,
    val tipHeadline: String,
    val tipBody: String,
    val accentColor: Color
)

private data class EmberSpec(
    val baseX: Float,
    val baseY: Float,
    val speedY: Float,
    val driftX: Float,
    val radius: Float,
    val colorIndex: Int
)

private val emberParticles = List(26) { i ->
    EmberSpec(
        baseX = ((i * 73 + 19) % 100) / 100f,
        baseY = ((i * 41 + 7) % 100) / 100f,
        speedY = 0.08f + (i % 5) * 0.035f,
        driftX = (((i % 7) - 3) * 0.018f),
        radius = 2.5f + (i % 4) * 1.8f,
        colorIndex = i % 3
    )
}

private val loadingSlides = listOf(
    LoadingSlide(
        drawableRes = R.drawable.img_loading_charles_1796415220993,
        title = "CHARLES • DOWNTOWN SECTOR",
        tipHeadline = "PROTAGONIST INTEL",
        tipBody = "Use the right-side camera touch zone to scan boulevards, talk with story brokers, or swap into your Crimson Hooded outfit in Inventory.",
        accentColor = CrimsonPrimary
    ),
    LoadingSlide(
        drawableRes = R.drawable.img_loading_sea_harbor_1796415222890,
        title = "HARBOR SEA • COASTAL PIERS",
        tipHeadline = "OCEANFRONT & BOARDWALK CRATES",
        tipBody = "Explore the southern timber Harbor Piers overlooking the open sea to scoop up glowing supply crates and armor refills.",
        accentColor = NeonCyan
    ),
    LoadingSlide(
        drawableRes = R.drawable.img_loading_redwood_hood_1796415224411,
        title = "WEST SIDE HOODS • STREET TURF",
        tipHeadline = "LIVING NEIGHBORHOODS",
        tipBody = "Brick apartment blocks, lit corner diners, heavy cross-traffic, and local citizens follow full 24-hour daily schedules.",
        accentColor = ElectricAmber
    ),
    LoadingSlide(
        drawableRes = R.drawable.img_loading_speedway_1796415224161,
        title = "DESERT SPEEDWAY • APEX CIRCUIT",
        tipHeadline = "HIGH-SPEED STUNT PHYSICS",
        tipBody = "Pair Slick Tires with the Apex V12 and hit Nitro just before launching off desert ramps for massive stunt combos.",
        accentColor = ElectricAmber
    ),
    LoadingSlide(
        drawableRes = R.drawable.img_loading_docks_1796412985276,
        title = "VIPER'S DOCKSIDE TUNERS",
        tipHeadline = "MODULAR CAR WORKSHOP",
        tipBody = "Swap chassis, twin-turbo engines, drift tires, and live suspension stiffness anytime at Harbor Docks or Downtown Customs.",
        accentColor = NeonCyan
    ),
    LoadingSlide(
        drawableRes = R.drawable.img_revenge_city_hero_1796411438348,
        title = "REVENGE CITY • 24H ATMOSPHERE",
        tipHeadline = "DYNAMIC WEATHER & AUDIO",
        tipBody = "Sunrise, golden dusk, wet neon night streets, live car engine growls, footsteps, and voice-acted NPCs react to every move.",
        accentColor = CrimsonPrimary
    )
)

@Composable
fun LoadingScreen(
    destinationLabel: String,
    onLoadingComplete: () -> Unit,
    onCancelToTitle: () -> Unit
) {
    BackHandler { onCancelToTitle() }

    var progress by remember { mutableFloatStateOf(0f) }
    var slideIndex by remember { mutableIntStateOf(0) }
    val cutFlash = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        val totalMs = 5400L
        val stepMs = 36L
        val steps = (totalMs / stepMs).toInt()
        for (i in 1..steps) {
            delay(stepMs)
            val p = i.toFloat() / steps.toFloat()
            progress = p
            slideIndex = ((p * loadingSlides.size).toInt()).coerceIn(0, loadingSlides.lastIndex)
        }
        delay(220L)
        onLoadingComplete()
    }

    // Trigger crisp camera-shutter flash & lens pop whenever artwork slide changes
    LaunchedEffect(slideIndex) {
        cutFlash.snapTo(0.45f)
        cutFlash.animateTo(0f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }

    val slide = loadingSlides[slideIndex]
    val smoothProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 110, easing = LinearEasing),
        label = "smoothProgress"
    )

    val infinite = rememberInfiniteTransition(label = "cinemaFx")
    val zoom by infinite.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.17f,
        animationSpec = infiniteRepeatable(
            animation = tween(7200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom"
    )
    val panX by infinite.animateFloat(
        initialValue = -22f,
        targetValue = 22f,
        animationSpec = infiniteRepeatable(
            animation = tween(8200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panX"
    )
    val panY by infinite.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(6400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panY"
    )
    val tiltDeg by infinite.animateFloat(
        initialValue = -0.65f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(7800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tilt"
    )
    val sweepNorm by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val emberTime by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ember"
    )
    val pulseGlow by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val pct = (smoothProgress * 100f).toInt().coerceIn(0, 100)
    val statusLine = when {
        pct < 20 -> "Streaming Downtown Palm Boulevards..."
        pct < 40 -> "Filling Coastal Harbor Sea & Marina Piers..."
        pct < 60 -> "Waking Up Neighborhoods & Daily NPCs..."
        pct < 80 -> "Spawning Heavy Avenue Traffic & Physics..."
        else -> "Syncing Sun, Dusk & Synthwave Audio..."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Parallax Zooming & Tilting GTA-Style Artwork Transition
        AnimatedContent(
            targetState = slide,
            transitionSpec = {
                (fadeIn(tween(520)) + scaleIn(initialScale = 1.08f, animationSpec = tween(580, easing = FastOutSlowInEasing)))
                    .togetherWith(fadeOut(tween(420)))
            },
            label = "artworkCut"
        ) { current ->
            val dirSign = if (loadingSlides.indexOf(current) % 2 == 0) 1f else -1f
            Image(
                painter = painterResource(id = current.drawableRes),
                contentDescription = current.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX * dirSign
                        translationY = panY * -dirSign
                        rotationZ = tiltDeg * dirSign
                    }
            )
        }

        // 2. Cinematic Anamorphic Neon Vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBg.copy(alpha = 0.72f),
                        0.18f to ObsidianBg.copy(alpha = 0.14f),
                        0.62f to Color.Transparent,
                        1.0f to ObsidianBg.copy(alpha = 0.96f)
                    )
                )
        )

        // 3. Drifting Neon Bokeh Embers, Light Sweep & HUD Corner Reticles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Diagonal cinema light sweep
            val sweepX = (sweepNorm * 1.5f - 0.25f) * w
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        slide.accentColor.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    start = Offset(sweepX - 180f, 0f),
                    end = Offset(sweepX + 180f, h)
                )
            )

            // Floating neon bokeh sparks
            for (e in emberParticles) {
                val px = ((e.baseX + emberTime * e.driftX + 10f) % 1f) * w
                val py = (1f - ((e.baseY + emberTime * e.speedY) % 1f)) * h
                val col = when (e.colorIndex) {
                    0 -> NeonCyan
                    1 -> ElectricAmber
                    else -> CrimsonPrimary
                }
                val alpha = (0.28f + 0.35f * sin((emberTime * 2.5f + e.baseX * 12f).toDouble()).toFloat())
                    .coerceIn(0.08f, 0.72f)
                drawCircle(col.copy(alpha = alpha * 0.35f), e.radius * 2.4f, Offset(px, py))
                drawCircle(col.copy(alpha = alpha), e.radius, Offset(px, py))
            }

            // Camera-cut flash
            if (cutFlash.value > 0.005f) {
                drawRect(Color.White.copy(alpha = cutFlash.value))
            }
        }

        // 4. Foreground HUD Overlay (Edge-to-Edge Safe Insets)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            // Top-Left: Chapter Pill, Animated Chapter Title & Segmented Slide Bars
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = CrimsonPrimary,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "REVENGE CITY  •  STORY MODE",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        loadingSlides.forEachIndexed { idx, s ->
                            val active = idx == slideIndex
                            val passed = idx < slideIndex
                            Box(
                                modifier = Modifier
                                    .width(if (active) 24.dp else 10.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            active -> s.accentColor
                                            passed -> Color.White.copy(alpha = 0.7f)
                                            else -> Color.White.copy(alpha = 0.22f)
                                        }
                                    )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                AnimatedContent(
                    targetState = slide.title,
                    transitionSpec = {
                        (slideInVertically(tween(340)) { it / 2 } + fadeIn(tween(340)))
                            .togetherWith(slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(240)))
                    },
                    label = "titleAnim"
                ) { titleText ->
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ElectricAmber
                    )
                }
            }

            // Top-Right: Glowing Skip / Enter Early CTA
            if (pct >= 18) {
                OutlinedButton(
                    onClick = onLoadingComplete,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ObsidianBg.copy(alpha = 0.78f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(48.dp)
                        .border(1.5.dp, ElectricAmber.copy(alpha = 0.45f + pulseGlow * 0.45f), RoundedCornerShape(24.dp))
                        .testTag("loading_enter_button")
                ) {
                    Text("ENTER CITY", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Enter City", tint = ElectricAmber)
                }
            }

            // Bottom Row: Animated Tactical Intel Card (Left) + Dual-Ring Neon Telemetry Loader (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .border(1.dp, slide.accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(slide.accentColor.copy(alpha = 0.6f + pulseGlow * 0.4f))
                        )
                        Spacer(Modifier.width(12.dp))
                        AnimatedContent(
                            targetState = slide,
                            transitionSpec = {
                                (slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(320)))
                                    .togetherWith(fadeOut(tween(200)))
                            },
                            label = "tipAnim"
                        ) { tipSlide ->
                            Column {
                                Text(
                                    text = tipSlide.tipHeadline,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricAmber
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tipSlide.tipBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(18.dp))

                // Bottom-Right: Custom Animated Dual-Ring Turbine Spinner & Shimmer Gradient Progress Bar
                Surface(
                    color = ObsidianBg.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .width(325.dp)
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                    val rOuter = size.minDimension * 0.44f
                                    val rInner = size.minDimension * 0.28f

                                    // Background tracks
                                    drawCircle(Color.White.copy(alpha = 0.14f), rOuter, c, style = Stroke(3.dp.toPx()))
                                    drawCircle(NeonCyan.copy(alpha = 0.18f), rInner, c, style = Stroke(2.dp.toPx()))

                                    // Progress arc
                                    drawArc(
                                        color = ElectricAmber,
                                        startAngle = -90f,
                                        sweepAngle = 360f * smoothProgress,
                                        useCenter = false,
                                        topLeft = Offset(c.x - rOuter, c.y - rOuter),
                                        size = Size(rOuter * 2f, rOuter * 2f),
                                        style = Stroke(3.4.dp.toPx(), cap = StrokeCap.Round)
                                    )

                                    // Fast spinning outer accent arc
                                    drawArc(
                                        color = CrimsonPrimary,
                                        startAngle = spinDeg,
                                        sweepAngle = 72f,
                                        useCenter = false,
                                        topLeft = Offset(c.x - rOuter, c.y - rOuter),
                                        size = Size(rOuter * 2f, rOuter * 2f),
                                        style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
                                    )

                                    // Counter-rotating inner cyan arc + pulsing core dot
                                    drawArc(
                                        color = NeonCyan,
                                        startAngle = -spinDeg * 1.4f,
                                        sweepAngle = 110f,
                                        useCenter = false,
                                        topLeft = Offset(c.x - rInner, c.y - rInner),
                                        size = Size(rInner * 2f, rInner * 2f),
                                        style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    val rad = Math.toRadians(spinDeg.toDouble()).toFloat()
                                    drawLine(
                                        color = NeonCyan.copy(alpha = 0.7f),
                                        start = c,
                                        end = Offset(c.x + cos(rad) * rInner, c.y + sin(rad) * rInner),
                                        strokeWidth = 1.6.dp.toPx()
                                    )
                                    drawCircle(ElectricAmber.copy(alpha = pulseGlow), 3.dp.toPx(), c)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LOADING ${destinationLabel.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricAmber,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Animated Multi-Color Gradient Progress Track + Gliding Shimmer Highlight
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(smoothProgress.coerceIn(0.02f, 1f))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(CrimsonPrimary, ElectricAmber, NeonCyan)
                                        )
                                    )
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val barW = size.width * smoothProgress.coerceIn(0f, 1f)
                                if (barW > 12f) {
                                    val glintX = (sweepNorm * (barW + 48f)) - 24f
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = 0.65f),
                                                Color.Transparent
                                            ),
                                            startX = glintX - 22f,
                                            endX = glintX + 22f
                                        ),
                                        size = Size(barW, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
