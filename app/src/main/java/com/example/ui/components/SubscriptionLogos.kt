package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HisabTheme

data class PopularSubscription(
    val id: String,
    val name: String,
    val shortName: String,
    val defaultAmount: Double,
    val cycle: String, // "monthly", "quarterly", "yearly"
    val matchKeys: List<String>
) {
    val cycleSuffix: String
        get() = when (cycle) {
            "yearly" -> "/yr"
            "quarterly" -> "/qtr"
            else -> "/mo"
        }
}

val PopularSubscriptions: List<PopularSubscription> = listOf(
    PopularSubscription("netflix", "Netflix", "Netflix", 199.0, "monthly", listOf("netflix")),
    PopularSubscription("spotify", "Spotify", "Spotify", 119.0, "monthly", listOf("spotify")),
    PopularSubscription("youtube", "YouTube Premium", "YouTube", 149.0, "monthly", listOf("youtube", "yt premium")),
    PopularSubscription("prime", "Amazon Prime", "Prime", 1499.0, "yearly", listOf("amazon prime", "prime")),
    PopularSubscription("hotstar", "JioHotstar", "Hotstar", 299.0, "quarterly", listOf("hotstar", "jiohotstar", "disney")),
    PopularSubscription("icloud", "iCloud+", "iCloud+", 75.0, "monthly", listOf("icloud")),
    PopularSubscription("google_one", "Google One", "Google 1", 130.0, "monthly", listOf("google one", "google 1")),
    PopularSubscription("chatgpt", "ChatGPT Plus", "ChatGPT", 1999.0, "monthly", listOf("chatgpt", "openai")),
    PopularSubscription("apple_music", "Apple Music", "Music", 99.0, "monthly", listOf("apple music")),
    PopularSubscription("swiggy", "Swiggy One", "Swiggy", 149.0, "quarterly", listOf("swiggy")),
    PopularSubscription("zomato", "Zomato Gold", "Zomato", 99.0, "quarterly", listOf("zomato")),
    PopularSubscription("playstation", "PlayStation Plus", "PS Plus", 499.0, "monthly", listOf("playstation", "ps plus", "psn"))
)

fun matchSubscriptionId(name: String): String? {
    val normalized = name.trim().lowercase()
    if (normalized.isEmpty()) return null
    return PopularSubscriptions.firstOrNull { preset ->
        preset.matchKeys.any { key -> normalized.contains(key) }
    }?.id
}

/**
 * Renders a crisp, DPI-independent logo badge for popular subscriptions,
 * falling back to a tinted monogram for custom subscription names.
 */
@Composable
fun SubscriptionLogoBadge(
    name: String,
    size: Dp = 40.dp,
    presetId: String? = null,
    modifier: Modifier = Modifier
) {
    val id = presetId ?: matchSubscriptionId(name)
    val shape = RoundedCornerShape(size * 0.28f)
    val colors = HisabTheme.colors

    when (id) {
        "netflix" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF141414)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "N",
                color = Color(0xFFE50914),
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.56f).sp
            )
        }

        "spotify" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF1DB954)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.22f)) {
                val w = this.size.width
                val h = this.size.height
                val stroke = w * 0.14f
                listOf(
                    Triple(0.28f, 0.90f, 0.16f),
                    Triple(0.54f, 0.80f, 0.12f),
                    Triple(0.78f, 0.68f, 0.08f)
                ).forEach { (yFrac, widthFrac, bend) ->
                    val y = h * yFrac
                    val startX = w * ((1f - widthFrac) / 2f)
                    val endX = w - startX
                    val path = Path().apply {
                        moveTo(startX, y)
                        quadraticTo(w * 0.5f, y - h * bend, endX, y + h * 0.04f)
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF121212),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }

        "youtube" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFFFF0000)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.62f)
            )
        }

        "prime" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF00A8E1)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
                val w = this.size.width
                val h = this.size.height
                val smile = Path().apply {
                    moveTo(w * 0.12f, h * 0.62f)
                    quadraticTo(w * 0.5f, h * 0.90f, w * 0.86f, h * 0.58f)
                }
                drawPath(
                    path = smile,
                    color = Color.White,
                    style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "P",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.42f).sp,
                modifier = Modifier.padding(bottom = size * 0.12f)
            )
        }

        "hotstar" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0C5EE8), Color(0xFFE11D74))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        }

        "icloud" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF5AC8FA), Color(0xFF2B8BF4))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Cloud,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.56f)
            )
        }

        "google_one" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
                val stroke = size.toPx() * 0.11f
                val inset = stroke / 2f
                val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
                val tl = Offset(inset, inset)
                drawArc(Color(0xFF4285F4), -90f, 95f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(Color(0xFF34A853), 10f, 90f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(Color(0xFFFBBC05), 105f, 80f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(Color(0xFFEA4335), 190f, 75f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(
                text = "1",
                color = Color(0xFF202124),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp
            )
        }

        "chatgpt" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF10A37F)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        }

        "apple_music" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFFC5C7D), Color(0xFFFA233B))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f)
            )
        }

        "swiggy" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFFFC8019)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "S",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.52f).sp
            )
        }

        "zomato" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFFE23744)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Z",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.50f).sp
            )
        }

        "playstation" -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF003791)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SportsEsports,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f)
            )
        }

        else -> {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(colors.amber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = colors.amber,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.44f).sp
                )
            }
        }
    }
}

@Composable
fun EmiLogoBadge(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(colors.blueSoft),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.AccountBalance,
            contentDescription = null,
            tint = colors.blue,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}
