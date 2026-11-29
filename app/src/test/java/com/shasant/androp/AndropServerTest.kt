package com.shasant.androp

import com.shasant.androp.model.OutgoingFile
import com.shasant.androp.model.TransferMode
import com.shasant.androp.server.AndropServer
import com.shasant.androp.server.DirectoryFileSink
import com.shasant.androp.server.OutgoingFileProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class AndropServerTest {

    private lateinit var tempDir: File
    private lateinit var server: AndropServer
    private var port: Int = 0
    private val outgoingPayload = Random.nextBytes(128 * 1024) // 128 KB binary payload

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("androp-test-").toFile()
        port = ServerSocket(0).use { it.localPort }

        server = AndropServer(
            deviceName = "Pixel Test",
            webPortalHtmlProvider = { "<html><body>Androp Portal</body></html>" },
            fileSink = DirectoryFileSink(tempDir),
            outgoingFileProvider = object : OutgoingFileProvider {
                override fun openInput(file: OutgoingFile): InputStream? {
                    return if (file.id == "out-1") ByteArrayInputStream(outgoingPayload) else null
                }

                override fun openThumbnail(file: OutgoingFile): ByteArray? = null
            },
            port = port
        )
        server.start()
        Thread.sleep(300)
    }

    @After
    fun tearDown() {
        server.stop()
        tempDir.deleteRecursively()
    }

    @Test
    fun portalAndInfoEndpointsRespondCorrectly() {
        val html = httpGet("http://127.0.0.1:$port/")
        assertEquals(200, html.first)
        assertTrue(html.second.contains("Androp Portal"))

        val info = httpGet("http://127.0.0.1:$port/api/info")
        assertEquals(200, info.first)
        val json = JSONObject(info.second)
        assertEquals("Pixel Test", json.getString("deviceName"))
        assertEquals("receive", json.getString("mode"))
    }

    @Test
    fun iphoneToAndroidReceiveFlowEnforcesAcceptAndSavesExactBytes() {
        val payload = Random.nextBytes(256 * 1024) // 256 KB photo/video bytes

        val offerBody = JSONObject().apply {
            put("senderName", "Shasant's iPhone")
            put("files", JSONArray().put(JSONObject().apply {
                put("name", "IMG_0042.HEIC")
                put("size", payload.size)
                put("mime", "image/heic")
            }))
        }.toString()

        val offerResp = httpPostJson("http://127.0.0.1:$port/api/offer", offerBody)
        assertEquals(200, offerResp.first)
        val offerId = JSONObject(offerResp.second).getString("offerId")

        // Pending offer must be surfaced to UI
        assertNotNull(server.pendingOffer.value)
        assertEquals("Shasant's iPhone would like to share 1 photo", server.pendingOffer.value?.summaryText())

        // Upload before acceptance must be blocked (403 Forbidden)
        val blockedStatus = httpPostBinary(
            "http://127.0.0.1:$port/api/upload/$offerId?name=IMG_0042.HEIC&mime=image/heic&index=0",
            payload
        )
        assertEquals(403, blockedStatus.first)

        // User taps Accept on Android
        server.acceptOffer(offerId)
        val statusResp = httpGet("http://127.0.0.1:$port/api/offer/$offerId/status")
        assertEquals("accepted", JSONObject(statusResp.second).getString("status"))

        // Now upload succeeds and saves exact bytes
        val uploadResp = httpPostBinary(
            "http://127.0.0.1:$port/api/upload/$offerId?name=IMG_0042.HEIC&mime=image/heic&index=0",
            payload
        )
        assertEquals(200, uploadResp.first)

        val savedFile = File(tempDir, "IMG_0042.HEIC")
        assertTrue("Saved file should exist", savedFile.exists())
        assertArrayEquals(payload, savedFile.readBytes())
        assertEquals(1, server.history.value.size)
        assertEquals(TransferMode.RECEIVE, server.history.value.first().direction)
    }

    @Test
    fun declinedOfferBlocksUpload() {
        val offerBody = JSONObject().apply {
            put("senderName", "Stranger iPhone")
            put("files", JSONArray().put(JSONObject().apply {
                put("name", "spam.jpg")
                put("size", 10)
                put("mime", "image/jpeg")
            }))
        }.toString()

        val offerId = JSONObject(httpPostJson("http://127.0.0.1:$port/api/offer", offerBody).second)
            .getString("offerId")

        server.declineOffer(offerId)

        val status = JSONObject(httpGet("http://127.0.0.1:$port/api/offer/$offerId/status").second)
            .getString("status")
        assertEquals("declined", status)

        val uploadResp = httpPostBinary(
            "http://127.0.0.1:$port/api/upload/$offerId?name=spam.jpg&mime=image/jpeg&index=0",
            "0123456789".toByteArray()
        )
        assertEquals(403, uploadResp.first)
    }

    @Test
    fun parallelMultiFileUploadSavesAllFilesIntact() {
        val payloads = (0 until 6).map { i -> "IMG_000$i.HEIC" to Random.nextBytes(256 * 1024) }
        val filesJson = JSONArray()
        payloads.forEach { (name, data) ->
            filesJson.put(JSONObject().apply {
                put("name", name)
                put("size", data.size)
                put("mime", "image/heic")
            })
        }
        val offerBody = JSONObject().apply {
            put("senderName", "iPhone Parallel")
            put("files", filesJson)
        }.toString()

        val offerId = JSONObject(httpPostJson("http://127.0.0.1:$port/api/offer", offerBody).second)
            .getString("offerId")
        server.acceptOffer(offerId)

        val pool = Executors.newFixedThreadPool(3)
        val futures = payloads.mapIndexed { idx, (name, data) ->
            pool.submit<Int> {
                httpPostBinary(
                    "http://127.0.0.1:$port/api/upload/$offerId?name=$name&mime=image/heic&index=$idx",
                    data
                ).first
            }
        }
        pool.shutdown()
        assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS))
        futures.forEach { assertEquals(200, it.get()) }

        payloads.forEach { (name, data) ->
            val saved = File(tempDir, name)
            assertTrue("$name should exist", saved.exists())
            assertArrayEquals(data, saved.readBytes())
        }
        assertEquals(6, server.history.value.size)
    }

    @Test
    fun androidToIphoneDownloadStreamsExactBytes() {
        server.setMode(TransferMode.SEND)
        server.setOutgoingFiles(
            listOf(
                OutgoingFile(
                    id = "out-1",
                    uri = null,
                    name = "vacation_4k.mp4",
                    size = outgoingPayload.size.toLong(),
                    mime = "video/mp4"
                )
            )
        )

        val conn = URL("http://127.0.0.1:$port/api/files/out-1").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        assertEquals(200, conn.responseCode)
        val disposition = conn.getHeaderField("Content-Disposition")
        assertTrue(disposition.contains("vacation_4k.mp4"))
        val downloaded = conn.inputStream.use { it.readBytes() }
        assertArrayEquals(outgoingPayload, downloaded)
    }

    private fun httpGet(url: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }

    private fun httpPostJson(url: String, json: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }

    private fun httpPostBinary(url: String, bytes: ByteArray): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/octet-stream")
        conn.setFixedLengthStreamingMode(bytes.size)
        conn.outputStream.use { it.write(bytes) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }
}
