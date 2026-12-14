package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.MinimalTractorTopBar
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState

@Composable
fun AuthScreen(
    uiState: MainUiState,
    onToggleSignUp: (Boolean) -> Unit,
    onSignUp: (fullName: String, phone: String, password: String) -> Unit,
    onSignInDriverOrOwner: (phone: String, password: String) -> Unit,
    onOpenAdminLogin: () -> Unit
) {
    val portalColors = LocalPortalColors.current
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MinimalTractorTopBar()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Backend configuration notice if Secrets aren't set yet
                    if (!uiState.isBackendConfigured) {
                        Surface(
                            color = PendingAmberBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PendingAmberText.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = PendingAmberText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "সুপাবেজ ব্যাকএন্ড সংযোগ করতে AI Studio Secrets-এ SUPABASE_URL এবং SUPABASE_ANON_KEY যোগ করুন।",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = PendingAmberText,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }

                    // Normal User Login / Sign Up Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val isSignUp = uiState.isSignUpMode

                            Text(
                                text = if (isSignUp) "ড্রাইভার সাইন আপ" else "ড্রাইভার সাইন ইন",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(4.dp)
                            ) {
                                AuthModePill(
                                    label = "সাইন ইন",
                                    selected = !isSignUp,
                                    onClick = { onToggleSignUp(false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_mode_login")
                                )
                                AuthModePill(
                                    label = "সাইন আপ",
                                    selected = isSignUp,
                                    onClick = { onToggleSignUp(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_mode_signup")
                                )
                            }

                            AnimatedVisibility(visible = isSignUp) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("নাম *") },
                                    placeholder = { Text("আপনার সম্পূর্ণ নাম লিখুন") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_input")
                                )
                            }

                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("ফোন নম্বর *") },
                                placeholder = { Text("01XXXXXXXXX") },
                                supportingText = {
                                    Text("উদাহরণ: 01712345678 (ইংরেজি বা বাংলা সংখ্যা)")
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Phone, contentDescription = null)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_phone_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("পাসওয়ার্ড *") },
                                placeholder = { Text("পাসওয়ার্ড লিখুন") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) {
                                                Icons.Filled.VisibilityOff
                                            } else {
                                                Icons.Filled.Visibility
                                            },
                                            contentDescription = "পাসওয়ার্ড দেখুন"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )

                            if (isSignUp) {
                                Surface(
                                    color = AgriGreenLight,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "অ্যাকাউন্ট তৈরির পর অ্যাডমিন অনুমোদন করলে অ্যাপে প্রবেশ করতে পারবেন। কোনো ওটিপি (OTP) প্রয়োজন নেই।",
                                        style = MaterialTheme.typography.bodySmall.copy(color = AgriGreen),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            if (!uiState.errorMessage.isNullOrBlank()) {
                                Surface(
                                    color = DuePinkSurface,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = uiState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = DueRedText,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (isSignUp) {
                                        onSignUp(fullName, phone, password)
                                    } else {
                                        onSignInDriverOrOwner(phone, password)
                                    }
                                },
                                enabled = !uiState.isLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = portalColors.primaryActionBg,
                                    contentColor = portalColors.primaryActionText
                                ),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("auth_submit_button")
                            ) {
                                if (uiState.isLoading) {
                                    CircularProgressIndicator(
                                        color = portalColors.primaryActionText,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Text(
                                        text = if (isSignUp) "সাইন আপ / অ্যাকাউন্ট তৈরি করুন" else "সাইন ইন / লগইন করুন",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isSignUp) "ইতিমধ্যে অ্যাকাউন্ট আছে?" else "অ্যাকাউন্ট নেই?",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                TextButton(onClick = { onToggleSignUp(!isSignUp) }) {
                                    Text(
                                        text = if (isSignUp) "সাইন ইন করুন" else "সাইন আপ (নতুন অ্যাকাউন্ট)",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Small, simple, unobtrusive Admin icon anchored at the bottom corner
        IconButton(
            onClick = onOpenAdminLogin,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 10.dp, bottom = 8.dp)
                .minimumInteractiveComponentSize()
                .testTag("open_admin_login_button")
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, portalColors.cardBorder.copy(alpha = 0.75f)),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AdminPanelSettings,
                        contentDescription = "অ্যাডমিন লগইন",
                        tint = TextSecondaryDark.copy(alpha = 0.68f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
