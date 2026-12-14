package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Candidate
import com.example.data.model.VoterProfile
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaCardDark
import com.example.ui.theme.GalaChampagne
import com.example.ui.theme.GalaElevatedDark
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GalaGoldDark
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors
import com.example.ui.viewmodel.ConfettiBurst
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GalaCrownBadgeIcon(
    modifier: Modifier = Modifier,
    tint: Color = GalaGold,
    contentDescription: String? = "Administrateur"
) {
    val descModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = descModifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val crownPath = Path().apply {
            moveTo(w * 0.12f, h * 0.76f)
            lineTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.31f, h * 0.52f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.69f, h * 0.52f)
            lineTo(w * 0.92f, h * 0.30f)
            lineTo(w * 0.88f, h * 0.76f)
            close()
        }
        drawPath(path = crownPath, color = tint)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.80f),
            size = Size(w * 0.76f, h * 0.11f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        drawCircle(color = tint, radius = w * 0.068f, center = Offset(w * 0.09f, h * 0.27f))
        drawCircle(color = tint, radius = w * 0.078f, center = Offset(w * 0.50f, h * 0.15f))
        drawCircle(color = tint, radius = w * 0.068f, center = Offset(w * 0.91f, h * 0.27f))
    }
}

@Composable
fun VoterAvatarBadge(
    voterName: String,
    profile: VoterProfile,
    size: Dp = 36.dp,
    fontSize: TextUnit = 14.sp,
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val avatar = profile.avatar
    val initial = voterName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val bitmap = remember(avatar) { decodeBase64DataUrl(avatar) }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(GoldGradientBrush)
                .border(
                    width = if (isAdmin) 1.5.dp else 1.dp,
                    color = if (isAdmin) GalaChampagne else GalaGold.copy(alpha = 0.6f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = voterName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                !avatar.isNullOrBlank() && avatar.startsWith("http") -> AsyncImage(
                    model = avatar,
                    contentDescription = voterName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                else -> Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = fontSize,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = GalaBgDark
                )
            }
        }

        if (isAdmin) {
            val badgeSize = (size * 0.44f).coerceIn(13.dp, 26.dp)
            val iconSize = (badgeSize * 0.68f).coerceIn(9.dp, 18.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(GalaBgDark)
                    .border(1.dp, GalaGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                GalaCrownBadgeIcon(
                    tint = GalaGold,
                    contentDescription = "Couronne administrateur",
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
fun CandidatePortrait(
    candidate: Candidate,
    width: Dp,
    height: Dp,
    initialsFontSize: TextUnit = 16.sp,
    enableZoom: Boolean = false,
    onZoomClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val gala = LocalGalaColors.current
    val initials = remember(candidate.region) {
        candidate.region.replace(Regex("^Miss\\s+", RegexOption.IGNORE_CASE), "")
            .take(2)
            .uppercase()
            .ifBlank { "MF" }
    }
    val bitmap = remember(candidate.photo) { decodeBase64DataUrl(candidate.photo) }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(GalaElevatedDark, GalaBgDark)
                )
            )
            .border(1.dp, GalaGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .then(
                if (enableZoom && onZoomClick != null) {
                    Modifier.clickable(onClick = onZoomClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = candidate.region,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            candidate.photo.startsWith("http", ignoreCase = true) -> AsyncImage(
                model = candidate.photo,
                contentDescription = candidate.region,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            else -> Text(
                text = initials,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = initialsFontSize,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = gala.gold
            )
        }

        if (enableZoom) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "Zoom portrait",
                    tint = GalaChampagne,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

private fun decodeBase64DataUrl(dataUrl: String?): android.graphics.Bitmap? {
    if (dataUrl.isNullOrBlank() || !dataUrl.startsWith("data:image")) return null
    return try {
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx < 0) return null
        val bytes = Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

private data class ConfettiParticle(
    val angle: Float,
    val speed: Float,
    val radius: Float,
    val color: Color,
    val spin: Float
)

@Composable
fun ConfettiOverlay(burst: ConfettiBurst?) {
    if (burst == null) return
    val progress = remember(burst.id) { Animatable(0f) }
    val particles = remember(burst.id) {
        val count = if (burst.big) 110 else 45
        val palette = listOf(GalaGold, GalaChampagne, Color.White, GalaGoldDark)
        List(count) {
            ConfettiParticle(
                angle = Random.nextFloat() * 360f,
                speed = 250f + Random.nextFloat() * (if (burst.big) 950f else 550f),
                radius = 5f + Random.nextFloat() * 7f,
                color = palette.random(),
                spin = Random.nextFloat() * 12f
            )
        }
    }

    LaunchedEffect(burst.id) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1900, easing = LinearEasing))
    }

    if (progress.value < 1f) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progress.value
            val originX = size.width / 2f
            val originY = size.height * 0.55f
            val alpha = (1f - t).coerceIn(0f, 1f)

            particles.forEach { p ->
                val rad = Math.toRadians(p.angle.toDouble())
                val vx = cos(rad).toFloat() * p.speed
                val vy = sin(rad).toFloat() * p.speed - 360f
                val x = originX + vx * t
                val y = originY + vy * t + 720f * t * t
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = p.radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}
