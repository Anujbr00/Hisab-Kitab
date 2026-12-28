package com.example.ui.theme

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.AppCurrency
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CurrencyConfig
import java.util.Locale

@Immutable
data class HisabColors(
    val isDark: Boolean,
    val bg: Color,
    val elevated: Color,
    val card: Color,
    val card2: Color,
    val card3: Color,
    val text: Color,
    val textMuted: Color,
    val textPending: Color,
    val border: Color,
    val borderStrong: Color,
    val navBg: Color,
    val primaryButtonBg: Color,
    val primaryButtonFg: Color,
    val blue: Color = VerifiedBlue,
    val blueSoft: Color = VerifiedBlueSoft,
    val green: Color = PositiveGreen,
    val greenSoft: Color = PositiveGreenSoft,
    val red: Color = NegativeRed,
    val redSoft: Color = NegativeRedSoft,
    val amber: Color = AccentAmber,
    val orange: Color = GroupOrange
)

private val DarkHisabColors = HisabColors(
    isDark = true,
    bg = BlackBg,
    elevated = ElevatedDark,
    card = CardDark,
    card2 = Card2Dark,
    card3 = Card3Dark,
    text = TextDark,
    textMuted = TextMutedDark,
    textPending = TextPendingDark,
    border = BorderDark,
    borderStrong = BorderStrongDark,
    navBg = NavBgDark,
    primaryButtonBg = Color.White,
    primaryButtonFg = Color.Black
)

private val LightHisabColors = HisabColors(
    isDark = false,
    bg = LightBg,
    elevated = ElevatedLight,
    card = CardLight,
    card2 = Card2Light,
    card3 = Card3Light,
    text = TextLight,
    textMuted = TextMutedLight,
    textPending = TextPendingLight,
    border = BorderLight,
    borderStrong = BorderStrongLight,
    navBg = NavBgLight,
    primaryButtonBg = Color(0xFF111114),
    primaryButtonFg = Color.White,
    green = Color(0xFF1F9D42),
    greenSoft = Color(0x1F1F9D42),
    red = Color(0xFFE03127),
    redSoft = Color(0x1FE03127)
)

val LocalHisabColors = staticCompositionLocalOf { DarkHisabColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    secondary = Card2Dark,
    onSecondary = TextDark,
    tertiary = VerifiedBlue,
    background = BlackBg,
    onBackground = TextDark,
    surface = CardDark,
    onSurface = TextDark,
    surfaceVariant = Card2Dark,
    onSurfaceVariant = TextMutedDark,
    outline = BorderStrongDark,
    error = NegativeRed,
    onError = Color.White
)

private val LightMaterialScheme = lightColorScheme(
    primary = Color(0xFF111114),
    onPrimary = Color.White,
    secondary = Card2Light,
    onSecondary = TextLight,
    tertiary = VerifiedBlue,
    background = LightBg,
    onBackground = TextLight,
    surface = CardLight,
    onSurface = TextLight,
    surfaceVariant = Card2Light,
    onSurfaceVariant = TextMutedLight,
    outline = BorderStrongLight,
    error = Color(0xFFE03127),
    onError = Color.White
)

object HisabTheme {
    val colors: HisabColors
        @Composable get() = LocalHisabColors.current
}

val LocalHostActivity = staticCompositionLocalOf<androidx.fragment.app.FragmentActivity?> { null }
val LocalAppCurrency = staticCompositionLocalOf { AppCurrency.INR }

@Composable
fun HisabKitabTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    appCurrency: AppCurrency = AppCurrency.INR,
    content: @Composable () -> Unit
) {
    CurrencyConfig.current = appCurrency
    val useDark = when (themeMode) {
        AppThemeMode.AUTO -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val customColors = if (useDark) DarkHisabColors else LightHisabColors
    val materialScheme = if (useDark) DarkMaterialScheme else LightMaterialScheme

    val baseContext = LocalContext.current
    val hostActivity = remember(baseContext) {
        var ctx: android.content.Context? = baseContext
        while (ctx is android.content.ContextWrapper) {
            if (ctx is androidx.fragment.app.FragmentActivity) break
            ctx = ctx.baseContext
        }
        ctx as? androidx.fragment.app.FragmentActivity
    }
    val localizedContext = remember(baseContext, appLanguage) {
        val locale = Locale.Builder().setLanguage(appLanguage.code).build()
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        val resContext = baseContext.createConfigurationContext(config)
        object : android.content.ContextWrapper(baseContext) {
            override fun getResources(): android.content.res.Resources = resContext.resources
            override fun getAssets(): android.content.res.AssetManager = resContext.assets
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (hostActivity ?: (view.context as? Activity))?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    val baseProviders = buildList {
        add(LocalHisabColors provides customColors)
        add(LocalHostActivity provides hostActivity)
        add(LocalContext provides localizedContext)
        add(LocalAppCurrency provides appCurrency)
        if (hostActivity != null) {
            add(androidx.activity.compose.LocalActivityResultRegistryOwner provides hostActivity)
        }
    }.toTypedArray()

    CompositionLocalProvider(*baseProviders) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = Typography,
            content = content
        )
    }
}
