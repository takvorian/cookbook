package de.tiktak.cookbook.ui.common

import kotlinx.coroutines.CancellationException

/** Like [runCatching], but never swallows coroutine cancellation. */
suspend fun <T> resultOf(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        Result.failure(failure)
    }
