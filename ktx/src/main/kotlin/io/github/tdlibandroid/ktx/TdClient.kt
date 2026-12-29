package io.github.tdlibandroid.ktx

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Kotlin Coroutines wrapper for TDLib.
 * Thread-safe. Lifecycle-aware. Zero opinion on auth or app structure.
 *
 * Usage:
 *   val client = TdClient(filesDir = context.filesDir.absolutePath + "/tdlib")
 *   client.init()
 *   client.updates.collect { update -> /* handle update */ }
 *   val option = client.send(TdApi.GetOption("version"))
 *   client.close()
 */
class TdClient(
    private val filesDir: String,
    private val verbosityLevel: Int = 0,   // 0=FATAL, 1=ERROR, 2=WARN, 5=DEBUG
    private val apiId: Int = 0,
    private val apiHash: String = "",
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    // Update stream — hot SharedFlow, 0 replay (stateless), unlimited buffer
    private val _updates = MutableSharedFlow<TdApi.Update>(
        extraBufferCapacity = Channel.UNLIMITED
    )
    val updates: SharedFlow<TdApi.Update> = _updates.asSharedFlow()

    // Error stream for async initialization / background TDLib errors
    private val _errors = MutableSharedFlow<Throwable>(
        extraBufferCapacity = Channel.UNLIMITED
    )
    val errors: SharedFlow<Throwable> = _errors.asSharedFlow()

    private enum class State {
        NEW,
        INITING,
        OPEN,
        CLOSED
    }

    internal interface TdNativeClient {
        fun <T : TdApi.Object> send(function: TdApi.Function<T>, handler: (TdApi.Object?) -> Unit)
        fun sendClose()
    }

    private class RealTdNativeClient(private val client: Client) : TdNativeClient {
        override fun <T : TdApi.Object> send(function: TdApi.Function<T>, handler: (TdApi.Object?) -> Unit) {
            client.send(function) { result -> handler(result) }
        }

        override fun sendClose() {
            client.send(TdApi.Close(), null, null)
        }
    }

    private data class PendingRequest(
        val id: Long,
        val deferred: CompletableDeferred<TdApi.Object>,
        val client: TdNativeClient
    )

    // Pending request map: requestId → CompletableDeferred<TdApi.Object>
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<TdApi.Object>>()
    private val requestId = AtomicLong(0)
    private val stateLock = Any()
    private var state: State = State.NEW
    private var nativeClient: TdNativeClient? = null
    private val initDeferred = CompletableDeferred<Unit>()

    /**
     * Initialize TDLib. Must be called before any send().
     * Safe to call multiple times; subsequent calls are no-ops.
     * Sets up native client, log level, and database path.
     */
    fun init() {
        initWith()
    }

    internal fun initWith(
        setLogLevel: () -> Unit = { Client.execute(TdApi.SetLogVerbosityLevel(verbosityLevel)) },
        createClient: (
            updateHandler: (TdApi.Object?) -> Unit,
            updateExceptionHandler: (Throwable) -> Unit,
            defaultExceptionHandler: (Throwable) -> Unit
        ) -> TdNativeClient = { onUpdate, onUpdateError, onDefaultError ->
            RealTdNativeClient(
                Client.create(
                    { update -> onUpdate(update) },
                    { throwable -> onUpdateError(throwable) },
                    { throwable -> onDefaultError(throwable) }
                )
            )
        }
    ) {
        synchronized(stateLock) {
            if (state != State.NEW) return
            state = State.INITING
        }

        val createdClient = try {
            try {
                setLogLevel()
            } catch (e: Exception) {
                _errors.tryEmit(e)
            }
            createClient(
                { update ->
                    if (update is TdApi.Update) {
                        _updates.tryEmit(update)
                    }
                },
                { throwable ->
                    _errors.tryEmit(throwable)
                },
                { throwable ->
                    _errors.tryEmit(throwable)
                }
            )
        } catch (t: Throwable) {
            synchronized(stateLock) {
                if (state == State.INITING) {
                    state = State.CLOSED
                }
            }
            scope.cancel()
            initDeferred.completeExceptionally(t)
            _errors.tryEmit(t)
            throw t
        }

        val assigned = synchronized(stateLock) {
            if (state == State.INITING) {
                nativeClient = createdClient
                state = State.OPEN
                true
            } else {
                false
            }
        }
        if (!assigned) {
            sendCloseQuietly(createdClient)
            return
        }

        // Set TDLib database directory
        scope.launch {
            try {
                send(TdApi.SetTdlibParameters(
                    /* useTestDc = */ false,
                    /* databaseDirectory = */ filesDir,
                    /* filesDirectory = */ "$filesDir/files",
                    /* databaseEncryptionKey = */ ByteArray(0),
                    /* useFileDatabase = */ true,
                    /* useChatInfoDatabase = */ true,
                    /* useMessageDatabase = */ true,
                    /* useSecretChats = */ false,
                    /* apiId = */ apiId,
                    /* apiHash = */ apiHash,
                    /* systemLanguageCode = */ "en",
                    /* deviceModel = */ android.os.Build.MODEL,
                    /* systemVersion = */ android.os.Build.VERSION.RELEASE,
                    /* applicationVersion = */ "1.0"
                ))
                initDeferred.complete(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isClosed()) {
                    _errors.tryEmit(e)
                    initDeferred.completeExceptionally(e)
                }
            }
        }
    }

    /**
     * Suspends until initial SetTdlibParameters completes, or rethrows any initialization error.
     */
    suspend fun awaitInit() {
        initDeferred.await()
    }

    /**
     * Send a TDLib function and suspend until response arrives.
     * Throws TdException on TdApi.Error response.
     * Thread-safe — can be called from any coroutine.
     *
     * @throws IllegalStateException if init() has not been called or client is closed
     * @throws TdException if TDLib returns TdApi.Error
     * @throws CancellationException if coroutine is cancelled before response
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): T {
        val request = synchronized(stateLock) {
            when (state) {
                State.NEW, State.INITING ->
                    throw IllegalStateException("TdClient not initialized. Call init() first.")
                State.CLOSED ->
                    throw IllegalStateException("TdClient is closed.")
                State.OPEN -> {
                    val client = nativeClient
                        ?: throw IllegalStateException("TdClient not initialized. Call init() first.")
                    val id = requestId.incrementAndGet()
                    val deferred = CompletableDeferred<TdApi.Object>()
                    pending[id] = deferred
                    PendingRequest(id, deferred, client)
                }
            }
        }
        request.deferred.invokeOnCompletion { pending.remove(request.id) }

        try {
            request.client.send(function) { result ->
                when (result) {
                    is TdApi.Error -> request.deferred.completeExceptionally(
                        TdException(result.code, result.message)
                    )
                    null -> request.deferred.completeExceptionally(
                        IllegalStateException("TDLib returned null response.")
                    )
                    else -> request.deferred.complete(result)
                }
            }
        } catch (t: Throwable) {
            pending.remove(request.id)
            request.deferred.cancel()
            throw t
        }

        return request.deferred.await() as T
    }

    /**
     * Close TDLib client and release all resources.
     * Idempotent. After close(), this instance cannot be reused.
     */
    fun close() {
        val clientToClose: TdNativeClient?
        val pendingToCancel: List<CompletableDeferred<TdApi.Object>>
        synchronized(stateLock) {
            if (state == State.CLOSED) return
            state = State.CLOSED
            clientToClose = nativeClient
            nativeClient = null
            pendingToCancel = pending.values.toList()
            pending.clear()
        }
        initDeferred.cancel(CancellationException("TdClient closed"))
        scope.cancel()
        pendingToCancel.forEach { deferred ->
            deferred.completeExceptionally(CancellationException("TdClient closed"))
        }
        if (clientToClose != null) {
            sendCloseQuietly(clientToClose)
        }
    }

    private fun isClosed(): Boolean = synchronized(stateLock) { state == State.CLOSED }

    private fun sendCloseQuietly(client: TdNativeClient) {
        try {
            client.sendClose()
        } catch (e: Exception) {
            _errors.tryEmit(e)
        }
    }

    internal fun emitUpdate(update: TdApi.Update): Boolean = _updates.tryEmit(update)

    internal fun pendingCount(): Int = pending.size
}

