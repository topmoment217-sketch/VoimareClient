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
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("voimare_renderer")
        }

        @JvmStatic external fun nativeTest(): Int
        @JvmStatic external fun nativeGpuCheck(): Int
        @JvmStatic external fun nativeSurfaceCreated(
            surface: android.view.Surface
        ): Int
        @JvmStatic external fun nativeRenderFrame(): Int
        @JvmStatic external fun nativeSurfaceDestroyed()

        // Calls the Rust Bedrock database reader.
        @JvmStatic external fun nativeInspectWorld(path: String): Int

        private const val PICK_WORLD_FOLDER = 1001
    }

    private val handler = Handler(Looper.getMainLooper())

    private var rendering = false
    private var importingWorld = false

    private lateinit var rendererStatus: TextView
    private lateinit var worldStatus: TextView

    private val renderLoop = object : Runnable {
        override fun run() {
            if (!rendering) return
            nativeRenderFrame()
            handler.postDelayed(this, 16)
        }
    }

    private data class DocumentEntry(
        val id: String,
        val name: String,
        val mime: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val nativeResult = nativeTest()
        val gpuResult = nativeGpuCheck()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(15, 15, 20))
        }

        val surfaceView = SurfaceView(this)

        surfaceView.holder.addCallback(
            object : SurfaceHolder.Callback {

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
            }
        )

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

        root.addView(
            panel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        setContentView(root)

        // Show the previously imported world if one exists.
        val savedPath = getPreferences(MODE_PRIVATE)
            .getString("bedrock_world_path", null)

        if (savedPath != null && File(savedPath, "db").isDirectory) {
            worldStatus.text =
                "Previously imported world found.\n" +
                "Select Import Bedrock World to inspect it again."
        }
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

        val treeUri = data?.data ?: return

        try {
            val readPermission =
                data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION

            contentResolver.takePersistableUriPermission(
                treeUri,
                readPermission
            )

            validateWorldFolder(treeUri)

        } catch (e: Exception) {
            worldStatus.text = "Import error: ${e.message}"
        }
    }

    private fun queryChildren(
        treeUri: Uri,
        parentDocumentId: String
    ): List<DocumentEntry> {

        val childrenUri =
            DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                parentDocumentId
            )

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        val entries = mutableListOf<DocumentEntry>()

        contentResolver.query(
            childrenUri,
            projection,
            null,
            null,
            null
        )?.use { cursor ->

            val idColumn = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID
            )

            val nameColumn = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )

            val mimeColumn = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )

            while (cursor.moveToNext()) {
                entries.add(
                    DocumentEntry(
                        cursor.getString(idColumn),
                        cursor.getString(nameColumn),
                        cursor.getString(mimeColumn)
                    )
                )
            }
        }

        return entries
    }

    private fun validateWorldFolder(treeUri: Uri) {
        val rootDocumentId =
            DocumentsContract.getTreeDocumentId(treeUri)

        val entries = queryChildren(treeUri, rootDocumentId)

        val foundLevelDat = entries.any {
            it.name == "level.dat"
        }

        val foundDbDirectory = entries.any {
            it.name == "db" &&
            it.mime == DocumentsContract.Document.MIME_TYPE_DIR
        }

        if (foundLevelDat && foundDbDirectory) {

            getPreferences(MODE_PRIVATE)
                .edit()
                .putString("bedrock_world_uri", treeUri.toString())
                .apply()

            worldStatus.text =
                "World folder recognized!\n" +
                "Preparing private copy..."

            copyWorldInBackground(treeUri, rootDocumentId)

        } else {
            worldStatus.text =
                "This folder doesn't look like a Bedrock world.\n" +
                "level.dat: ${if (foundLevelDat) "Found" else "Missing"}\n" +
                "db directory: ${if (foundDbDirectory) "Found" else "Missing"}\n" +
                "Select the actual world folder."
        }
    }

    private fun copyWorldInBackground(
        treeUri: Uri,
        rootDocumentId: String
    ) {
        if (importingWorld) return

        importingWorld = true

        Thread {
            val destination =
                File(filesDir, "worlds/imported_world")

            try {
                deleteRecursively(destination)

                if (!destination.mkdirs() && !destination.isDirectory) {
                    throw Exception("Could not create destination folder")
                }

                val entries = queryChildren(treeUri, rootDocumentId)

                val levelDat = entries.firstOrNull {
                    it.name == "level.dat"
                } ?: throw Exception("level.dat disappeared")

                val dbDirectory = entries.firstOrNull {
                    it.name == "db" &&
                    it.mime == DocumentsContract.Document.MIME_TYPE_DIR
                } ?: throw Exception("db directory disappeared")

                copyDocument(
                    treeUri,
                    levelDat,
                    File(destination, "level.dat")
                )

                val dbTarget = File(destination, "db")

                if (!dbTarget.mkdirs() && !dbTarget.isDirectory) {
                    throw Exception("Could not create db directory")
                }

                copyDirectory(
                    treeUri,
                    dbDirectory.id,
                    dbTarget
                )

                getPreferences(MODE_PRIVATE)
                    .edit()
                    .putString(
                        "bedrock_world_path",
                        destination.absolutePath
                    )
                    .apply()

                handler.post {
                    worldStatus.text =
                        "World copied successfully!\n" +
                        "Starting Rust database scan..."
                }

                // The native database scan runs off the UI thread.
                val chunkCount =
                    nativeInspectWorld(destination.absolutePath)

                handler.post {
                    if (chunkCount >= 0) {
                        worldStatus.text =
                            "Bedrock database opened!\n" +
                            "Database: Read-only\n" +
                            "Render chunks found: $chunkCount\n" +
                            "Rust database reader: Working"
                    } else {
                        worldStatus.text =
                            "World copied, but database inspection failed.\n" +
                            "Rust error code: $chunkCount"
                    }
                }

            } catch (e: Exception) {
                handler.post {
                    worldStatus.text =
                        "World import failed:\n${e.message}"
                }

            } finally {
                importingWorld = false
            }
        }.start()
    }

    private fun copyDirectory(
        treeUri: Uri,
        sourceDocumentId: String,
        targetDirectory: File
    ) {
        val entries = queryChildren(treeUri, sourceDocumentId)

        for (entry in entries) {
            val target = File(targetDirectory, entry.name)

            if (entry.mime == DocumentsContract.Document.MIME_TYPE_DIR) {

                if (!target.mkdirs() && !target.isDirectory) {
                    throw Exception("Could not create ${entry.name}")
                }

                copyDirectory(
                    treeUri,
                    entry.id,
                    target
                )

            } else {
                copyDocument(
                    treeUri,
                    entry,
                    target
                )
            }
        }
    }

    private fun copyDocument(
        treeUri: Uri,
        entry: DocumentEntry,
        target: File
    ) {
        val documentUri =
            DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                entry.id
            )

        target.parentFile?.mkdirs()

        val input = contentResolver.openInputStream(documentUri)
            ?: throw Exception("Cannot read ${entry.name}")

        input.use { source ->
            FileOutputStream(target).use { output ->
                source.copyTo(output)
                output.flush()
            }
        }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach {
                deleteRecursively(it)
            }
        }

        if (file.exists() && !file.delete()) {
            throw Exception("Could not remove old imported data")
        }
    }

    override fun onPause() {
        rendering = false
        handler.removeCallbacks(renderLoop)
        super.onPause()
    }
}
