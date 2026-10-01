package com.example.xtreamplayer.kodi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Login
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.login.LoginViewModel

/** Same login flow as v1 (shared LoginViewModel), presented as a Kodi settings dialog. */
@Composable
fun KodiLoginScreen(repository: XtreamRepository, onLoginSuccess: (username: String) -> Unit) {
    val viewModel: LoginViewModel = viewModel(factory = ViewModelFactory { LoginViewModel(repository) })
    val state by viewModel.uiState.collectAsState()
    val serverRequester = remember { FocusRequester() }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(state.loginSuccess) {
        if (state.loginSuccess) onLoginSuccess(state.username.trim())
    }
    LaunchedEffect(Unit) { runCatching { serverRequester.requestFocus() } }

    KodiBackground {
        Box(
            Modifier
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .background(KodiColors.PanelSolid, RoundedCornerShape(4.dp))
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(KodiColors.Accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("NXP", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = KodiColors.Text)
                    Text("  v2 · Conectar a servidor Xtream", style = MaterialTheme.typography.bodyMedium, color = KodiColors.Text)
                }
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    KodiField(
                        value = state.serverUrl,
                        onValueChange = viewModel::onServerUrlChange,
                        label = stringResource(R.string.login_server_label),
                        keyboardType = KeyboardType.Uri,
                        modifier = Modifier.focusRequester(serverRequester)
                    )
                    KodiField(state.username, viewModel::onUsernameChange, stringResource(R.string.login_user_label))
                    KodiField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = stringResource(R.string.login_pass_label),
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                        showPassword = showPassword
                    )
                    // A separate checkbox row rather than an eye icon inside the
                    // field, same as v1: reachable with the D-pad on TV.
                    KodiCheckRow("Mostrar contraseña", showPassword) { showPassword = !showPassword }
                    KodiCheckRow(stringResource(R.string.login_remember), state.rememberMe) {
                        viewModel.onRememberMeChange(!state.rememberMe)
                    }
                    state.errorMessage?.let {
                        Text(it, color = KodiColors.Error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    if (state.isLoading) {
                        KodiBusy(Modifier.fillMaxWidth().height(52.dp))
                    } else {
                        KodiButton(
                            stringResource(R.string.login_connect),
                            icon = Icons.AutoMirrored.Filled.Login,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = viewModel::login
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KodiField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    showPassword: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (isPassword && !showPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = KodiColors.Accent,
            unfocusedBorderColor = KodiColors.Divider,
            focusedLabelColor = KodiColors.Accent,
            cursorColor = KodiColors.Accent
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun KodiCheckRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .kodiFocusable(shape = RoundedCornerShape(3.dp), onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = KodiColors.Text
        )
        Text(label, color = KodiColors.Text)
    }
}