/**
 * Exception thrown when TDLib returns TdApi.Error.
 */
class TdException(val code: Int, message: String?) : Exception(message.orEmpty()) {
    override val message: String = message.orEmpty()
    val isFloodWait: Boolean
        get() = message.startsWith(FLOOD_WAIT_PREFIX, ignoreCase = true) ||
            (code == 429 && RETRY_AFTER_REGEX.containsMatchIn(message))
    val floodWaitSeconds: Long
        get() = when {
            message.startsWith(FLOOD_WAIT_PREFIX, ignoreCase = true) ->
                message.substring(FLOOD_WAIT_PREFIX.length).trim().toIntOrNull()?.toLong() ?: 0L
            code == 429 ->
                RETRY_AFTER_REGEX.find(message)?.groupValues?.get(1)?.toIntOrNull()?.toLong() ?: 0L
            else -> 0L
        }
    val isUnauthorized: Boolean get() = code == 401

    private companion object {
        const val FLOOD_WAIT_PREFIX = "FLOOD_WAIT_"
        val RETRY_AFTER_REGEX = Regex("""retry\s+after\s+(\d+)""", RegexOption.IGNORE_CASE)
    }
}

/**
 * Returns a Flow of authorization states.
 */
fun TdClient.authStateFlow(): Flow<TdApi.AuthorizationState> =
    updates.filterIsInstance<TdApi.UpdateAuthorizationState>().map { it.authorizationState }

/**
 * Suspends until TDLib reaches AuthorizationStateReady.
 */
suspend fun TdClient.awaitReady() {
    authStateFlow().filter { it is TdApi.AuthorizationStateReady }.first()
}

/**
 * Returns a Flow of a specific update type.
 */
inline fun <reified T : TdApi.Update> TdClient.updatesOf(): Flow<T> =
    updates.filterIsInstance<T>()

/**
 * Returns a Flow that tracks the progress of a specific file download/upload.
 * The flow completes automatically when the file transfer finishes.
 */
fun TdClient.trackFile(fileId: Int): Flow<TdApi.File> =
    updatesOf<TdApi.UpdateFile>()
        .mapNotNull { it.file }
        .filter { it.id == fileId }
        .transformWhile {
            emit(it)
            (it.local?.isDownloadingActive == true) || (it.remote?.isUploadingActive == true)
        }
