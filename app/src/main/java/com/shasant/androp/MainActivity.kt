package com.shasant.androp

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shasant.androp.model.OutgoingFile
import com.shasant.androp.model.TransferMode
import com.shasant.androp.server.AndropServer
import com.shasant.androp.server.MediaStoreFileSink
import com.shasant.androp.server.OutgoingFileProvider
import com.shasant.androp.server.guessMimeType
import com.shasant.androp.service.AndropService
import com.shasant.androp.ui.AndropScreen
import com.shasant.androp.ui.theme.AndropTheme
import com.shasant.androp.util.AndroidTransferPowerLock
import com.shasant.androp.util.LocalEndpoint
import com.shasant.androp.util.NetworkHelper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var server: AndropServer
    private var currentEndpoint by mutableStateOf<LocalEndpoint?>(null)

    private val pickPhotosLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            addOutgoingUris(uris)
        }
    }

    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            addOutgoingUris(uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        val friendlyName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim()

        val webHtml = assets.open("web_portal.html").bufferedReader().use { it.readText() }

        server = AndropServer(
            deviceName = friendlyName,
            webPortalHtmlProvider = { webHtml },
            fileSink = MediaStoreFileSink(applicationContext),
            powerLock = AndroidTransferPowerLock(applicationContext),
            outgoingFileProvider = object : OutgoingFileProvider {
                override fun openInput(file: OutgoingFile): InputStream? {
                    val uri = file.uri ?: return null
                    return runCatching { contentResolver.openInputStream(uri) }.getOrNull()
                }

                override fun openThumbnail(file: OutgoingFile): ByteArray? {
                    val uri = file.uri ?: return null
                    if (!file.mime.startsWith("image/")) return null
                    return runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        val bmp = contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it, null, opts)
                        } ?: return null
                        val out = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 75, out)
                        bmp.recycle()
                        out.toByteArray()
                    }.getOrNull()
                }
            }
        )

        server.start()
        runCatching { AndropService.start(this) }
        currentEndpoint = NetworkHelper.findLocalEndpoint()

        handleShareIntent(intent)

        setContent {
            AndropTheme {
                val mode by server.mode.collectAsState()
                val pendingOffer by server.pendingOffer.collectAsState()
                val activeTransfer by server.activeTransfer.collectAsState()
                val outgoingFiles by server.outgoingFiles.collectAsState()
                val history by server.history.collectAsState()

                AndropScreen(
                    deviceName = friendlyName,
                    mode = mode,
                    endpoint = currentEndpoint,
                    port = server.port,
                    pendingOffer = pendingOffer,
                    activeTransfer = activeTransfer,
                    outgoingFiles = outgoingFiles,
                    history = history,
                    onModeChange = { server.setMode(it) },
                    onRefreshNetwork = { currentEndpoint = NetworkHelper.findLocalEndpoint() },
                    onPickPhotos = {
                        pickPhotosLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onPickFiles = {
                        pickFilesLauncher.launch(arrayOf("*/*"))
                    },
                    onRemoveOutgoing = { server.removeOutgoingFile(it) },
                    onClearOutgoing = { server.clearOutgoingFiles() },
                    onAcceptOffer = { server.acceptOffer(it) },
                    onDeclineOffer = { server.declineOffer(it) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        currentEndpoint = NetworkHelper.findLocalEndpoint()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            server.stop()
            runCatching { AndropService.stop(this) }
        }
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (single != null) uris.add(single)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val many = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (many != null) uris.addAll(many)
            }
        }
        if (uris.isNotEmpty()) {
            addOutgoingUris(uris)
            server.setMode(TransferMode.SEND)
        }
    }

    private fun addOutgoingUris(uris: List<Uri>) {
        val resolved = uris.mapNotNull { uri -> resolveOutgoingFile(uri) }
        if (resolved.isNotEmpty()) {
            server.addOutgoingFiles(resolved)
        }
    }

    private fun resolveOutgoingFile(uri: Uri): OutgoingFile? {
        var name = "shared_file"
        var size = 0L
        runCatching {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        }
        val mime = contentResolver.getType(uri) ?: guessMimeType(name)
        return OutgoingFile(
            id = UUID.randomUUID().toString(),
            uri = uri,
            name = name,
            size = size,
            mime = mime
        )
    }
}
