package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AvatarStorage
import com.example.data.PersonEntity
import com.example.data.normalizeAvatarPreset
import com.example.data.profilePresetForName
import com.example.ui.theme.HisabTheme

/** Maps each generated portrait preset ID to its bundled `res/drawable` resource. */
@DrawableRes
fun avatarDrawableForPreset(presetId: String): Int {
    return when (normalizeAvatarPreset(presetId)) {
        "male_01" -> R.drawable.img_avatar_male_01
        "male_02" -> R.drawable.img_avatar_male_02
        "male_03" -> R.drawable.img_avatar_male_03
        "male_04" -> R.drawable.img_avatar_male_04
        "male_05" -> R.drawable.img_avatar_male_05
        "male_06" -> R.drawable.img_avatar_male_06
        "male_07" -> R.drawable.img_avatar_male_07
        "male_08" -> R.drawable.img_avatar_male_08
        "male_09" -> R.drawable.img_avatar_male_09
        "male_10" -> R.drawable.img_avatar_male_10
        "male_11" -> R.drawable.img_avatar_male_11
        "male_12" -> R.drawable.img_avatar_male_12
        "male_13" -> R.drawable.img_avatar_male_13
        "male_14" -> R.drawable.img_avatar_male_14
        "male_15" -> R.drawable.img_avatar_male_15
        "female_01" -> R.drawable.img_avatar_female_01
        "female_02" -> R.drawable.img_avatar_female_02
        "female_03" -> R.drawable.img_avatar_female_03
        "female_04" -> R.drawable.img_avatar_female_04
        "female_05" -> R.drawable.img_avatar_female_05
        "female_06" -> R.drawable.img_avatar_female_06
        "female_07" -> R.drawable.img_avatar_female_07
        "female_08" -> R.drawable.img_avatar_female_08
        "female_09" -> R.drawable.img_avatar_female_09
        "female_10" -> R.drawable.img_avatar_female_10
        "female_11" -> R.drawable.img_avatar_female_11
        "female_12" -> R.drawable.img_avatar_female_12
        "female_13" -> R.drawable.img_avatar_female_13
        "female_14" -> R.drawable.img_avatar_female_14
        "female_15" -> R.drawable.img_avatar_female_15
        else -> R.drawable.img_avatar_male_01
    }
}

private fun isRemoteAvatarUrl(value: String): Boolean =
    value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)

/**
 * Renders a person's avatar cleanly:
 * - Verified app users display their synced profile photo URL or synced avatar preset
 *   (`profileAvatarKey`), or a crisp monogram initial with a blue verified ring when
 *   no profile picture has been synced yet. Never shows a random mismatched portrait.
 * - Non-app users display their custom picked photo, chosen portrait avatar, or a soft
 *   gradient monogram initial.
 */
@Composable
fun PersonAvatar(
    person: PersonEntity,
    size: Dp = 42.dp,
    showVerifiedBadge: Boolean = false,
    showEditBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val syncedKey = person.profileAvatarKey.trim()
    val effectiveUrl = if (person.verified && isRemoteAvatarUrl(syncedKey)) syncedKey else ""
    val effectivePreset = if (person.verified) {
        if (effectiveUrl.isNotBlank()) "" else syncedKey
    } else {
        person.avatarPreset
    }
    val effectivePhotoPath = if (person.verified) "" else person.avatarPhotoPath

    ProfileAvatar(
        name = person.name,
        avatarPreset = effectivePreset,
        avatarPhotoPath = effectivePhotoPath,
        avatarUrl = effectiveUrl,
        size = size,
        showVerifiedRing = person.verified,
        showVerifiedBadge = showVerifiedBadge && person.verified,
        showEditBadge = showEditBadge && !person.verified,
        modifier = modifier
    )
}

/** Generic avatar renderer used for both the app user (Settings/Home) and contacts. */
@Composable
fun ProfileAvatar(
    name: String,
    avatarPreset: String = "",
    avatarPhotoPath: String = "",
    avatarUrl: String = "",
    size: Dp = 42.dp,
    showVerifiedRing: Boolean = false,
    showVerifiedBadge: Boolean = false,
    showEditBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val bitmap = remember(avatarPhotoPath) {
        if (avatarPhotoPath.isNotBlank()) AvatarStorage.loadBitmap(avatarPhotoPath) else null
    }

    val ringColor = if (showVerifiedRing) Color(0xFF3B82F6) else colors.border
    val ringWidth = if (showVerifiedRing) 2.dp else 1.dp

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringWidth, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "$name profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                avatarUrl.isNotBlank() && isRemoteAvatarUrl(avatarUrl) -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MonogramAvatar(name = name, size = size)
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "$name profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                avatarPreset.isNotBlank() -> {
                    PresetAvatarGraphic(
                        presetId = avatarPreset,
                        size = size,
                        contentDescription = "$name avatar",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    MonogramAvatar(name = name, size = size)
                }
            }
        }

        if (showEditBadge) {
            val badgeSize = (size * 0.34f).coerceIn(18.dp, 26.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(colors.card2)
                    .border(1.5.dp, colors.bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = "Change avatar",
                    tint = colors.text,
                    modifier = Modifier.size(badgeSize * 0.56f)
                )
            }
        } else if (showVerifiedBadge) {
            val badgeSize = (size * 0.32f).coerceIn(14.dp, 22.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(Color(0xFF3B82F6))
                    .border(1.5.dp, colors.bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Verified app user",
                    tint = Color.White,
                    modifier = Modifier.size(badgeSize * 0.62f)
                )
            }
        }
    }
}

@Composable
private fun MonogramAvatar(name: String, size: Dp) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val palette = remember(name) { monogramGradientFor(name) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

private fun monogramGradientFor(name: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF6366F1), Color(0xFF4338CA)),
        listOf(Color(0xFFEC4899), Color(0xFFBE185D)),
        listOf(Color(0xFF14B8A6), Color(0xFF0F766E)),
        listOf(Color(0xFFF97316), Color(0xFFC2410C)),
        listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
        listOf(Color(0xFF06B6D4), Color(0xFF0E7490))
    )
    val idx = (name.trim().lowercase().hashCode() and Int.MAX_VALUE) % palettes.size
    return palettes[idx]
}

/** Loads the generated 3D human portrait avatar asynchronously via Coil 2. */
@Composable
fun PresetAvatarGraphic(
    presetId: String,
    size: Dp,
    contentDescription: String = "Profile avatar",
    modifier: Modifier = Modifier
) {
    val resId = remember(presetId) { avatarDrawableForPreset(presetId) }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }

    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size)
    )
}
