package com.vivid.irlbroadcaster.security

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale

internal sealed interface ActivationAttemptResult {
    data object Activated : ActivationAttemptResult
    data object InvalidCode : ActivationAttemptResult
    data class RateLimited(val remainingSeconds: Long) : ActivationAttemptResult
}

/**
 * Manages device-bound activation using a rotating 8-digit minute-based code (`mmhhMMJJ`).
 *
 * The expected code is never logged, stored in plain text, or exposed in UI copy. Once
 * activated, a SHA-256 stamp tied to the device identifier keeps the app unlocked locally
 * so copying preference files across devices does not transfer activation.
 */
internal class AppActivationManager(
    private val context: Context,
    private val clock: () -> Calendar = { Calendar.getInstance() },
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val deviceIdProvider: () -> String = { readDeviceId(context) },
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isActivated(): Boolean {
        val storedStamp = prefs.getString(KEY_ACTIVATION_STAMP, null) ?: return false
        val expectedStamp = computeDeviceStamp(deviceIdProvider(), context.packageName)
        return MessageDigest.isEqual(
            storedStamp.toByteArray(Charsets.UTF_8),
            expectedStamp.toByteArray(Charsets.UTF_8),
        )
    }

    fun markActivated() {
        val stamp = computeDeviceStamp(deviceIdProvider(), context.packageName)
        prefs.edit {
            putString(KEY_ACTIVATION_STAMP, stamp)
            putInt(KEY_FAILED_ATTEMPTS, 0)
            putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        }
    }

    fun verifyAndActivate(rawInput: String): ActivationAttemptResult {
        val currentTime = nowMs()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        if (currentTime < lockoutUntil) {
            val remaining = ((lockoutUntil - currentTime) + 999L) / 1_000L
            return ActivationAttemptResult.RateLimited(remaining.coerceAtLeast(1L))
        }

        val cleaned = rawInput.trim().filter(Char::isDigit)
        val expected = computeMinuteCode(clock())
        val isMatch = cleaned.length == CODE_LENGTH && MessageDigest.isEqual(
            cleaned.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )
        return if (isMatch) {
            markActivated()
            ActivationAttemptResult.Activated
        } else {
            val failures = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (failures >= MAX_ATTEMPTS_BEFORE_COOLDOWN) {
                prefs.edit {
                    putInt(KEY_FAILED_ATTEMPTS, 0)
                    putLong(KEY_LOCKOUT_UNTIL_MS, currentTime + COOLDOWN_MS)
                }
                ActivationAttemptResult.RateLimited(COOLDOWN_MS / 1_000L)
            } else {
                prefs.edit { putInt(KEY_FAILED_ATTEMPTS, failures) }
                ActivationAttemptResult.InvalidCode
            }
        }
    }

    internal companion object {
        const val CODE_LENGTH = 8
        private const val PREFS_NAME = "seddouk_activation"
        private const val KEY_ACTIVATION_STAMP = "activation_stamp"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"
        private const val MAX_ATTEMPTS_BEFORE_COOLDOWN = 5
        private const val COOLDOWN_MS = 10_000L

        /** Computes `mmhhMMJJ` using 24-hour local time (e.g. 16:04 on Dec 21 -> `04161221`). */
        internal fun computeMinuteCode(calendar: Calendar): String {
            val minute = calendar.get(Calendar.MINUTE)
            val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
            val month = calendar.get(Calendar.MONTH) + 1
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            return "%02d%02d%02d%02d".format(Locale.US, minute, hour24, month, day)
        }

        private fun computeDeviceStamp(deviceId: String, packageName: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val payload = "seddouk-sports-v1|$packageName|$deviceId".toByteArray(Charsets.UTF_8)
            return digest.digest(payload).joinToString("") { "%02x".format(it) }
        }

        @SuppressLint("HardwareIds")
        private fun readDeviceId(context: Context): String = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { context.packageName }
    }
}

private object ActivationPalette {
    val DeepBg = Color(0xFF080910)
    val CardBg = Color(0xCC121422)
    val CardBorder = Color(0x332ED56E)
    val Emerald = Color(0xFF2ED56E)
    val EmeraldSoft = Color(0x262ED56E)
    val Violet = Color(0xFF7C3AED)
    val TextMuted = Color(0xFFA4A4BA)
    val ErrorRed = Color(0xFFEF4444)
    val InputBg = Color(0xFF1A1D2E)
}

@Composable
internal fun SeddoukActivationScreen(
    onSubmitCode: (String) -> ActivationAttemptResult,
    onActivated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var code by remember { mutableStateOf("") }
    var codeVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (code.length != AppActivationManager.CODE_LENGTH) {
            errorMessage = "Veuillez saisir un code d'activation à 8 chiffres."
            return
        }
        when (val result = onSubmitCode(code)) {
            ActivationAttemptResult.Activated -> {
                errorMessage = null
                onActivated()
            }
            ActivationAttemptResult.InvalidCode -> {
                errorMessage = "Code invalide ou expiré. Réessayez avec le code actuel."
            }
            is ActivationAttemptResult.RateLimited -> {
                errorMessage = "Trop de tentatives. Patientez ${result.remainingSeconds} s avant de réessayer."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F1A), ActivationPalette.DeepBg, Color(0xFF0C0A18)),
                ),
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ActivationPalette.Emerald.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.18f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.2f, size.height * 0.18f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ActivationPalette.Violet.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.82f),
                        radius = size.maxDimension * 0.5f,
                    ),
                    radius = size.maxDimension * 0.5f,
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("activation_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = ActivationPalette.EmeraldSoft,
                border = BorderStroke(1.5.dp, ActivationPalette.Emerald.copy(alpha = 0.55f)),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = "Seddouk Sports",
                        tint = ActivationPalette.Emerald,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "SEDDOUK SPORTS",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("activation_brand_title"),
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Accès sécurisé à la régie de diffusion",
                color = ActivationPalette.TextMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ActivationPalette.CardBg,
                border = BorderStroke(1.dp, ActivationPalette.CardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { updated ->
                            code = updated.filter(Char::isDigit).take(AppActivationManager.CODE_LENGTH)
                            if (errorMessage != null) errorMessage = null
                        },
                        label = { Text("Code d'activation") },
                        placeholder = { Text("••••••••") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = ActivationPalette.Emerald,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { codeVisible = !codeVisible },
                                modifier = Modifier.testTag("activation_toggle_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (codeVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (codeVisible) "Masquer le code" else "Afficher le code",
                                    tint = ActivationPalette.TextMuted,
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (codeVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ActivationPalette.Emerald,
                            unfocusedBorderColor = Color(0x33FFFFFF),
                            focusedContainerColor = ActivationPalette.InputBg,
                            unfocusedContainerColor = ActivationPalette.InputBg,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = ActivationPalette.Emerald,
                            unfocusedLabelColor = ActivationPalette.TextMuted,
                            cursorColor = ActivationPalette.Emerald,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activation_code_input"),
                    )

                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = ActivationPalette.ErrorRed,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("activation_error_text"),
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = ::submit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ActivationPalette.Emerald,
                            contentColor = Color(0xFF06150C),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("activation_submit_button"),
                    ) {
                        Text(
                            text = "Activer",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
