package ui.auth

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.scent.project.domain.model.AuthUser
import org.scent.project.domain.usecase.LoginUseCase
import org.scent.project.domain.usecase.RegisterUseCase
import ui.base.BaseViewModel
import ui.base.UiState

/** Validation lives in [LoginUseCase] and [RegisterUseCase]; this only tracks the request and ignores repeat taps. */
class AuthViewModel(
    private val loginUseCase: LoginUseCase,
    private val registerUseCase: RegisterUseCase,
) : BaseViewModel() {
    private val _loginState = MutableStateFlow<UiState<AuthUser>>(UiState.Idle)
    val loginState: StateFlow<UiState<AuthUser>> = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow<UiState<AuthUser>>(UiState.Idle)
    val registerState: StateFlow<UiState<AuthUser>> = _registerState.asStateFlow()

    fun login(
        email: String,
        password: String,
    ) {
        if (_loginState.value is UiState.Loading) return
        // Set before launch, so a second tap in the same frame already sees Loading.
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            loginUseCase(email, password).handleResult(
                onSuccess = { user -> _loginState.value = UiState.Success(user) },
                onError = { error -> _loginState.value = UiState.Error(error) },
            )
        }
    }

    fun register(
        username: String,
        email: String,
        displayName: String,
        password: String,
    ) {
        if (_registerState.value is UiState.Loading) return
        _registerState.value = UiState.Loading
        viewModelScope.launch {
            registerUseCase(email, password, username, displayName).handleResult(
                onSuccess = { user -> _registerState.value = UiState.Success(user) },
                onError = { error -> _registerState.value = UiState.Error(error) },
            )
        }
    }

    fun resetState() {
        _loginState.value = UiState.Idle
        _registerState.value = UiState.Idle
    }
}
