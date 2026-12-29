package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.LocalReducedMotion
import com.example.ui.theme.HisabTheme
import kotlinx.coroutines.delay

/**
 * Email verification step shown after signup or unverified sign-in.
 * Uses a single paste-friendly text field for the backend's 64-character hex code.
 * Never persists the verification code and never auto-resends on launch or rotation.
 */
@Composable
fun VerifyEmailScreen(
    email: String,
    isVerifying: Boolean,
    isResending: Boolean,
    resendCooldownEndsAtMs: Long,
    infoMessage: String?,
    errorMessage: String?,
    onClearMessages: () -> Unit,
    onVerify: (code: String) -> Unit,
    onResend: (onClearCode: () -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    // Kept strictly in memory (never rememberSaveable, SavedStateHandle, logs, or storage).
    var code by remember { mutableStateOf("") }

    var remainingSeconds by remember(resendCooldownEndsAtMs) {
        mutableIntStateOf(computeRemainingSeconds(resendCooldownEndsAtMs))
    }
    LaunchedEffect(resendCooldownEndsAtMs) {
        while (true) {
            val left = computeRemainingSeconds(resendCooldownEndsAtMs)
            remainingSeconds = left
            if (left <= 0) break
            delay(1_000L)
        }
    }

    val isBusy = isVerifying || isResending
    val canSubmit = !isBusy && code.trim().isNotEmpty()
    val canResend = !isBusy && remainingSeconds <= 0

    val submitAction = submit@{
        if (!canSubmit) return@submit
        focusManager.clearFocus()
        onVerify(code.trim())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = dimensionResource(R.dimen.screen_gutter), vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .testTag("verify_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.text
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Column {
                    Text(
                        text = stringResource(R.string.verify_email_title),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.8).sp
                        ),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.verify_email_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Submitted email chip/card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_email_address_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.text.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("verify_email_address_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                HisabLabeledField(
                    label = stringResource(R.string.verify_email_label_code),
                    value = code,
                    onValueChange = {
                        code = it
                        if (!errorMessage.isNullOrBlank()) onClearMessages()
                    },
                    placeholder = stringResource(R.string.verify_email_placeholder_code),
                    singleLine = true,
                    enabled = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (code.isNotEmpty() && !isBusy) {
                        {
                            IconButton(
                                onClick = { code = "" },
                                modifier = Modifier.testTag("verify_clear_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.verify_email_cd_clear_code)
                                )
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitAction() }
                    ),
                    inputTestTag = "verify_code_input"
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.verify_email_hint_code),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Inline Info Banner
                AnimatedVisibility(
                    visible = !infoMessage.isNullOrBlank(),
                    enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.green.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.green.copy(alpha = 0.38f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .testTag("verify_info_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.green
                            )
                        }
                    }
                }

                // Inline Error Banner
                AnimatedVisibility(
                    visible = !errorMessage.isNullOrBlank(),
                    enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.red.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.red.copy(alpha = 0.38f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .testTag("verify_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = colors.red,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.red
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = submitAction,
                        enabled = canSubmit,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryButtonBg,
                            contentColor = colors.primaryButtonFg,
                            disabledContainerColor = colors.primaryButtonBg.copy(alpha = 0.5f),
                            disabledContentColor = colors.primaryButtonFg.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("verify_submit_button")
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                color = colors.primaryButtonFg,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.verify_email_action_submit),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            if (canResend) {
                                focusManager.clearFocus()
                                onResend { code = "" }
                            }
                        },
                        enabled = canResend,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("verify_resend_button")
                    ) {
                        if (isResending) {
                            CircularProgressIndicator(
                                color = colors.text,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = if (remainingSeconds > 0) {
                                    stringResource(R.string.verify_email_action_resend_countdown, remainingSeconds)
                                } else {
                                    stringResource(R.string.verify_email_action_resend)
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canResend) colors.text else colors.textMuted
                            )
                        }
                    }

                    TextButton(
                        onClick = onBack,
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("verify_back_to_sign_in_button")
                    ) {
                        Text(
                            text = stringResource(R.string.verify_email_action_back_to_sign_in),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textMuted
                        )
                    }
                }
            }
        }
    }
}

private fun computeRemainingSeconds(endsAtMs: Long): Int {
    val remainingMs = endsAtMs - System.currentTimeMillis()
    if (remainingMs <= 0L) return 0
    return ((remainingMs + 999L) / 1_000L).toInt()
}
