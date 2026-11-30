package com.jellio.tv.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jellio.tv.data.ForgotPasswordConfig
import com.jellio.tv.data.ForgotPasswordFlow
import com.jellio.tv.data.JellioRepository
import com.jellio.tv.data.forgotPasswordFlowFor
import com.jellio.tv.data.LoginFailure
import com.jellio.tv.data.LoginResult
import com.jellio.tv.data.loginFailureOf
import com.jellio.tv.data.model.UserDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import javax.inject.Inject

enum class LoginMode { CHECKING, SERVER_ENTRY, PROFILE_PICKER, MANUAL, FORGOT_USERNAME, FORGOT_PIN, FORGOT_URL, FORGOT_EMAIL_SENT, QUICK_CONNECT }

data class RememberedProfile(val userId: String, val name: String, val primaryImageTag: String?, val accessToken: String? = null)

data class LoginUiState(
    val mode: LoginMode = LoginMode.CHECKING,
    val serverAddress: String = "",
    val remembered: List<RememberedProfile> = emptyList(),
    val publicOnly: List<UserDto> = emptyList(),
    val busyUserId: String? = null,
    val manualPrefillUsername: String = "",
    val canReturnToProfiles: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val quickConnectCode: String? = null,
    val forgotPasswordUsername: String = "",
    val isRequestingReset: Boolean = false,
    val isRedeemingReset: Boolean = false,
    val resetStatus: String? = null,
    val forgotPasswordUrl: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: JellioRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var forgotUrlServer: String? = null
    private var forgotConfig: ForgotPasswordConfig? = null

    fun start() {
        loadProfiles(_uiState.value.serverAddress)
    }

    // Once per server address; never blocks the screen, failures stay silent.
    private fun loadForgotUrl(serverAddress: String) {
        if (forgotUrlServer == serverAddress) return
        forgotUrlServer = serverAddress
        forgotConfig = null
        viewModelScope.launch {
            val config = repository.getForgotPasswordConfig()
            if (forgotUrlServer == serverAddress) forgotConfig = config
        }
    }

    private fun loadProfiles(knownServerAddress: String) {
        viewModelScope.launch {
            _uiState.value = LoginUiState(mode = LoginMode.CHECKING)
            val serverAddress = knownServerAddress.ifEmpty { repository.knownServerAddress().orEmpty() }
            if (serverAddress.isEmpty()) {
                _uiState.value = LoginUiState(mode = LoginMode.SERVER_ENTRY, serverAddress = "")
                return@launch
            }

            val remembered = repository.getRememberedUsers(serverAddress).map { (userId, entry) ->
                RememberedProfile(userId, entry.name, entry.primaryImageTag, entry.accessToken)
            }
            var publicUsers = emptyList<UserDto>()
            var liveRemembered = remembered
            try {
                publicUsers = repository.getPublicUsers(serverAddress)
                val publicIds = publicUsers.mapNotNull { it.Id }.toSet()
                val stale = remembered.filterNot { it.userId in publicIds }
                stale.forEach { repository.forgetRememberedUser(serverAddress, it.userId) }
                liveRemembered = remembered - stale.toSet()
            } catch (err: Exception) {
            }
            val rememberedIds = liveRemembered.map { it.userId }.toSet()
            val publicOnly = publicUsers.filter { it.Id !in rememberedIds }

            loadForgotUrl(serverAddress)
            val handoff = LoginHandoff.take()
            val notice = LoginHandoff.takeNotice()
            _uiState.value = if (handoff != null) {
                LoginUiState(
                    mode = LoginMode.MANUAL,
                    serverAddress = serverAddress,
                    remembered = liveRemembered,
                    publicOnly = publicOnly,
                    manualPrefillUsername = handoff,
                    canReturnToProfiles = liveRemembered.isNotEmpty() || publicOnly.isNotEmpty(),
                    error = notice,
                )
            } else if (liveRemembered.isEmpty() && publicOnly.isEmpty()) {
                LoginUiState(mode = LoginMode.MANUAL, serverAddress = serverAddress, error = notice)
            } else {
                LoginUiState(
                    mode = LoginMode.PROFILE_PICKER,
                    serverAddress = serverAddress,
                    remembered = liveRemembered,
                    publicOnly = publicOnly,
                    canReturnToProfiles = true,
                    error = notice,
                )
            }
        }
    }

    fun submitServerAddress(serverAddress: String) {
        if (serverAddress.isBlank()) {
            _uiState.value = _uiState.value.copy(error = com.jellio.tv.data.i18n.Strings.get("auth_enter_server"))
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(mode = LoginMode.CHECKING, error = null)
            repository.resolveServerAddress(serverAddress)
                .onSuccess { loadProfiles(it) }
                .onFailure {
                    _uiState.value = LoginUiState(mode = LoginMode.SERVER_ENTRY, serverAddress = serverAddress, error = loginFailureOf(it, LoginFailure.SERVER_UNREACHABLE).message())
                }
        }
    }

    fun quickSignIn(userId: String) {
        val serverAddress = _uiState.value.serverAddress
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busyUserId = userId)
            when (val result = repository.quickSignIn(serverAddress, userId)) {
                is LoginResult.Success -> Unit
                is LoginResult.Failure -> {
                    val name = _uiState.value.remembered.firstOrNull { it.userId == userId }?.name.orEmpty()
                    _uiState.value = _uiState.value.copy(
                        mode = LoginMode.MANUAL,
                        busyUserId = null,
                        manualPrefillUsername = name,
                        error = result.reason.message(),
                        remembered = _uiState.value.remembered.filterNot { it.userId == userId },
                    )
                }
            }
        }
    }

    fun forgetRememberedUser(userId: String) {
        val serverAddress = _uiState.value.serverAddress
        _uiState.value = _uiState.value.copy(remembered = _uiState.value.remembered.filterNot { it.userId == userId })
        viewModelScope.launch { repository.forgetRememberedUser(serverAddress, userId) }
    }

    fun selectPublicUser(user: UserDto) {
        val hasPassword = user.HasPassword != false && user.HasConfiguredPassword != false
        if (!hasPassword) {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(busyUserId = user.Id)
                when (val result = repository.connectAndLogin(_uiState.value.serverAddress, user.Name, "")) {
                    is LoginResult.Success -> Unit
                    is LoginResult.Failure -> _uiState.value = _uiState.value.copy(
                        mode = LoginMode.MANUAL,
                        busyUserId = null,
                        manualPrefillUsername = user.Name,
                        error = result.reason.message(),
                    )
                }
            }
        } else {
            _uiState.value = _uiState.value.copy(mode = LoginMode.MANUAL, manualPrefillUsername = user.Name, error = null)
        }
    }

    fun avatarUrl(userId: String, tag: String?): String {
        val token = _uiState.value.remembered.firstOrNull { it.userId == userId }?.accessToken
        return repository.userImageUrl(_uiState.value.serverAddress, userId, tag, accessToken = token)
    }

    fun showManualForm() {
        _uiState.value = _uiState.value.copy(mode = LoginMode.MANUAL, manualPrefillUsername = "", error = null)
    }

    fun backToProfiles() {
        loadProfiles(_uiState.value.serverAddress)
    }

    fun showForgotPassword(prefillUsername: String) {
        val url = forgotConfig?.url
        if (forgotPasswordFlowFor(forgotConfig) == ForgotPasswordFlow.QR_URL && url != null) {
            _uiState.value = _uiState.value.copy(mode = LoginMode.FORGOT_URL, forgotPasswordUrl = url, forgotPasswordUsername = prefillUsername)
            return
        }
        _uiState.value = _uiState.value.copy(
            mode = LoginMode.FORGOT_USERNAME,
            forgotPasswordUsername = prefillUsername,
            resetStatus = null,
        )
    }

    fun requestPasswordReset(username: String) {
        if (username.isBlank()) {
            _uiState.value = _uiState.value.copy(resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_enter_username"))
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRequestingReset = true, resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_sending"))
            val emailMode = forgotPasswordFlowFor(forgotConfig) == ForgotPasswordFlow.EMAIL
            val ok = repository.requestPasswordReset(_uiState.value.serverAddress, username, neutralOnClientError = emailMode)
            _uiState.value = if (ok && emailMode) {
                _uiState.value.copy(
                    mode = LoginMode.FORGOT_EMAIL_SENT,
                    forgotPasswordUsername = username,
                    isRequestingReset = false,
                    resetStatus = null,
                )
            } else if (ok) {
                _uiState.value.copy(
                    mode = LoginMode.FORGOT_PIN,
                    forgotPasswordUsername = username,
                    isRequestingReset = false,
                    resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_reset_code_sent"),
                )
            } else {
                _uiState.value.copy(isRequestingReset = false, resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_reset_request_error"))
            }
        }
    }

    fun redeemPasswordReset(pin: String, newPassword: String, confirmPassword: String) {
        if (pin.isBlank() || newPassword.isBlank()) {
            _uiState.value = _uiState.value.copy(resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_enter_code_and_password"))
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.value = _uiState.value.copy(resetStatus = com.jellio.tv.data.i18n.Strings.get("settings_passwords_mismatch"))
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRedeemingReset = true, resetStatus = com.jellio.tv.data.i18n.Strings.get("auth_resetting"))
            when (val result = repository.redeemPasswordReset(_uiState.value.serverAddress, _uiState.value.forgotPasswordUsername, pin, newPassword)) {
                is LoginResult.Success -> Unit
                is LoginResult.Failure -> _uiState.value = _uiState.value.copy(isRedeemingReset = false, resetStatus = result.reason.message())
            }
        }
    }

    fun cancelForgotPassword() {
        _uiState.value = _uiState.value.copy(
            mode = LoginMode.MANUAL,
            manualPrefillUsername = _uiState.value.forgotPasswordUsername,
            resetStatus = null,
            error = null,
        )
    }

    fun login(serverAddress: String, username: String, password: String) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = repository.connectAndLogin(serverAddress, username, password)) {
                is LoginResult.Success -> Unit
                is LoginResult.Failure -> _uiState.value = _uiState.value.copy(isLoading = false, error = result.reason.message())
            }
        }
    }
