package com.museai.container

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlin.concurrent.thread

/** Runs the whole update path against a local server that answers like the GitHub releases API. */
@RunWith(RobolectricTestRunner::class)
class UpdateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val apk = ByteArray(200_000) { (it * 31).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
    private val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    private val base get() = "http://127.0.0.1:${server.localPort}"
    @Volatile private var status = 200
    @Volatile private var release = ""

    @Before fun start() {
        thread(isDaemon = true) {
            while (!server.isClosed) runCatching { server.accept().use(::answer) }
        }
    }

    @After fun stop() = server.close()

    private fun answer(socket: Socket) {
        val input = socket.getInputStream().bufferedReader()
        val path = input.readLine().orEmpty().split(" ").getOrNull(1)
        while (!input.readLine().isNullOrEmpty()) Unit
        val (code, body) = if (path == "/app.apk") 200 to apk else status to release.toByteArray()
        socket.getOutputStream().apply {
            write("HTTP/1.1 $code X\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(body)
            flush()
        }
    }

    private fun releaseJson(tag: String, digest: String = sha) =
        """{"tag_name":"$tag","name":"Sekawan $tag","body":"Catatan","assets":[
            {"name":"source.zip","browser_download_url":"$base/x"},
            {"name":"Sekawan.apk","size":${apk.size},"digest":"sha256:$digest","browser_download_url":"$base/app.apk"}]}"""

    private fun check(current: String) = runBlocking { GitHubUpdateManager.checkForUpdate(current, "$base/latest") }

    /** Progress is reported on the main looper, which the test has to keep turning. */
    private fun download(info: AppUpdateInfo, onProgress: (Int) -> Unit = {}) = runBlocking {
        val job = async(Dispatchers.IO) { GitHubUpdateManager.downloadApk(context, info, onProgress) }
        while (!job.isCompleted) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(2)
        }
        job.await()
    }

    @Test fun findsDownloadsAndVerifiesANewerRelease() {
        release = releaseJson("v2.3.0")
        val info = (check("2.2.0") as UpdateCheckResult.Available).info
        assertEquals("2.3.0", info.latestVersion)
        var progress = 0
        val file = download(info) { progress = it }.getOrThrow()
        assertArrayEquals(apk, file.readBytes())
        assertEquals("Sekawan-2.3.0.apk", file.name)
        assertEquals(100, progress)
    }

    @Test fun refusesAFileThatDoesNotMatchItsChecksum() {
        release = releaseJson("v2.3.0", digest = "0".repeat(64))
        val info = (check("2.2.0") as UpdateCheckResult.Available).info
        assertTrue(download(info).isFailure)
        assertFalse(java.io.File(context.cacheDir, "updates/Sekawan-2.3.0.apk").exists())
    }

    @Test fun sameOlderOrMissingReleasesAreNotUpdates() {
        for (tag in listOf("v2.2.0", "v2.1.9", "v1.4.7")) {
            release = releaseJson(tag)
            assertTrue(tag, check("2.2.0") is UpdateCheckResult.UpToDate)
        }
        status = 404
        assertTrue(check("2.2.0") is UpdateCheckResult.UpToDate)
        status = 500
        assertTrue(check("2.2.0") is UpdateCheckResult.Error)
    }
}
