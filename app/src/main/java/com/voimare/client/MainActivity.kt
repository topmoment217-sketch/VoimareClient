package com.voimare.client

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("voimare_renderer")
        }

        @JvmStatic external fun nativeTest(): Int
        @JvmStatic external fun nativeGpuCheck(): Int
        @JvmStatic external fun nativeSurfaceCreated(surface: android.view.Surface): Int
        @JvmStatic external fun nativeRenderFrame(): Int
        @JvmStatic external fun nativeSurfaceDestroyed()
        
        private const val PICK_WORLD_FOLDER = 1001
    }

    private val handler = Handler(Looper.getMainLooper())
    private var rendering = false

    private lateinit var rendererStatus: TextView
    private lateinit var worldStatus: TextView

    private val renderLoop = object : Runnable {
        override fun run() {
            if (!rendering) return
            nativeRenderFrame()
            handler.postDelayed(this, 16)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val nativeResult = nativeTest()
        val gpuResult = nativeGpuCheck()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(15, 15, 20))
        }

        val surfaceView = SurfaceView(this)

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                val result = nativeSurfaceCreated(holder.surface)

                if (result == 1) {
                    rendering = true
                    handler.post(renderLoop)
                }

                rendererStatus.text =
                    "Rust: ${if (nativeResult == 2026) "Connected" else "Failed"}" +
                    "\nGPU: ${if (gpuResult == 1) "Detected" else "Not detected"}" +
                    "\nRendering: ${if (result == 1) "Running" else "Failed ($result)"}"
            }

            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int
            ) {
                rendererStatus.text =
                    "GPU: ${if (gpuResult == 1) "Detected" else "Not detected"}" +
                    "\nRendering: ${if (rendering) "Running" else "Stopped"}" +
                    "\nResolution: ${width} x ${height}"
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                rendering = false
                handler.removeCallbacks(renderLoop)
                nativeSurfaceDestroyed()
                rendererStatus.text = "Rendering stopped."
            }
        })

        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        rendererStatus = TextView(this).apply {
            text = "VoimareClient\nInitializing..."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(16, 12, 16, 12)
        }

        worldStatus = TextView(this).apply {
            text = "No Minecraft world selected."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(12, 8, 12, 8)
        }

        val selectWorldButton = Button(this).apply {
            text = "Import Bedrock World"
            setOnClickListener {
                openWorldPicker()
            }
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.argb(210, 20, 20, 28))
            addView(rendererStatus)
            addView(selectWorldButton)
            addView(worldStatus)
        }

        val panelParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        )

        root.addView(panel, panelParams)

        setContentView(root)
    }

    private fun openWorldPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }

        startActivityForResult(intent, PICK_WORLD_FOLDER)
    }

    @Deprecated("Using Activity result callback for Android folder picker")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != PICK_WORLD_FOLDER || resultCode != RESULT_OK) {
            return
        }

        val treeUri: Uri = data?.data ?: return

        try {
            val flags = data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or
                 Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

            contentResolver.takePersistableUriPermission(
                treeUri,
                flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            validateWorldFolder(treeUri)

        } catch (e: Exception) {
            worldStatus.text = "Import error: ${e.message}"
        }
    }

    private fun validateWorldFolder(treeUri: Uri) {
        val rootDocumentId =
            DocumentsContract.getTreeDocumentId(treeUri)

        val childrenUri =
            DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                rootDocumentId
            )

        var foundLevelDat = false
        var foundDbDirectory = false

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        contentResolver.query(
            childrenUri,
            projection,
            null,
            null,
            null
        )?.use { cursor ->

            val nameColumn = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )

            val mimeColumn = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn)
                val mime = cursor.getString(mimeColumn)

                if (name == "level.dat") {
                    foundLevelDat = true
                }

                if (
                    name == "db" &&
                    mime == DocumentsContract.Document.MIME_TYPE_DIR
                ) {
                    foundDbDirectory = true
                }
            }
        }

        if (foundLevelDat && foundDbDirectory) {
            getPreferences(MODE_PRIVATE)
                .edit()
                .putString("bedrock_world_uri", treeUri.toString())
                .apply()

            worldStatus.text =
                "World folder recognized!\n" +
                "level.dat: Found\n" +
                "db directory: Found\n" +
                "Folder access: Saved\n" +
                "Next: Bedrock LevelDB decoding"
        } else {
            worldStatus.text =
                "This folder doesn't look like a Bedrock world.\n" +
                "level.dat: ${if (foundLevelDat) "Found" else "Missing"}\n" +
                "db directory: ${if (foundDbDirectory) "Found" else "Missing"}\n" +
                "Select the actual world folder."
        }
    }

    override fun onPause() {
        rendering = false
        handler.removeCallbacks(renderLoop)
        super.onPause()
    }
}