private var quickConnectJob: kotlinx.coroutines.Job? = null

    fun startQuickConnect() {
        val serverAddress = _uiState.value.serverAddress
        if (serverAddress.isBlank()) return
        quickConnectJob?.cancel()
        quickConnectJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                mode = LoginMode.QUICK_CONNECT,
                isLoading = true,
                error = null,
                quickConnectCode = null,
            )
            val result = repository.initiateQuickConnect(serverAddress)
            if (result == null || result.Code.isNullOrBlank() || result.Secret.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = com.jellio.tv.data.i18n.Strings.get("auth_quick_connect_start_error"),
                )
                return@launch
            }
            val secret = result.Secret
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                quickConnectCode = result.Code,
            )
            while (isActive) {
                kotlinx.coroutines.delay(2000L)
                val check = repository.checkQuickConnect(secret)
                if (check?.Authenticated == true) {
                    _uiState.value = _uiState.value.copy(isLoading = true)
                    when (val authResult = repository.authenticateWithQuickConnect(serverAddress, secret)) {
                        is LoginResult.Success -> {
                            return@launch
                        }
                        is LoginResult.Failure -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = authResult.reason.message(),
                            )
                            return@launch
                        }
                    }
                }
            }
        }
    }

    fun cancelQuickConnect() {
        quickConnectJob?.cancel()
        quickConnectJob = null
        _uiState.value = _uiState.value.copy(
            mode = if (_uiState.value.canReturnToProfiles) LoginMode.PROFILE_PICKER else LoginMode.MANUAL,
            isLoading = false,
            quickConnectCode = null,
            error = null,
        )
    }

    override fun onCleared() {
        super.onCleared()
        quickConnectJob?.cancel()
    }
}

fun LoginFailure.message(): String = com.jellio.tv.data.i18n.Strings.get(key)

object LoginHandoff {
    @Volatile private var username: String? = null
    @Volatile private var notice: String? = null

    fun put(name: String) {
        username = name
    }

    fun take(): String? = username.also { username = null }

    // Shown on the sign-in form after the server ended the session.
    fun putNotice(message: String) {
        notice = message
    }

    fun takeNotice(): String? = notice.also { notice = null }
}
