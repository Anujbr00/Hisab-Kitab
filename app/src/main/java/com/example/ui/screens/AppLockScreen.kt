package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.res.dimensionResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.AppLockSecurity
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

fun isBiometricAvailable(activity: FragmentActivity?): Boolean {
    if (activity == null) return false
    val mgr = BiometricManager.from(activity)
    return mgr.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
    ) == BiometricManager.BIOMETRIC_SUCCESS
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeButtonText: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit = {}
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                errorCode != BiometricPrompt.ERROR_CANCELED
            ) {
                onError(errString.toString())
            }
        }
    }
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(negativeButtonText)
        .build()
    BiometricPrompt(activity, executor, callback).authenticate(info)
}

@Composable
fun AppLockScreen(
    pinHash: String,
    pinSalt: String,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    BackHandler { /* Consume back while locked */ }
    val colors = HisabTheme.colors
    val activity = com.example.ui.theme.LocalHostActivity.current
    val canBiometric = remember(activity, biometricEnabled) {
        biometricEnabled && isBiometricAvailable(activity)
    }
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    val shakeOffset = remember { Animatable(0f) }

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val bioTitle = stringResource(R.string.lock_biometric_title)
    val bioSubtitle = stringResource(R.string.lock_biometric_subtitle)
    val bioNegative = stringResource(R.string.lock_use_pin)
    val wrongPinMsg = stringResource(R.string.lock_wrong_pin)

    val triggerBiometric: () -> Unit = {
        if (activity != null && canBiometric) {
            launchBiometricPrompt(
                activity = activity,
                title = bioTitle,
                subtitle = bioSubtitle,
                negativeButtonText = bioNegative,
                onSuccess = onUnlocked,
                onError = { msg -> errorMessage = msg }
            )
        }
    }

    LaunchedEffect(canBiometric) {
        if (canBiometric) {
            delay(220)
            triggerBiometric()
        }
    }

    fun handleDigit(digit: String) {
        if (enteredPin.length >= 4) return
        errorMessage = null
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 4) {
            if (AppLockSecurity.verifyPin(next, pinHash, pinSalt)) {
                onUnlocked()
            } else {
                errorMessage = wrongPinMsg
                scope.launch {
                    if (!reducedMotion) {
                        repeat(3) {
                            shakeOffset.animateTo(18f, tween(45))
                            shakeOffset.animateTo(-18f, tween(45))
                        }
                        shakeOffset.animateTo(0f, tween(45))
                    }
                    delay(180)
                    enteredPin = ""
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center
    ) {
        PinPadContent(
            title = stringResource(R.string.lock_title),
            subtitle = stringResource(R.string.lock_subtitle),
            pinLength = enteredPin.length,
            errorMessage = errorMessage,
            shakePx = shakeOffset.value,
            showBiometric = canBiometric,
            onBiometricClick = triggerBiometric,
            onDigit = ::handleDigit,
            onBackspace = {
                errorMessage = null
                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
            },
            onCancel = null
        )
    }
}

enum class PinSetupMode {
    CREATE,
    CHANGE,
    DISABLE
}

@Composable
fun PinSetupOverlay(
    mode: PinSetupMode,
    currentPinHash: String,
    currentPinSalt: String,
    onDismiss: () -> Unit,
    onCompleteCreateOrChange: (String) -> Unit,
    onCompleteDisable: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val colors = HisabTheme.colors
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    val shakeOffset = remember { Animatable(0f) }

    // step: "verify" -> "enter" -> "confirm"
    var step by remember(mode) {
        mutableStateOf(
            when (mode) {
                PinSetupMode.CREATE -> "enter"
                PinSetupMode.CHANGE -> "verify"
                PinSetupMode.DISABLE -> "verify"
            }
        )
    }
    var firstPin by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val wrongPinMsg = stringResource(R.string.lock_wrong_pin)
    val mismatchMsg = stringResource(R.string.lock_pin_mismatch)

    val (title, subtitle) = when (step) {
        "verify" -> stringResource(R.string.lock_verify_title) to stringResource(R.string.lock_verify_subtitle)
        "confirm" -> stringResource(R.string.lock_confirm_title) to stringResource(R.string.lock_confirm_subtitle)
        else -> stringResource(
            if (mode == PinSetupMode.CHANGE) R.string.lock_new_pin_title else R.string.lock_create_title
        ) to stringResource(R.string.lock_create_subtitle)
    }

    fun shakeAndClear(message: String) {
        errorMessage = message
        scope.launch {
            if (!reducedMotion) {
                repeat(3) {
                    shakeOffset.animateTo(16f, tween(45))
                    shakeOffset.animateTo(-16f, tween(45))
                }
                shakeOffset.animateTo(0f, tween(45))
            }
            delay(180)
            entered = ""
        }
    }

    fun handleDigit(digit: String) {
        if (entered.length >= 4) return
        errorMessage = null
        val next = entered + digit
        entered = next
        if (next.length == 4) {
            when (step) {
                "verify" -> {
                    if (AppLockSecurity.verifyPin(next, currentPinHash, currentPinSalt)) {
                        if (mode == PinSetupMode.DISABLE) {
                            onCompleteDisable()
                        } else {
                            entered = ""
                            step = "enter"
                        }
                    } else {
                        shakeAndClear(wrongPinMsg)
                    }
                }
                "enter" -> {
                    firstPin = next
                    entered = ""
                    step = "confirm"
                }
                "confirm" -> {
                    if (next == firstPin) {
                        onCompleteCreateOrChange(next)
                    } else {
                        firstPin = ""
                        step = "enter"
                        shakeAndClear(mismatchMsg)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center
    ) {
        PinPadContent(
            title = title,
            subtitle = subtitle,
            pinLength = entered.length,
            errorMessage = errorMessage,
            shakePx = shakeOffset.value,
            showBiometric = false,
            onBiometricClick = {},
            onDigit = ::handleDigit,
            onBackspace = {
                errorMessage = null
                if (entered.isNotEmpty()) entered = entered.dropLast(1)
            },
            onCancel = onDismiss
        )
    }
}

@Composable
private fun PinPadContent(
    title: String,
    subtitle: String,
    pinLength: Int,
    errorMessage: String?,
    shakePx: Float,
    showBiometric: Boolean,
    onBiometricClick: () -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onCancel: (() -> Unit)?
) {
    val colors = HisabTheme.colors

    Column(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = dimensionResource(R.dimen.screen_gutter), vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.card)
                .border(1.dp, colors.borderStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Mask each entered digit in its own code cell.
        Row(
            modifier = Modifier.offset { IntOffset(shakePx.roundToInt(), 0) },
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(4) { idx ->
                val filled = idx < pinLength
                val dotColor by animateColorAsState(
                    targetValue = when {
                        errorMessage != null -> colors.red
                        filled -> colors.primaryButtonBg
                        else -> colors.borderStrong
                    },
                    animationSpec = tween(140),
                    label = "pin_dot_$idx"
                )
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 48.dp)
                        .background(colors.card2, RoundedCornerShape(10.dp))
                        .border(1.dp, dotColor, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (filled) Spacer(Modifier.size(10.dp).background(colors.text, CircleShape))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.height(22.dp), contentAlignment = Alignment.Center) {
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.red,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 3x4 PIN keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                ) {
                    row.forEach { digit ->
                        PinKeyButton(
                            label = digit,
                            testTag = "pin_key_$digit",
                            onClick = { onDigit(digit) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBiometric) {
                    Surface(
                        shape = CircleShape,
                        color = colors.card,
                        modifier = Modifier
                            .size(dimensionResource(R.dimen.pin_key_size))
                            .clip(CircleShape)
                            .testTag("pin_key_biometric")
                            .pressClickable(pressedScale = 0.90f, onClick = onBiometricClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = stringResource(R.string.lock_biometric_title),
                                tint = colors.blue,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(dimensionResource(R.dimen.pin_key_size)))
                }

                PinKeyButton(
                    label = "0",
                    testTag = "pin_key_0",
                    onClick = { onDigit("0") }
                )

                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(dimensionResource(R.dimen.pin_key_size))
                        .clip(CircleShape)
                        .testTag("pin_key_back")
                        .pressClickable(pressedScale = 0.90f, onClick = onBackspace)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = colors.text,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        if (onCancel != null) {
            Spacer(modifier = Modifier.height(22.dp))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("pin_cancel_btn")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = HisabTheme.colors
    Surface(
        shape = CircleShape,
        color = colors.card,
        modifier = Modifier
            .size(dimensionResource(R.dimen.pin_key_size))
            .clip(CircleShape)
            .border(1.dp, colors.border, CircleShape)
            .testTag(testTag)
            .pressClickable(pressedScale = 0.90f, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text
            )
        }
    }
}
