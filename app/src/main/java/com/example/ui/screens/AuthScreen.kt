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
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.dimensionResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import com.example.data.AccountApi
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme

@Composable
fun AuthScreen(
    errorMessage: String?,
    isLoading: Boolean,
    onClearError: () -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onCreateAccount: (name: String, email: String, password: String, confirmPassword: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    prefilledEmail: String = "",
    infoMessage: String? = null,
    onClearInfo: () -> Unit = {},
    forceSignInSignal: Int = 0
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Sign in, 1 = Create account
    val isSignUp = modeIndex == 1

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(prefilledEmail) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(prefilledEmail) {
        if (prefilledEmail.isNotBlank()) {
            email = prefilledEmail
        }
    }
    LaunchedEffect(forceSignInSignal) {
        if (forceSignInSignal > 0) {
            modeIndex = 0
            password = ""
            confirmPassword = ""
            passwordVisible = false
        }
    }

    val scope = rememberCoroutineScope()
    var checkingServer by remember { mutableStateOf(false) }
    var serverStatus by remember { mutableStateOf("") }

    val submitAction = submit@{
        if (isLoading) return@submit
        focusManager.clearFocus()
        if (isSignUp) {
            onCreateAccount(fullName, email, password, confirmPassword)
        } else {
            onSignIn(email, password)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.text,
        unfocusedBorderColor = colors.borderStrong,
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.text,
        unfocusedLabelColor = colors.textMuted,
        focusedLeadingIconColor = colors.text,
        unfocusedLeadingIconColor = colors.textMuted,
        focusedTrailingIconColor = colors.text,
        unfocusedTrailingIconColor = colors.textMuted,
        cursorColor = colors.text
    )

    val fieldShape = RoundedCornerShape(12.dp)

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
                // Back Button
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.text
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Header Badge & Title
                Column {
                    Text(
                        text = stringResource(
                            if (isSignUp) R.string.auth_title_sign_up else R.string.auth_title_sign_in
                        ),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.8).sp
                        ),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.auth_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Mode Toggle
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.auth_action_sign_in),
                        stringResource(R.string.auth_action_create_account)
                    ),
                    selectedIndex = modeIndex,
                    onSelect = { idx ->
                        if (modeIndex != idx) {
                            modeIndex = idx
                            onClearError()
                            onClearInfo()
                        }
                    },
                    testTagPrefix = "auth_mode_toggle"
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Form Fields
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnimatedVisibility(
                        visible = isSignUp,
                        enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                        exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
                    ) {
                        HisabLabeledField(
                            label = stringResource(R.string.auth_label_name),
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                if (errorMessage != null) onClearError()
                            },
                            placeholder = "Your name",
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PersonOutline,
                                    contentDescription = null
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            inputTestTag = "auth_name_input"
                        )
                    }

                    HisabLabeledField(
                        label = stringResource(R.string.auth_label_email),
                        value = email,
                        onValueChange = {
                            email = it
                            if (errorMessage != null) onClearError()
                            if (infoMessage != null) onClearInfo()
                        },
                        placeholder = "you@example.com",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        inputTestTag = "auth_email_input"
                    )

                    HisabLabeledField(
                        label = stringResource(R.string.auth_label_password),
                        value = password,
                        onValueChange = {
                            password = it
                            if (errorMessage != null) onClearError()
                            if (infoMessage != null) onClearInfo()
                        },
                        placeholder = "••••••••",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("auth_toggle_password")
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.auth_cd_hide_password else R.string.auth_cd_show_password
                                    )
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { submitAction() }
                        ),
                        inputTestTag = "auth_password_input"
                    )

                    AnimatedVisibility(
                        visible = isSignUp,
                        enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                        exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HisabLabeledField(
                                label = stringResource(R.string.auth_label_confirm_password),
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    if (errorMessage != null) onClearError()
                                },
                                placeholder = "••••••••",
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null
                                    )
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitAction() }
                                ),
                                inputTestTag = "auth_confirm_password_input"
                            )
                            Text(
                                text = if (password.length >= 8) stringResource(R.string.password_length_met) else stringResource(R.string.auth_hint_password_length),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }

                // Inline Info Banner (e.g. after email verification)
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
                            .testTag("auth_info_banner")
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
                            .testTag("auth_error_banner")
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

                // Submit CTA
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = submitAction,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryButtonBg,
                            contentColor = colors.primaryButtonFg,
                            disabledContainerColor = colors.primaryButtonBg.copy(alpha = 0.6f),
                            disabledContentColor = colors.primaryButtonFg.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = colors.primaryButtonFg,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    if (isSignUp) R.string.auth_action_create_account else R.string.auth_action_sign_in
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                            )
                        }
                    }

                    TextButton(
                        onClick = onClose,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("auth_skip_button")
                    ) {
                        Text(
                            text = stringResource(R.string.auth_action_continue_guest),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    enabled = !checkingServer && !isLoading,
                    onClick = {
                        checkingServer = true
                        scope.launch {
                            serverStatus = try {
                                val health = AccountApi.request("health")
                                if (health.optString("status") == "ok") "Connected to HisabKitab" else "Server unavailable"
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                t.message?.takeIf { it.isNotBlank() } ?: "${t::class.java.simpleName}: Could not reach HisabKitab"
                            } finally {
                                checkingServer = false
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(if (checkingServer) "Checking connection…" else "Test server connection")
                }
                if (serverStatus.isNotEmpty()) {
                    Text(serverStatus, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterHorizontally), color = colors.text)
                }

                Text(
                    text = stringResource(R.string.auth_footer_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                )
            }
        }
    }
}
