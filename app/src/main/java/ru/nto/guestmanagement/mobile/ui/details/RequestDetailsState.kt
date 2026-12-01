package ru.nto.guestmanagement.mobile.ui.details

import ru.nto.guestmanagement.mobile.data.RequestDetails

internal data class RequestDetailsState(
    val details: RequestDetails? = null,
    val isLoading: Boolean = false,
    val loadError: Int? = null,
    val cancelError: Int? = null,
    val isOffline: Boolean = false,
    val showCancelDialog: Boolean = false,
    val isCancelling: Boolean = false,
    val sessionExpired: Boolean = false
)
