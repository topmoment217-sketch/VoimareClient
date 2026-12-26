package com.voimare.client

import android.content.Context
import java.io.File
import java.io.IOException

object VmClientStorage {

    private val directories = listOf(
        "worlds",
        "resource_packs",
        "behavior_packs",
        "profiles",
        "screenshots",
        "cache",
        "logs"
    )

    @Throws(IOException::class)
    fun initialize(context: Context): File {
        val root = context.filesDir

        for (name in directories) {
            val directory = File(root, name)

            if (!directory.exists() && !directory.mkdirs()) {
                throw IOException(
                    "Could not create VM Client directory: $name"
                )
            }

            if (!directory.isDirectory) {
                throw IOException(
                    "VM Client storage path is not a directory: $name"
                )
            }
        }

        return root
    }
}
