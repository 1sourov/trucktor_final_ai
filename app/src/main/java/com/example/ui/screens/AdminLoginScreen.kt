package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import com.example.ui.components.MinimalSubScreenTopBar
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DriverRedDeep
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.OwnerBorderLight
import com.example.ui.theme.OwnerScaffoldBg
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState

@Composable
fun AdminLoginScreen(
    uiState: MainUiState,
    onSignInAdmin: (adminId: String, password: String) -> Unit,
    onSetupInitialAdmin: (fullName: String, adminId: String, password: String, confirmPassword: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var fullName by remember { mutableStateOf("") }
    var adminId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isFirstTimeAdminSetup by remember(uiState.adminAccountExists) {
        mutableStateOf(uiState.adminAccountExists == false)
    }

    val isFirstSetupActive = uiState.adminAccountExists == false && isFirstTimeAdminSetup

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerScaffoldBg)
    ) {
        MinimalSubScreenTopBar(
            onBack = onBack,
            backTestTag = "admin_login_back_button",
            sectionLabel = "অ্যাডমিন"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, OwnerBorderLight),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(DriverRedDeep.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = DriverRedDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFirstSetupActive) "প্রথমবার অ্যাডমিন সেটআপ" else "অ্যাডমিন লগইন",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )
                                )
                                Text(
                                    text = "অ্যাডমিন প্যানেলে প্রবেশ করতে অ্যাডমিন আইডি ও পাসওয়ার্ড দিন",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondaryDark
                                    )
                                )
                            }
                        }

                        if (uiState.adminAccountExists == false) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(4.dp)
                            ) {
                                AdminAuthModePill(
                                    label = "প্রথমবার সেটআপ",
                                    selected = isFirstTimeAdminSetup,
                                    onClick = { isFirstTimeAdminSetup = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_mode_first_setup")
                                )
                                AdminAuthModePill(
                                    label = "অ্যাডমিন লগইন",
                                    selected = !isFirstTimeAdminSetup,
                                    onClick = { isFirstTimeAdminSetup = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_mode_login")
                                )
                            }
                        }

                        AnimatedVisibility(visible = isFirstSetupActive) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("অ্যাডমিনের নাম (ঐচ্ছিক)") },
                                placeholder = { Text("অ্যাডমিন") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Person, contentDescription = null)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_setup_name_input")
                            )
                        }

                        OutlinedTextField(
                            value = adminId,
                            onValueChange = { adminId = it },
                            label = { Text("অ্যাডমিন আইডি *") },
                            placeholder = { Text("আপনার অ্যাডমিন আইডি লিখুন") },
                            leadingIcon = {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_id_input")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("অ্যাডমিন পাসওয়ার্ড *") },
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
                                .testTag("admin_password_input")
                        )

                        AnimatedVisibility(visible = isFirstSetupActive) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("পাসওয়ার্ড নিশ্চিত করুন *") },
                                placeholder = { Text("পুনরায় পাসওয়ার্ড লিখুন") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null)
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
                                    .testTag("admin_confirm_password_input")
                            )
                        }

                        if (isFirstSetupActive) {
                            Surface(
                                color = AgriGreenLight,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "প্রথমবার অ্যাডমিন প্যানেল চালুর জন্য অ্যাডমিন আইডি ও পাসওয়ার্ড সেট করুন। একবার সেট হয়ে গেলে নতুন অ্যাডমিন তৈরি বন্ধ হয়ে যাবে।",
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
                                if (isFirstSetupActive) {
                                    onSetupInitialAdmin(fullName, adminId, password, confirmPassword)
                                } else {
                                    onSignInAdmin(adminId, password)
                                }
                            },
                            enabled = !uiState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DriverRedDeep,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_login_submit_button")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = if (isFirstSetupActive) "অ্যাডমিন অ্যাকাউন্ট সেট করুন" else "অ্যাডমিন লগইন করুন",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("admin_back_to_user_login_text_button")
                            ) {
                                Text(
                                    text = "ইউজার লগইন পেজে ফিরে যান",
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextSecondaryDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAuthModePill(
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
                color = if (selected) DriverRedDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
