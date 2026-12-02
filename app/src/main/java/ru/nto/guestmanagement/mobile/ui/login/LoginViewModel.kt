package ru.nto.guestmanagement.mobile.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer

internal class LoginViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val sessionStorage = container.session

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    private var isSessionChecked = false

    fun onCodeChange(code: String) {
        if (_state.value.isLoading) return

        _state.update {
            it.copy(
                codeInput = code,
                isCodeValid = code.length == 4 && code.all { ch ->
                    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9'
                },
                error = ""
            )
        }
    }

    fun checkSavedSession(sessionExpired: Boolean, onLoggedIn: () -> Unit) {
        if (isSessionChecked) return
        isSessionChecked = true

        viewModelScope.launch {
            if (sessionExpired) {
                sessionStorage.clear()
            } else {
                val savedCode = sessionStorage.current()
                if (!savedCode.isNullOrBlank()) {
                    onLoggedIn()
                }
            }
        }
    }

    fun onLogInClick(onLoggedIn: () -> Unit) {
        val currentState = _state.value
        if (currentState.isLoading || !currentState.isCodeValid) return

        val codeToSend = currentState.codeInput

        _state.update {
            it.copy(isLoading = true, error = "")
        }

        viewModelScope.launch {
            when (api.auth(codeToSend)) {
                is ApiResult.Success -> {
                    sessionStorage.save(codeToSend)
                    _state.update {
                        it.copy(
                            error = "",
                            isLoading = false,
                        )
                    }
                    onLoggedIn()
                }
                ApiResult.Unauthorized -> {
                    _state.update {
                        it.copy(
                            error = "401",
                            isLoading = false,
                        )
                    }
                }
                ApiResult.Network -> {
                    _state.update {
                        it.copy(
                            error = R.string.login_error_network.toString(),
                            isLoading = false,
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            error = "other",
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }
}
