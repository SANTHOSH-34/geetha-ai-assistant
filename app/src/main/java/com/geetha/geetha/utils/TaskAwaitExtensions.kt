package com.geetha.geetha.utils

import com.google.android.gms.tasks.Task
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Extension function to await ML Kit Task completion in coroutines
 */
suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        continuation.resume(result)
    }.addOnFailureListener { exception ->
        continuation.resumeWithException(exception)
    }.addOnCanceledListener {
        continuation.resumeWithException(CancellationException("Task was cancelled"))
    }
}

/**
 * Extension function to await ListenableFuture completion in coroutines
 */
suspend fun <T> ListenableFuture<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addListener({
        try {
            continuation.resume(get())
        } catch (e: Exception) {
            continuation.resumeWithException(e)
        }
    }, java.util.concurrent.Executors.newSingleThreadExecutor())
}

