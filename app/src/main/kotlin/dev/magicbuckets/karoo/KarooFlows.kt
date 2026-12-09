package dev.magicbuckets.karoo

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.HttpResponseState
import io.hammerhead.karooext.models.KarooEvent
import io.hammerhead.karooext.models.OnHttpResponse
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

fun KarooSystemService.streamDataFlow(dataTypeId: String): Flow<StreamState> = callbackFlow {
    val id = addConsumer(OnStreamState.StartStreaming(dataTypeId)) { event: OnStreamState ->
        trySendBlocking(event.state)
    }
    awaitClose { removeConsumer(id) }
}

inline fun <reified T : KarooEvent> KarooSystemService.consumerFlow(): Flow<T> = callbackFlow {
    val id = addConsumer<T> { trySend(it) }
    awaitClose { removeConsumer(id) }
}

/**
 * HTTP through the Karoo system, which uses Wi-Fi or the paired phone (Companion app),
 * so it works on a ride without Wi-Fi.
 */
suspend fun KarooSystemService.http(
    method: String,
    url: String,
    headers: Map<String, String> = emptyMap(),
    body: ByteArray? = null,
    timeoutMs: Long = 30_000,
): HttpResponseState.Complete = withTimeout(timeoutMs) {
    callbackFlow {
        val id = addConsumer(
            OnHttpResponse.MakeHttpRequest(method, url, headers, body, waitForConnection = false),
            onError = { err -> close(IllegalStateException(err)) },
        ) { event: OnHttpResponse ->
            trySend(event.state)
        }
        awaitClose { removeConsumer(id) }
    }.filterIsInstance<HttpResponseState.Complete>().first()
}
