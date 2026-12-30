package com.weatherplan.app.domain.model

/**
 * Why a data request failed, in domain terms. The repository translates library
 * exceptions (OkHttp, Retrofit, serialization) into these, so the ViewModel never
 * depends on networking libraries.
 */
sealed class DataError(cause: Throwable) : Exception(cause) {
    class NoConnection(cause: Throwable) : DataError(cause)
    class Server(cause: Throwable) : DataError(cause)
    class Unknown(cause: Throwable) : DataError(cause)
}
