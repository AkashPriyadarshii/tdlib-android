package io.github.tdlibandroid.sample

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.github.tdlibandroid.ktx.TdClient
import io.github.tdlibandroid.ktx.awaitReady
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi

/**
 * Minimal sample app demonstrating tdlib-android:ktx wrapper usage.
 * Flow: loadLibrary -> subscribe -> initialize -> authenticate -> get option.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var client: TdClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        System.loadLibrary("tdjni")

        client = TdClient(
            filesDir = filesDir.absolutePath + "/tdlib",
            apiId = TELEGRAM_API_ID,
            apiHash = TELEGRAM_API_HASH
        )

        // 1. Collect updates before init() so early AuthorizationState events are not dropped.
        lifecycleScope.launch {
            client.updates.collect { update ->
                Log.d(TAG, "Received update: ${update.javaClass.simpleName}")
                handleAuthStates(update)
            }
        }

        // 2. Observe async initialization and background TDLib errors.
        lifecycleScope.launch {
            client.errors.collect { error ->
                Log.e(TAG, "TDLib error", error)
            }
        }

        // 3. Fetch basic system info post auth completion.
        lifecycleScope.launch {
            try {
                client.awaitReady()
                Log.d(TAG, "TDLib client is Ready!")

                // Get Option "version" from JNI
                val response = client.send(TdApi.GetOption("version"))
                if (response is TdApi.OptionValueString) {
                    Log.d(TAG, "Connected to TDLib version: ${response.value}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during option fetch", e)
            }
        }

        client.init()
    }

    /**
     * Handle authorization states requested by JNI wrapper.
     */
    private fun handleAuthStates(update: TdApi.Update) {
        if (update is TdApi.UpdateAuthorizationState) {
            when (update.authorizationState) {
                is TdApi.AuthorizationStateWaitPhoneNumber -> {
                    // Send phone number (in actual apps, prompt user here)
                    Log.d(TAG, "State: Waiting for phone number. Send via client.send(...)")
                }
                is TdApi.AuthorizationStateWaitCode -> {
                    // Send verification code (in actual apps, prompt user here)
                    Log.d(TAG, "State: Waiting for OTP code.")
                }
                is TdApi.AuthorizationStateReady -> {
                    Log.d(TAG, "State: Authorized successfully.")
                }
                is TdApi.AuthorizationStateLoggingOut -> {
                    Log.d(TAG, "State: Logging out.")
                }
                is TdApi.AuthorizationStateClosing -> {
                    Log.d(TAG, "State: Closing.")
                }
                is TdApi.AuthorizationStateClosed -> {
                    Log.d(TAG, "State: Closed.")
                }
            }
        }
    }

    override fun onDestroy() {
        // Always close so configuration changes do not leak a second TdClient on the same filesDir.
        // Production apps should retain a single TdClient in Application or a ViewModel.
        if (::client.isInitialized) {
            client.close()
        }
        super.onDestroy()
    }

    private companion object {
        const val TAG = "SampleApp"
        // Obtain apiId and apiHash from https://my.telegram.org (App configuration)
        // and supply them via BuildConfig or local configuration before connecting.
        const val TELEGRAM_API_ID = 0
        const val TELEGRAM_API_HASH = ""
    }
}
