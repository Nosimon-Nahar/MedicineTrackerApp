package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DoseKeeperRepository
import com.example.data.local.PasswordHasher
import com.example.ui.AuthMode
import com.example.ui.AuthUiState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.CalloutCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.theme.DoseKeeperTheme

@Composable
fun AuthScreen(
    authState: AuthUiState,
    onSwitchMode: (AuthMode) -> Unit,
    onLogin: (email: String, password: String) -> Unit,
    onSignUp: (fullName: String, email: String, phone: String, password: String, confirmPassword: String) -> Unit,
    onVerifyCode: (code: String) -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onResetPassword: (code: String, newPassword: String, confirmPassword: String) -> Unit,
    onResendCode: (purpose: String) -> Unit,
    onTryDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }

    val colors = DoseKeeperTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Brand Header matching screenshot
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.dosekeeper_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Medicine Reminder & Expiry Tracker",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val (eyebrow, title, subtitle) = when (authState.mode) {
                AuthMode.LOGIN -> Triple(
                    "YOUR HEALTH, A LITTLE SIMPLER",
                    "Welcome back.",
                    "Log in to see today’s doses for your family.",
                )
                AuthMode.SIGNUP -> Triple(
                    "YOUR HEALTH, A LITTLE SIMPLER",
                    "Better care starts here.",
                    "Create your account and build a healthier routine for you and your family.",
                )
                AuthMode.VERIFY -> Triple(
                    "ONE QUICK STEP",
                    "Check your email",
                    "Enter the 6-digit code for ${PasswordHasher.maskEmail(authState.pendingEmail)} to confirm your address.",
                )
                AuthMode.FORGOT -> Triple(
                    "NO WORRIES",
                    "Reset your password",
                    "Enter the email you signed up with and we’ll generate a 6-digit reset code.",
                )
                AuthMode.RESET -> Triple(
                    "ALMOST DONE",
                    "Choose a new password",
                    "Enter the 6-digit code for ${PasswordHasher.maskEmail(authState.pendingEmail)} and pick a new password.",
                )
            }

            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 0.8.sp,
                color = colors.accentTeal,
            )

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
            )

            if (!authState.infoMessage.isNullOrBlank()) {
                CalloutCard(
                    title = "Account notice",
                    body = authState.infoMessage,
                    isGreenTint = true,
                )
            }

            if (!authState.offlineCodeHint.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.sageSupportBg,
                    border = BorderStroke(1.dp, colors.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline verification code",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.sageSupportText,
                            )
                            Text(
                                text = "Use code ${authState.offlineCodeHint} (valid 15 min)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        OutlinedButton(
                            onClick = { codeInput = authState.offlineCodeHint },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Fill")
                        }
                    }
                }
            }

            if (!authState.errorMessage.isNullOrBlank()) {
                AlertBannerCard(
                    title = "Check your details",
                    detail = authState.errorMessage,
                    actionLabel = null,
                    isUrgent = true,
                )
            }

            DoseKeeperCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = colors.cardBorder,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (authState.mode) {
                AuthMode.LOGIN -> {
                    AuthField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "you@example.com",
                        keyboardType = KeyboardType.Email,
                        testTag = "auth_email_input",
                    )
                    AuthPasswordField(
                        label = "Password",
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "Enter your password",
                        visible = passwordVisible,
                        onToggleVisible = { passwordVisible = !passwordVisible },
                        testTag = "auth_password_input",
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    AuthPrimaryButton(
                        text = "Log in",
                        loading = authState.isSubmitting,
                        onClick = { onLogin(email, password) },
                        testTag = "auth_login_button",
                    )

                    AuthSecondaryPillButton(
                        text = "Forgot your password?",
                        onClick = { onSwitchMode(AuthMode.FORGOT) },
                        testTag = "auth_forgot_password_button",
                    )
                    AuthSecondaryPillButton(
                        text = "New here? Create an account",
                        onClick = { onSwitchMode(AuthMode.SIGNUP) },
                        testTag = "auth_goto_signup_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Try the demo account",
                        onClick = onTryDemo,
                        highlighted = true,
                        testTag = "auth_demo_button",
                    )
                }

                AuthMode.SIGNUP -> {
                    AuthField(
                        label = "Full Name",
                        value = fullName,
                        onValueChange = { fullName = it },
                        placeholder = "Enter your full name",
                        testTag = "auth_fullname_input",
                    )
                    AuthField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "you@example.com",
                        keyboardType = KeyboardType.Email,
                        testTag = "auth_email_input",
                    )
                    AuthField(
                        label = "Phone",
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = "+880 0000-0000",
                        keyboardType = KeyboardType.Phone,
                        testTag = "auth_phone_input",
                    )
                    AuthPasswordField(
                        label = "Password",
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "Create a strong password",
                        visible = passwordVisible,
                        onToggleVisible = { passwordVisible = !passwordVisible },
                        testTag = "auth_password_input",
                    )
                    AuthPasswordField(
                        label = "Confirm Password",
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        placeholder = "Re-enter your password",
                        visible = confirmVisible,
                        onToggleVisible = { confirmVisible = !confirmVisible },
                        testTag = "auth_confirm_password_input",
                    )

                    Text(
                        text = "Use 8 or more characters with letters and numbers. You’ll confirm with a 6-digit code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )

                    AuthPrimaryButton(
                        text = "Create Account",
                        loading = authState.isSubmitting,
                        onClick = { onSignUp(fullName, email, phone, password, confirmPassword) },
                        testTag = "auth_create_account_button",
                    )

                    AuthSecondaryPillButton(
                        text = "Already have an account? Log in",
                        onClick = { onSwitchMode(AuthMode.LOGIN) },
                        testTag = "auth_goto_login_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Try the demo account",
                        onClick = onTryDemo,
                        highlighted = true,
                        testTag = "auth_demo_button",
                    )
                }

                AuthMode.VERIFY -> {
                    AuthField(
                        label = "6-digit code",
                        value = codeInput,
                        onValueChange = { raw -> codeInput = raw.filter { it.isDigit() }.take(6) },
                        placeholder = "123456",
                        keyboardType = KeyboardType.Number,
                        testTag = "auth_verify_code_input",
                    )

                    AuthPrimaryButton(
                        text = "Verify email",
                        loading = authState.isSubmitting,
                        onClick = { onVerifyCode(codeInput) },
                        testTag = "auth_verify_submit_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Send a new code",
                        onClick = { onResendCode(DoseKeeperRepository.PURPOSE_VERIFY) },
                        testTag = "auth_resend_verify_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Use a different account",
                        onClick = { onSwitchMode(AuthMode.LOGIN) },
                        testTag = "auth_back_to_login_button",
                    )
                }

                AuthMode.FORGOT -> {
                    AuthField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "you@example.com",
                        keyboardType = KeyboardType.Email,
                        testTag = "auth_forgot_email_input",
                    )

                    AuthPrimaryButton(
                        text = "Send reset code",
                        loading = authState.isSubmitting,
                        onClick = { onForgotPassword(email) },
                        testTag = "auth_send_reset_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Back to log in",
                        onClick = { onSwitchMode(AuthMode.LOGIN) },
                        testTag = "auth_back_to_login_button",
                    )
                }

                AuthMode.RESET -> {
                    AuthField(
                        label = "6-digit code",
                        value = codeInput,
                        onValueChange = { raw -> codeInput = raw.filter { it.isDigit() }.take(6) },
                        placeholder = "123456",
                        keyboardType = KeyboardType.Number,
                        testTag = "auth_reset_code_input",
                    )
                    AuthPasswordField(
                        label = "New password",
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "Create a strong password",
                        visible = passwordVisible,
                        onToggleVisible = { passwordVisible = !passwordVisible },
                        testTag = "auth_new_password_input",
                    )
                    AuthPasswordField(
                        label = "Confirm new password",
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        placeholder = "Re-enter your password",
                        visible = confirmVisible,
                        onToggleVisible = { confirmVisible = !confirmVisible },
                        testTag = "auth_confirm_new_password_input",
                    )

                    Text(
                        text = "Use 8 or more characters with letters and numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )

                    AuthPrimaryButton(
                        text = "Reset password",
                        loading = authState.isSubmitting,
                        onClick = { onResetPassword(codeInput, password, confirmPassword) },
                        testTag = "auth_reset_submit_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Send a new code",
                        onClick = { onResendCode(DoseKeeperRepository.PURPOSE_RESET) },
                        testTag = "auth_resend_reset_button",
                    )
                    AuthSecondaryPillButton(
                        text = "Back to log in",
                        onClick = { onSwitchMode(AuthMode.LOGIN) },
                        testTag = "auth_back_to_login_button",
                    )
                }
            }
                }
            }

            if (authState.mode == AuthMode.LOGIN || authState.mode == AuthMode.SIGNUP) {
                Text(
                    text = "By creating or using an account, you agree to our Terms of Service and Privacy Policy. Your information is saved locally in this app’s database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Your health information stays private and secure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTag: String,
) {
    val colors = DoseKeeperTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Start,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = colors.mutedText,
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = colors.cardBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
private fun AuthPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    testTag: String,
) {
    val colors = DoseKeeperTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Start,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = colors.mutedText,
                )
            },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) "Hide password" else "Show password",
                        tint = colors.mutedText,
                    )
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = colors.cardBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
private fun AuthPrimaryButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun AuthSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    testTag: String,
) {
    val colors = DoseKeeperTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else colors.cardBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (highlighted) colors.sageSupportBg else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (highlighted) MaterialTheme.colorScheme.primary else colors.accentTeal,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
