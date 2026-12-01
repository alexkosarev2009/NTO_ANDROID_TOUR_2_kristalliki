package ru.nto.guestmanagement.mobile.ui.details

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.form.RequestFormState
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate

internal class RequestDetailsViewModel(
    private val container: AppContainer,
    private val requestId: Long,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val refreshGate = RefreshGate()

    var state by mutableStateOf(RequestDetailsState())
        private set

    fun refresh() {
        refreshGate.launch(viewModelScope) {
            if (state.isCancelling || state.sessionExpired) return@launch

            state = state.copy(isLoading = true)

            try {
                val code = container.session.current()
                val result = if (code == null) ApiResult.Unauthorized
                else api.get(code, requestId)

                when (result) {
                    is ApiResult.Success -> {
                        state = state.copy(
                            details = result.value,
                            loadError = null,
                            isOffline = false,
                            showCancelDialog = state.showCancelDialog &&
                                    result.value.status == RequestStatus.PENDING,
                        )
                    }

                    ApiResult.Unauthorized -> expireSession()
                    else -> showLoadError()
                }
            } catch (_: IOException) {
                showLoadError()
            } finally {
                state = state.copy(isLoading = false)
            }
        }
    }

    fun openCancelDialog() {
        if (canCancel()) {
            state = state.copy(showCancelDialog = true)
        }
    }

    fun closeCancelDialog() {
        state = state.copy(showCancelDialog = false)
    }

    fun cancelRequest() {
        if (!state.showCancelDialog || !canCancel()) return

        state = state.copy(
            showCancelDialog = false,
            isCancelling = true,
            cancelError = null,
        )

        viewModelScope.launch {
            var reloadDetails = false

            try {
                val code = container.session.current()
                val result = if (code == null) ApiResult.Unauthorized
                else api.cancel(code, requestId)

                when (result) {
                    is ApiResult.Success -> {
                        state = state.copy(details = result.value, cancelError = null)
                    }

                    is ApiResult.Conflict -> {
                        state = state.copy(cancelError = R.string.details_cancel_conflict)
                        reloadDetails = true
                    }

                    ApiResult.Unauthorized -> expireSession()

                    ApiResult.Network, is ApiResult.Failure -> {
                        state = state.copy(cancelError = R.string.details_cancel_network)
                    }

                    else -> {
                        state = state.copy(cancelError = R.string.details_cancel_other)
                    }
                }
            } catch (_: IOException) {
                state = state.copy(cancelError = R.string.details_cancel_network)
            } finally {
                state = state.copy(isCancelling = false)
            }

            if (reloadDetails) refresh()
        }
    }

    private fun canCancel(): Boolean {
        return state.details?.status == RequestStatus.PENDING &&
                !state.isLoading && !state.isCancelling && !state.sessionExpired
    }

    private fun showLoadError() {
        state = if (state.details == null) {
            state.copy(loadError = R.string.details_error, isOffline = false)
        } else {
            state.copy(loadError = null, isOffline = true)
        }
    }

    private suspend fun expireSession() {
        container.session.clear()
        state = state.copy(sessionExpired = true, showCancelDialog = false)
    }
}