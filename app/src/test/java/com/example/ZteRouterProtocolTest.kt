package com.example

import com.example.network.RouterActionResult
import com.example.network.ZteRouterClient
import java.io.BufferedInputStream
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZteRouterProtocolTest {

  private data class WireRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
  )

  private data class WireResponse(
    val jsonBody: String,
    val setCookie: String? = null,
    val dropConnectionImmediately: Boolean = false,
  )

  private class LocalRouterServer(
    private val handler: (WireRequest) -> WireResponse,
  ) : AutoCloseable {
    private val serverSocket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val executor = Executors.newCachedThreadPool()
    val capturedRequests: MutableList<WireRequest> = Collections.synchronizedList(mutableListOf())
    val baseUrl: String = "http://127.0.0.1:${serverSocket.localPort}"

    init {
      executor.submit {
        while (!serverSocket.isClosed) {
          val socket =
            try {
              serverSocket.accept()
            } catch (_: Exception) {
              break
            }
          executor.submit { handleClient(socket) }
        }
      }
    }

    private fun handleClient(socket: Socket) {
      socket.use { s ->
        val input = BufferedInputStream(s.getInputStream())
        val request = readHttpRequest(input) ?: return
        capturedRequests.add(request)
        val response = handler(request)
        if (response.dropConnectionImmediately) {
          // Simulate router Wi-Fi radio shutting down mid-response before headers are written.
          s.close()
          return
        }
        val bodyBytes = response.jsonBody.toByteArray(Charsets.UTF_8)
        val writer = OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8)
        writer.write("HTTP/1.1 200 OK\r\n")
        writer.write("Content-Type: application/json\r\n")
        writer.write("Content-Length: ${bodyBytes.size}\r\n")
        if (response.setCookie != null) {
          writer.write("Set-Cookie: ${response.setCookie}\r\n")
        }
        writer.write("Connection: close\r\n\r\n")
        writer.flush()
        s.getOutputStream().write(bodyBytes)
        s.getOutputStream().flush()
      }
    }

    private fun readHttpRequest(input: BufferedInputStream): WireRequest? {
      val headerBytes = ArrayList<Byte>()
      var prev1 = 0
      var prev2 = 0
      var prev3 = 0
      while (true) {
        val b = input.read()
        if (b == -1) return null
        headerBytes.add(b.toByte())
        if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
          break
        }
        prev3 = prev2
        prev2 = prev1
        prev1 = b
      }
      val headerText = String(headerBytes.toByteArray(), Charsets.UTF_8)
      val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
      if (lines.isEmpty()) return null
      val requestParts = lines[0].split(" ")
      val method = requestParts[0]
      val path = requestParts[1]
      val headers = linkedMapOf<String, String>()
      for (i in 1 until lines.size) {
        val colon = lines[i].indexOf(':')
        if (colon > 0) {
          headers[lines[i].substring(0, colon).trim().lowercase()] =
            lines[i].substring(colon + 1).trim()
        }
      }
      val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
      val body =
        if (contentLength > 0) {
          val buf = ByteArray(contentLength)
          var readTotal = 0
          while (readTotal < contentLength) {
            val n = input.read(buf, readTotal, contentLength - readTotal)
            if (n <= 0) break
            readTotal += n
          }
          String(buf, 0, readTotal, Charsets.UTF_8)
        } else {
          ""
        }
      return WireRequest(method = method, path = path, headers = headers, body = body)
    }

    override fun close() {
      runCatching { serverSocket.close() }
      executor.shutdownNow()
    }
  }

  private fun fastClient(): ZteRouterClient =
    ZteRouterClient(
      baseHttpClient =
        OkHttpClient.Builder()
          .connectTimeout(3, TimeUnit.SECONDS)
          .readTimeout(3, TimeUnit.SECONDS)
          .writeTimeout(3, TimeUnit.SECONDS)
          .retryOnConnectionFailure(false)
          .build()
    )

  @Test
  fun sha256Upper_matchesExpectedHash() {
    assertEquals(
      "2CF24DBA5FB0A30E26E83B2AC5B9E29E1B161E5C1FA7425E73043362938B9824",
      ZteRouterClient.sha256Upper("hello"),
    )
  }

  @Test
  fun turnOffWifi_executesAll5Steps_preservesQuotedStokCookie_andSendsRequiredHeaders() = runTest {
    val password = "my-secret-password"
    val storedPasswordHash = ZteRouterClient.sha256Upper(password)
    val waVersion = "WA_MU500_V1"
    val crVersion = "CR_MU500_V2"
    val ld = "LD_TOKEN_99"
    val rd = "RD_TOKEN_42"

    LocalRouterServer { req ->
      when {
        req.path.contains("cmd=Language,cr_version,wa_inner_version") ->
          WireResponse("""{"Language":"en","cr_version":"$crVersion","wa_inner_version":"$waVersion"}""")
        req.path.contains("cmd=LD") -> WireResponse("""{"LD":"$ld"}""")
        req.method == "POST" && req.body.contains("goformId=LOGIN") ->
          WireResponse("""{"result":"0"}""", setCookie = """stok="quotedToken123"; path=/""")
        req.path.contains("cmd=RD") -> WireResponse("""{"RD":"$rd"}""")
        req.method == "POST" && req.body.contains("goformId=switchWiFiModule") ->
          WireResponse("""{"result":"success"}""")
        else -> error("Unexpected request: ${req.method} ${req.path}")
      }
    }.use { server ->
      val result = fastClient().turnOffWifiWithPasswordHash(server.baseUrl, storedPasswordHash)
      assertTrue("Expected success but got $result", result is RouterActionResult.Success)
      assertEquals(5, server.capturedRequests.size)

      // Verify required headers on EVERY request
      server.capturedRequests.forEach { call ->
        assertEquals("${server.baseUrl}/", call.headers["referer"])
        assertEquals(server.baseUrl, call.headers["origin"])
        assertEquals("XMLHttpRequest", call.headers["x-requested-with"])
      }

      // Verify step 3 login password hash matches sha256Upper(storedPasswordHash + LD)
      val expectedLoginHash = ZteRouterClient.sha256Upper(storedPasswordHash + ld)
      assertTrue(server.capturedRequests[2].body.contains("password=$expectedLoginHash"))
      assertTrue(server.capturedRequests[2].body.contains("goformId=LOGIN"))
      assertTrue(server.capturedRequests[2].body.contains("isTest=false"))

      // Verify exact quoted stok cookie is preserved verbatim on steps 4 and 5
      assertEquals("""stok="quotedToken123"""", server.capturedRequests[3].headers["cookie"])
      assertEquals("""stok="quotedToken123"""", server.capturedRequests[4].headers["cookie"])

      // Verify step 5 AD = sha256Upper(sha256Upper(wa_inner_version + cr_version) + RD)
      val expectedAd =
        ZteRouterClient.sha256Upper(ZteRouterClient.sha256Upper(waVersion + crVersion) + rd)
      assertTrue(server.capturedRequests[4].body.contains("goformId=switchWiFiModule"))
      assertTrue(server.capturedRequests[4].body.contains("SwitchOption=0"))
      assertTrue(server.capturedRequests[4].body.contains("AD=$expectedAd"))
    }
  }

  @Test
  fun turnOffWifi_treatsIoExceptionOnStep5AsSucceeded() = runTest {
    val storedHash = ZteRouterClient.sha256Upper("admin123")

    LocalRouterServer { req ->
      when {
        req.path.contains("cmd=Language,cr_version,wa_inner_version") ->
          WireResponse("""{"cr_version":"CR1","wa_inner_version":"WA1"}""")
        req.path.contains("cmd=LD") -> WireResponse("""{"LD":"LD1"}""")
        req.body.contains("goformId=LOGIN") ->
          WireResponse("""{"result":"4"}""", setCookie = """stok="tok4"; path=/""")
        req.path.contains("cmd=RD") -> WireResponse("""{"RD":"RD1"}""")
        req.body.contains("goformId=switchWiFiModule") ->
          WireResponse(jsonBody = "", dropConnectionImmediately = true)
        else -> error("Unexpected request: ${req.path}")
      }
    }.use { server ->
      val result = fastClient().turnOffWifiWithPasswordHash(server.baseUrl, storedHash)
      assertTrue(
        "IOException / dropped socket on step 5 should succeed, got $result",
        result is RouterActionResult.Success,
      )
    }
  }

  @Test
  fun turnOffWifi_retriesOnceWithFreshRdAndSwappedVersionOrderWhenFirstStep5Fails() = runTest {
    val storedHash = ZteRouterClient.sha256Upper("admin123")
    val waVersion = "WA_A"
    val crVersion = "CR_B"
    var rdCounter = 0
    val adValuesSent = Collections.synchronizedList(mutableListOf<String>())

    LocalRouterServer { req ->
      when {
        req.path.contains("cmd=Language,cr_version,wa_inner_version") ->
          WireResponse("""{"cr_version":"$crVersion","wa_inner_version":"$waVersion"}""")
        req.path.contains("cmd=LD") -> WireResponse("""{"LD":"LD1"}""")
        req.body.contains("goformId=LOGIN") ->
          WireResponse("""{"result":"0"}""", setCookie = """stok="abc"; path=/""")
        req.path.contains("cmd=RD") -> {
          rdCounter += 1
          WireResponse("""{"RD":"RD_$rdCounter"}""")
        }
        req.body.contains("goformId=switchWiFiModule") -> {
          val ad = req.body.split("&").first { it.startsWith("AD=") }.substringAfter("AD=")
          adValuesSent.add(ad)
          if (adValuesSent.size == 1) {
            WireResponse("""{"result":"failure"}""")
          } else {
            WireResponse("""{"result":"success"}""")
          }
        }
        else -> error("Unexpected request: ${req.path}")
      }
    }.use { server ->
      val result = fastClient().turnOffWifiWithPasswordHash(server.baseUrl, storedHash)
      assertTrue("Expected retry success, got $result", result is RouterActionResult.Success)
      assertEquals(2, rdCounter)
      assertEquals(2, adValuesSent.size)

      val expectedFirstAd =
        ZteRouterClient.sha256Upper(ZteRouterClient.sha256Upper(waVersion + crVersion) + "RD_1")
      val expectedSecondAd =
        ZteRouterClient.sha256Upper(ZteRouterClient.sha256Upper(crVersion + waVersion) + "RD_2")

      assertEquals(expectedFirstAd, adValuesSent[0])
      assertEquals(expectedSecondAd, adValuesSent[1])
    }
  }

  @Test
  fun testLogin_reportsRouterErrorCodeOnInvalidPassword() = runTest {
    LocalRouterServer { req ->
      when {
        req.path.contains("cmd=Language,cr_version,wa_inner_version") ->
          WireResponse("""{"cr_version":"CR1","wa_inner_version":"WA1"}""")
        req.path.contains("cmd=LD") -> WireResponse("""{"LD":"LD1"}""")
        req.body.contains("goformId=LOGIN") -> WireResponse("""{"result":"3"}""")
        else -> error("Unexpected request: ${req.path}")
      }
    }.use { server ->
      val result = fastClient().testLogin(server.baseUrl, "wrong")
      assertTrue(result is RouterActionResult.Error)
      val err = result as RouterActionResult.Error
      assertEquals("3", err.errorCode)
      assertTrue(err.message.contains("3"))
    }
  }

  @Test
  fun enforceWifiOffIfEnabled_returnsStillOffWhenRouterReportsRadioOff() = runTest {
    val storedHash = ZteRouterClient.sha256Upper("admin123")

    LocalRouterServer { req ->
      when {
        req.path.contains("RadioOff") ->
          WireResponse("""{"cr_version":"CR1","wa_inner_version":"WA1","RadioOff":"1","wifi_onoff_state":"0"}""")
        else -> error("Should not attempt login when router reports Wi-Fi off: ${req.path}")
      }
    }.use { server ->
      val result = fastClient().enforceWifiOffIfEnabled(server.baseUrl, storedHash)
      assertTrue("Expected StillOff, got $result", result is com.example.network.WifiGuardCheckResult.StillOff)
      assertEquals(1, server.capturedRequests.size)
    }
  }

  @Test
  fun enforceWifiOffIfEnabled_returnsStillOffWhenRouterUnreachable() = runTest {
    val storedHash = ZteRouterClient.sha256Upper("admin123")

    LocalRouterServer { _ ->
      WireResponse(jsonBody = "", dropConnectionImmediately = true)
    }.use { server ->
      val result = fastClient().enforceWifiOffIfEnabled(server.baseUrl, storedHash)
      assertTrue("Expected StillOff on dropped probe, got $result", result is com.example.network.WifiGuardCheckResult.StillOff)
    }
  }

  @Test
  fun enforceWifiOffIfEnabled_immediatelyDisablesWifiWhenDetectedOn() = runTest {
    val storedHash = ZteRouterClient.sha256Upper("admin123")
    var switchCalled = false

    LocalRouterServer { req ->
      when {
        req.path.contains("RadioOff") ->
          WireResponse("""{"Language":"en","cr_version":"CR1","wa_inner_version":"WA1","RadioOff":"0","wifi_onoff_state":"1"}""")
        req.path.contains("cmd=Language,cr_version,wa_inner_version") ->
          WireResponse("""{"Language":"en","cr_version":"CR1","wa_inner_version":"WA1"}""")
        req.path.contains("cmd=LD") -> WireResponse("""{"LD":"LD1"}""")
        req.body.contains("goformId=LOGIN") ->
          WireResponse("""{"result":"0"}""", setCookie = """stok="guardTok"; path=/""")
        req.path.contains("cmd=RD") -> WireResponse("""{"RD":"RD1"}""")
        req.body.contains("goformId=switchWiFiModule") -> {
          switchCalled = true
          WireResponse("""{"result":"success"}""")
        }
        else -> error("Unexpected request: ${req.path}")
      }
    }.use { server ->
      val result = fastClient().enforceWifiOffIfEnabled(server.baseUrl, storedHash)
      assertTrue(
        "Expected DetectedOnAndDisabled, got $result",
        result is com.example.network.WifiGuardCheckResult.DetectedOnAndDisabled,
      )
      assertTrue("Expected switchWiFiModule to be invoked immediately", switchCalled)
    }
  }
}
