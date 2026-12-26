package com.voimare.client

object VmNativeBridge {

    init {
        System.loadLibrary("voimare_renderer")
    }

    external fun nativeProtocolVersion(): Int

    external fun nativeBridgeStatus(): String
}
