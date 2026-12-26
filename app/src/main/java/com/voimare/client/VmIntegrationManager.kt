package com.voimare.client

import android.util.Log

object VmIntegrationManager {

    private const val TAG = "VMIntegration"
    private const val EXPECTED_PROTOCOL = 1

    @Volatile
    private var initialized = false

    @Volatile
    private var status = "Not initialized"

    fun initialize(): String {
        return try {
            val version = VmNativeBridge.nativeProtocolVersion()

            if (version != EXPECTED_PROTOCOL) {
                status = "Native protocol mismatch: $version"
                initialized = false
                return status
            }

            status = VmNativeBridge.nativeBridgeStatus()
            initialized = true

            Log.i(TAG, status)
            status

        } catch (error: UnsatisfiedLinkError) {
            initialized = false
            status = "Native library unavailable: ${error.message}"
            Log.e(TAG, status)
            status

        } catch (error: Exception) {
            initialized = false
            status = "Initialization failed: ${error.message}"
            Log.e(TAG, status)
            status
        }
    }

    fun isInitialized(): Boolean = initialized

    fun getStatus(): String = status
}
