package com.example.xtreamplayer.smarters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.login.LoginViewModel

/** Same login as v1/v2 (shared LoginViewModel), as a Smarters-style "add user" card. */
@Composable
fun SmartersLoginScreen(repository: XtreamRepository, onLoginSuccess: (username: String) -> Unit) {
    val viewModel: LoginViewModel = viewModel(factory = ViewModelFactory { LoginViewModel(repository) })
    val state by viewModel.uiState.collectAsState()
    val firstField = remember { FocusRequester() }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(state.loginSuccess) { if (state.loginSuccess) onLoginSuccess(state.username.trim()) }
    LaunchedEffect(Unit) { runCatching { firstField.requestFocus() } }

    SmartersBackground {
        Box(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .background(SmartersColors.Panel, RoundedCornerShape(20.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SmartersLogo()
                Text("INGRESÁ TUS DATOS DE ACCESO", style = MaterialTheme.typography.labelLarge, color = SmartersColors.TextMuted)
                Spacer(Modifier.height(4.dp))
                LoginField(
                    state.username, viewModel::onUsernameChange, stringResource(R.string.login_user_label), Icons.Filled.Person,
                    modifier = Modifier.focusRequester(firstField)
                )
                LoginField(
                    state.password, viewModel::onPasswordChange, stringResource(R.string.login_pass_label), Icons.Filled.Lock,
                    keyboardType = KeyboardType.Password,
                    hidden = !showPassword
                )
                LoginField(state.serverUrl, viewModel::onServerUrlChange, stringResource(R.string.login_server_label), Icons.Filled.Dns, keyboardType = KeyboardType.Uri)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckRow("Mostrar contraseña", showPassword, Modifier.weight(1f)) { showPassword = !showPassword }
                    CheckRow(stringResource(R.string.login_remember), state.rememberMe, Modifier.weight(1f)) {
                        viewModel.onRememberMeChange(!state.rememberMe)
                    }
                }
                state.errorMessage?.let { Text(it, color = SmartersColors.Error, style = MaterialTheme.typography.bodyMedium) }
                if (state.isLoading) {
                    SmartersLoading(Modifier.fillMaxWidth().height(52.dp))
                } else {
                    SmartersButton("Añadir usuario", modifier = Modifier.fillMaxWidth(), onClick = viewModel::login)
                }
            }
        }
    }
}

@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    hidden: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SmartersColors.Accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
            focusedLabelColor = SmartersColors.Accent,
            focusedLeadingIconColor = SmartersColors.Accent,
            cursorColor = SmartersColors.Accent,
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.05f)
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Row(
        modifier
            .smartersFocusable(shape = RoundedCornerShape(8.dp), zoom = 1.02f, onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (checked) SmartersColors.Accent else SmartersColors.TextMuted
        )
        Text(label, color = SmartersColors.Text, style = MaterialTheme.typography.bodyMedium)
    }
}
