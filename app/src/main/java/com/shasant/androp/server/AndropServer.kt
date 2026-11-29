package com.shasant.androp.server

import com.shasant.androp.model.ActiveTransfer
import com.shasant.androp.model.IncomingOffer
import com.shasant.androp.model.OfferStatus
import com.shasant.androp.model.OfferedFile
import com.shasant.androp.model.OutgoingFile
import com.shasant.androp.model.TransferMode
import com.shasant.androp.model.TransferRecord
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.jvm.javaio.copyTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

interface OutgoingFileProvider {
    fun openInput(file: OutgoingFile): InputStream?
    fun openThumbnail(file: OutgoingFile): ByteArray?
}

class AndropServer(
    private val deviceName: String,
    private val webPortalHtmlProvider: () -> String,
    private val fileSink: FileSink,
    private val outgoingFileProvider: OutgoingFileProvider,
    val port: Int = DEFAULT_PORT
) {
    companion object {
        const val DEFAULT_PORT = 8770
    }

    private var engine: CIOApplicationEngine? = null

    private val offers = ConcurrentHashMap<String, IncomingOffer>()

    private val _mode = MutableStateFlow(TransferMode.RECEIVE)
    val mode: StateFlow<TransferMode> = _mode.asStateFlow()

    private val _pendingOffer = MutableStateFlow<IncomingOffer?>(null)
    val pendingOffer: StateFlow<IncomingOffer?> = _pendingOffer.asStateFlow()

    private val _outgoingFiles = MutableStateFlow<List<OutgoingFile>>(emptyList())
    val outgoingFiles: StateFlow<List<OutgoingFile>> = _outgoingFiles.asStateFlow()

    private val _activeTransfer = MutableStateFlow<ActiveTransfer?>(null)
    val activeTransfer: StateFlow<ActiveTransfer?> = _activeTransfer.asStateFlow()

    private val _history = MutableStateFlow<List<TransferRecord>>(emptyList())
    val history: StateFlow<List<TransferRecord>> = _history.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun setMode(newMode: TransferMode) {
        _mode.value = newMode
    }

    fun setOutgoingFiles(files: List<OutgoingFile>) {
        _outgoingFiles.value = files
    }

    fun addOutgoingFiles(files: List<OutgoingFile>) {
        _outgoingFiles.value = _outgoingFiles.value + files
    }

    fun clearOutgoingFiles() {
        _outgoingFiles.value = emptyList()
    }

    fun removeOutgoingFile(id: String) {
        _outgoingFiles.value = _outgoingFiles.value.filterNot { it.id == id }
    }

    fun acceptOffer(offerId: String) {
        val current = offers[offerId] ?: return
        val updated = current.copy(status = OfferStatus.ACCEPTED)
        offers[offerId] = updated
        if (_pendingOffer.value?.id == offerId) {
            _pendingOffer.value = null
        }
    }

    fun declineOffer(offerId: String) {
        val current = offers[offerId] ?: return
        val updated = current.copy(status = OfferStatus.DECLINED)
        offers[offerId] = updated
        if (_pendingOffer.value?.id == offerId) {
            _pendingOffer.value = null
        }
    }

    fun start() {
        if (engine != null) return
        engine = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(CORS) {
                anyHost()
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowMethod(HttpMethod.Options)
                allowHeader(HttpHeaders.ContentType)
                allowHeader("X-File-Name")
                allowHeader("X-File-Mime")
                allowHeader("X-File-Index")
            }

            routing {
                get("/") {
                    call.respondText(
                        text = webPortalHtmlProvider(),
                        contentType = ContentType.Text.Html
                    )
                }

                get("/api/info") {
                    val filesArray = JSONArray()
                    _outgoingFiles.value.forEach { file ->
                        filesArray.put(
                            JSONObject().apply {
                                put("id", file.id)
                                put("name", file.name)
                                put("size", file.size)
                                put("mime", file.mime)
                                put("isImage", file.mime.startsWith("image/"))
                            }
                        )
                    }
                    val json = JSONObject().apply {
                        put("deviceName", deviceName)
                        put("mode", _mode.value.name.lowercase())
                        put("outgoingFiles", filesArray)
                    }
                    call.respondText(json.toString(), ContentType.Application.Json)
                }

                post("/api/offer") {
                    val body = call.receiveText()
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    if (json == null) {
                        call.respond(HttpStatusCode.BadRequest, """{"error":"Invalid JSON"}""")
                        return@post
                    }

                    val senderName = json.optString("senderName", "iPhone").ifBlank { "iPhone" }
                    val filesJson = json.optJSONArray("files") ?: JSONArray()
                    val parsedFiles = mutableListOf<OfferedFile>()
                    for (i in 0 until filesJson.length()) {
                        val item = filesJson.optJSONObject(i) ?: continue
                        parsedFiles.add(
                            OfferedFile(
                                name = item.optString("name", "file_$i"),
                                size = item.optLong("size", 0L),
                                mime = item.optString("mime", "application/octet-stream")
                            )
                        )
                    }

                    if (parsedFiles.isEmpty()) {
                        call.respond(HttpStatusCode.BadRequest, """{"error":"No files in offer"}""")
                        return@post
                    }

                    val preview = json.optString("previewDataUrl", "")
                        .takeIf { it.isNotBlank() }
                        ?.substringAfter("base64,", "")
                        ?.takeIf { it.isNotBlank() }

                    val offerId = UUID.randomUUID().toString()
                    val offer = IncomingOffer(
                        id = offerId,
                        senderName = senderName,
                        files = parsedFiles,
                        previewBase64 = preview,
                        status = OfferStatus.PENDING
                    )
                    offers[offerId] = offer
                    _pendingOffer.value = offer

                    val resp = JSONObject().apply {
                        put("offerId", offerId)
                        put("status", "pending")
                    }
                    call.respondText(resp.toString(), ContentType.Application.Json)
                }

                get("/api/offer/{id}/status") {
                    val id = call.parameters["id"]
                    val offer = id?.let { offers[it] }
                    if (offer == null) {
                        call.respond(HttpStatusCode.NotFound, """{"error":"Offer not found"}""")
                        return@get
                    }
                    val resp = JSONObject().apply {
                        put("offerId", offer.id)
                        put("status", offer.status.name.lowercase())
                    }
                    call.respondText(resp.toString(), ContentType.Application.Json)
                }

                post("/api/upload/{id}") {
                    val id = call.parameters["id"]
                    val offer = id?.let { offers[it] }
                    if (offer == null) {
                        call.respond(HttpStatusCode.NotFound, """{"error":"Offer not found"}""")
                        return@post
                    }
                    if (offer.status != OfferStatus.ACCEPTED) {
                        call.respond(HttpStatusCode.Forbidden, """{"error":"Offer not accepted"}""")
                        return@post
                    }

                    val rawName = call.request.queryParameters["name"]
                        ?: call.request.headers["X-File-Name"]
                        ?: "androp_file"
                    val mime = call.request.queryParameters["mime"]
                        ?: call.request.headers["X-File-Mime"]
                        ?: guessMimeType(rawName)
                    val fileIndex = (call.request.queryParameters["index"]?.toIntOrNull() ?: 0)
                    val expectedBytes = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                        ?: offer.files.getOrNull(fileIndex)?.size
                        ?: 0L

                    val opened = withContext(Dispatchers.IO) {
                        fileSink.openOutput(rawName, mime)
                    }

                    val channel = call.receiveChannel()
                    var written = 0L
                    val startedAt = System.currentTimeMillis()

                    try {
                        withContext(Dispatchers.IO) {
                            val buffer = ByteArray(64 * 1024)
                            while (!channel.isClosedForRead) {
                                val read = channel.readAvailable(buffer, 0, buffer.size)
                                if (read <= 0) break
                                opened.outputStream.write(buffer, 0, read)
                                written += read
                                val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                                val speed = (written * 1000L) / elapsedMs
                                _activeTransfer.value = ActiveTransfer(
                                    offerId = offer.id,
                                    fileName = rawName,
                                    fileIndex = fileIndex + 1,
                                    totalFiles = offer.files.size.coerceAtLeast(1),
                                    bytesTransferred = written,
                                    totalBytes = expectedBytes.coerceAtLeast(written),
                                    speedBytesPerSec = speed,
                                    direction = TransferMode.RECEIVE
                                )
                            }
                            opened.commit()
                        }

                        val record = TransferRecord(
                            id = UUID.randomUUID().toString(),
                            fileName = rawName,
                            size = written,
                            mime = mime,
                            direction = TransferMode.RECEIVE,
                            peerName = offer.senderName,
                            savedLocation = opened.displayLocation
                        )
                        _history.value = listOf(record) + _history.value

                        if (fileIndex + 1 >= offer.files.size) {
                            _activeTransfer.value = null
                        }

                        val resp = JSONObject().apply {
                            put("ok", true)
                            put("bytes", written)
                            put("savedLocation", opened.displayLocation)
                        }
                        call.respondText(resp.toString(), ContentType.Application.Json)
                    } catch (t: Throwable) {
                        opened.abort()
                        _activeTransfer.value = null
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            JSONObject().put("error", t.message ?: "Upload failed").toString()
                        )
                    }
                }

                get("/api/files/{fileId}") {
                    val fileId = call.parameters["fileId"]
                    val target = _outgoingFiles.value.firstOrNull { it.id == fileId }
                    if (target == null) {
                        call.respond(HttpStatusCode.NotFound, """{"error":"File not found"}""")
                        return@get
                    }

                    val input = withContext(Dispatchers.IO) { outgoingFileProvider.openInput(target) }
                    if (input == null) {
                        call.respond(HttpStatusCode.NotFound, """{"error":"Cannot read file"}""")
                        return@get
                    }

                    val disposition = ContentDisposition.Attachment.withParameter(
                        ContentDisposition.Parameters.FileName,
                        target.name
                    )
                    call.response.header(HttpHeaders.ContentDisposition, disposition.toString())
                    if (target.size > 0) {
                        call.response.header(HttpHeaders.ContentLength, target.size.toString())
                    }

                    val startedAt = System.currentTimeMillis()
                    var sent = 0L
                    try {
                        call.respondOutputStream(
                            contentType = runCatching { ContentType.parse(target.mime) }
                                .getOrDefault(ContentType.Application.OctetStream)
                        ) {
                            input.use { stream ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val read = stream.read(buffer)
                                    if (read <= 0) break
                                    write(buffer, 0, read)
                                    sent += read
                                    val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                                    val speed = (sent * 1000L) / elapsedMs
                                    _activeTransfer.value = ActiveTransfer(
                                        offerId = target.id,
                                        fileName = target.name,
                                        fileIndex = 1,
                                        totalFiles = _outgoingFiles.value.size.coerceAtLeast(1),
                                        bytesTransferred = sent,
                                        totalBytes = target.size.coerceAtLeast(sent),
                                        speedBytesPerSec = speed,
                                        direction = TransferMode.SEND
                                    )
                                }
                                flush()
                            }
                        }
                        _history.value = listOf(
                            TransferRecord(
                                id = UUID.randomUUID().toString(),
                                fileName = target.name,
                                size = sent,
                                mime = target.mime,
                                direction = TransferMode.SEND,
                                peerName = "iPhone / Browser"
                            )
                        ) + _history.value
                    } finally {
                        _activeTransfer.value = null
                    }
                }

                get("/api/files/{fileId}/thumb") {
                    val fileId = call.parameters["fileId"]
                    val target = _outgoingFiles.value.firstOrNull { it.id == fileId }
                    if (target == null) {
                        call.respond(HttpStatusCode.NotFound)
                        return@get
                    }
                    val thumb = withContext(Dispatchers.IO) { outgoingFileProvider.openThumbnail(target) }
                    if (thumb == null) {
                        call.respond(HttpStatusCode.NotFound)
                    } else {
                        call.respondBytes(thumb, ContentType.Image.JPEG)
                    }
                }
            }
        }
        engine?.start(wait = false)
        _isRunning.value = true
    }

    fun stop() {
        engine?.stop(gracePeriodMillis = 250, timeoutMillis = 1000)
        engine = null
        _isRunning.value = false
    }
}
