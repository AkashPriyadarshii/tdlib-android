package io.github.tdlibandroid.ktx

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class TdClientTest {

    private class FakeTdNativeClient(
        private val onSend: (TdApi.Function<*>, (TdApi.Object?) -> Unit) -> Unit = { _, handler ->
            handler(TdApi.Ok())
        }
    ) : TdClient.TdNativeClient {
        val closeCalls = AtomicInteger(0)

        override fun <T : TdApi.Object> send(function: TdApi.Function<T>, handler: (TdApi.Object?) -> Unit) {
            onSend(function, handler)
        }

        override fun sendClose() {
            closeCalls.incrementAndGet()
        }
    }

    @Test
    fun sendBeforeInitThrowsAndDoesNotLeakPending() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        var threw = false
        try {
            client.send(TdApi.GetOption("version"))
        } catch (e: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(0, client.pendingCount())
        client.close()
    }

    @Test
    fun closeBeforeInitIsSafe() {
        val client = TdClient(filesDir = "/tmp/tdlib-test")
        client.close()
        client.close()
        assertEquals(0, client.pendingCount())
    }

    @Test
    fun sendAfterCloseThrowsAndDoesNotLeakPending() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        client.close()
        var threw = false
        try {
            client.send(TdApi.GetOption("version"))
        } catch (e: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(0, client.pendingCount())
    }

    @Test
    fun closeIsIdempotentAndSendsCloseAtMostOnce() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val fake = FakeTdNativeClient()
        client.initWith(
            setLogLevel = {},
            createClient = { _, _, _ -> fake }
        )

        client.close()
        client.close()
        assertEquals(1, fake.closeCalls.get())

        var threw = false
        try {
            client.send(TdApi.GetOption("version"))
        } catch (e: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(0, client.pendingCount())
    }

    @Test
    fun doubleInitGuardCreatesClientOnce() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val createCalls = AtomicInteger(0)
        val fake = FakeTdNativeClient()

        client.initWith(
            setLogLevel = {},
            createClient = { _, _, _ ->
                createCalls.incrementAndGet()
                fake
            }
        )
        client.initWith(
            setLogLevel = {},
            createClient = { _, _, _ ->
                createCalls.incrementAndGet()
                fake
            }
        )

        assertEquals(1, createCalls.get())
        client.close()
    }

    @Test
    fun initAfterCloseDoesNotCreateClient() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val createCalls = AtomicInteger(0)
        client.close()

        client.initWith(
            setLogLevel = {},
            createClient = { _, _, _ ->
                createCalls.incrementAndGet()
                FakeTdNativeClient()
            }
        )

        assertEquals(0, createCalls.get())
    }

    @Test
    fun initRacingWithCloseClosesLateClientAndNeverAcceptsSend() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val enteredCreate = CountDownLatch(1)
        val allowCreateReturn = CountDownLatch(1)
        val fake = FakeTdNativeClient()

        val initThread = Thread {
            client.initWith(
                setLogLevel = {},
                createClient = { _, _, _ ->
                    enteredCreate.countDown()
                    check(allowCreateReturn.await(5, TimeUnit.SECONDS))
                    fake
                }
            )
        }
        initThread.start()
        assertTrue(enteredCreate.await(5, TimeUnit.SECONDS))

        client.close()
        assertEquals(0, fake.closeCalls.get())

        allowCreateReturn.countDown()
        initThread.join(5000)
        assertFalse(initThread.isAlive)
        assertEquals(1, fake.closeCalls.get())

        var threw = false
        try {
            client.send(TdApi.GetOption("version"))
        } catch (e: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(0, client.pendingCount())
    }

    @Test
    fun exceptionHandlersEmitToErrorsFlow() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val received = mutableListOf<Throwable>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.errors.take(2).toList(received)
        }
        var updateErrorHandler: ((Throwable) -> Unit)? = null
        var defaultErrorHandler: ((Throwable) -> Unit)? = null

        client.initWith(
            setLogLevel = {},
            createClient = { _, onUpdateError, onDefaultError ->
                updateErrorHandler = onUpdateError
                defaultErrorHandler = onDefaultError
                FakeTdNativeClient()
            }
        )

        val updateError = IllegalStateException("update boom")
        val defaultError = IllegalArgumentException("default boom")
        updateErrorHandler!!.invoke(updateError)
        defaultErrorHandler!!.invoke(defaultError)

        collectJob.join()
        assertEquals(2, received.size)
        assertSame(updateError, received[0])
        assertSame(defaultError, received[1])
        client.close()
    }

    @Test
    fun sendCompletesExceptionallyOnNullErrorMessage() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val fake = FakeTdNativeClient { function, handler ->
            if (function is TdApi.SetTdlibParameters) {
                handler(TdApi.Ok())
            } else {
                handler(TdApi.Error().apply {
                    code = 500
                    message = null
                })
            }
        }
        client.initWith(
            setLogLevel = {},
            createClient = { _, _, _ -> fake }
        )
        client.awaitInit()

        var caught: TdException? = null
        try {
            client.send(TdApi.GetOption("version"))
        } catch (e: TdException) {
            caught = e
        }
        assertEquals(500, caught?.code)
        assertEquals("", caught?.message)
        assertEquals(0, client.pendingCount())
        client.close()
    }

    @Test
    fun authStateFlowFiltersAndMapsAuthUpdates() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val states = mutableListOf<TdApi.AuthorizationState>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.authStateFlow().take(2).toList(states)
        }

        client.emitUpdate(TdApi.UpdateOption().apply { name = "ignored" })
        client.emitUpdate(TdApi.UpdateAuthorizationState().apply {
            authorizationState = TdApi.AuthorizationStateWaitPhoneNumber()
        })
        client.emitUpdate(TdApi.UpdateAuthorizationState().apply {
            authorizationState = TdApi.AuthorizationStateReady()
        })

        job.join()
        assertEquals(2, states.size)
        assertTrue(states[0] is TdApi.AuthorizationStateWaitPhoneNumber)
        assertTrue(states[1] is TdApi.AuthorizationStateReady)
        client.close()
    }

    @Test
    fun awaitReadySuspendsUntilAuthorizationStateReady() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val ready = CompletableDeferred<Unit>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.awaitReady()
            ready.complete(Unit)
        }

        client.emitUpdate(TdApi.UpdateAuthorizationState().apply {
            authorizationState = TdApi.AuthorizationStateWaitPhoneNumber()
        })
        assertFalse(ready.isCompleted)

        client.emitUpdate(TdApi.UpdateAuthorizationState().apply {
            authorizationState = TdApi.AuthorizationStateReady()
        })
        job.join()
        assertTrue(ready.isCompleted)
        client.close()
    }

    @Test
    fun updatesOfFiltersByUpdateType() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val options = mutableListOf<TdApi.UpdateOption>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.updatesOf<TdApi.UpdateOption>().take(1).toList(options)
        }

        client.emitUpdate(TdApi.UpdateAuthorizationState().apply {
            authorizationState = TdApi.AuthorizationStateWaitPhoneNumber()
        })
        client.emitUpdate(TdApi.UpdateOption().apply { name = "version" })

        job.join()
        assertEquals(1, options.size)
        assertEquals("version", options[0].name)
        client.close()
    }

    @Test
    fun trackFileEmitsFinalCompletedUpdateAndCompletes() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val tracked = mutableListOf<TdApi.File>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.trackFile(fileId = 42).toList(tracked)
        }

        // Unrelated file id is ignored
        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 99
                local = TdApi.LocalFile().apply { isDownloadingActive = true }
                remote = TdApi.RemoteFile().apply { isUploadingActive = false }
            }
        })
        // Active download update
        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 42
                local = TdApi.LocalFile().apply { isDownloadingActive = true }
                remote = TdApi.RemoteFile().apply { isUploadingActive = false }
            }
        })
        // Final completed update must still be emitted before flow completes
        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 42
                local = TdApi.LocalFile().apply { isDownloadingActive = false }
                remote = TdApi.RemoteFile().apply { isUploadingActive = false }
            }
        })

        job.join()
        assertEquals(2, tracked.size)
        assertTrue(tracked[0].local.isDownloadingActive)
        assertFalse(tracked[1].local.isDownloadingActive)
        assertFalse(tracked[1].remote.isUploadingActive)
        client.close()
    }

    @Test
    fun trackFileHandlesNullFileAndNullLocalRemote() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val tracked = mutableListOf<TdApi.File>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.trackFile(fileId = 42).toList(tracked)
        }

        client.emitUpdate(TdApi.UpdateFile().apply { file = null })
        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 42
                local = null
                remote = null
            }
        })

        job.join()
        assertEquals(1, tracked.size)
        assertEquals(42, tracked[0].id)
        client.close()
    }

    @Test
    fun trackFileContinuesWhileRemoteUploadingWithNullLocal() = runTest {
        val client = TdClient(filesDir = "/tmp/tdlib-test", dispatcher = UnconfinedTestDispatcher(testScheduler))
        val tracked = mutableListOf<TdApi.File>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            client.trackFile(fileId = 42).toList(tracked)
        }

        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 42
                local = null
                remote = TdApi.RemoteFile().apply { isUploadingActive = true }
            }
        })
        client.emitUpdate(TdApi.UpdateFile().apply {
            file = TdApi.File().apply {
                id = 42
                local = null
                remote = TdApi.RemoteFile().apply { isUploadingActive = false }
            }
        })

        job.join()
        assertEquals(2, tracked.size)
        assertTrue(tracked[0].remote.isUploadingActive)
        assertFalse(tracked[1].remote.isUploadingActive)
        client.close()
    }
}
