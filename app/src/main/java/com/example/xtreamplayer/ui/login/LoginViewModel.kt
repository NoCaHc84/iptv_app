package com.example.xtreamplayer.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.repository.XtreamRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val rememberMe: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loginSuccess: Boolean = false
)

class LoginViewModel(private val repository: XtreamRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onServerUrlChange(value: String) = _uiState.update { it.copy(serverUrl = value, errorMessage = null) }
    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value, errorMessage = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun onRememberMeChange(value: Boolean) = _uiState.update { it.copy(rememberMe = value) }

    fun login() {
        val state = _uiState.value
        // Trim only for the actual request — accidental leading/trailing spaces from
        // copy-pasting credentials are a common cause of "wrong password" reports;
        // case is left untouched since Xtream credentials are case-sensitive.
        val serverUrl = state.serverUrl.trim()
        val username = state.username.trim()
        val password = state.password.trim()
        if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Completa todos los campos") }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = repository.login(serverUrl, username, password, state.rememberMe)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, loginSuccess = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = friendlyLoginError(throwable))
                }
            }
        }
    }

    /**
     * Auth failures that make it as far as a valid JSON response (wrong
     * user/pass on a well-behaved panel) already carry a readable message
     * (either the panel's own, or "Datos mal ingresados..." from
     * XtreamRepository). But some panels fail lower in the stack instead —
     * an SSL handshake on a bad URL, or a JSON parse on an HTML/empty body
     * some panels return for a bad username/password — and those exceptions'
     * raw messages ("Unable to parse TLS packet header", "Unexpected JSON
     * token at offset 0…") are meaningless to someone checking their login
     * details, so map the common ones to something actionable instead of
     * showing them as-is.
     */
    private fun friendlyLoginError(throwable: Throwable): String = when (throwable) {
        is SSLException -> "No se pudo conectar de forma segura. Verificá la URL de tu proveedor (probá con o sin \"https://\", y el puerto)."
        is SerializationException -> "El servidor no devolvió una respuesta válida. Verificá tus credenciales, respetá las mayúsculas en usuario y contraseña, y evitá dejar espacios."
        is UnknownHostException -> "No se encontró el servidor. Verificá la URL de tu proveedor."
        is ConnectException -> "No se pudo conectar al servidor. Verificá la URL y el puerto."
        is SocketTimeoutException -> "El servidor tardó demasiado en responder. Intentá de nuevo."
        else -> throwable.message ?: "No se pudo conectar al servidor"
    }
}
