package com.example.network

import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

sealed class RouterActionResult {
  data class Success(
    val message: String,
    val detail: String? = null,
  ) : RouterActionResult()

  data class Error(
    val message: String,
    val errorCode: String? = null,
  ) : RouterActionResult()
}

sealed class WifiGuardCheckResult {
  data class StillOff(val reason: String) : WifiGuardCheckResult()

  data class DetectedOnAndDisabled(
    val message: String,
    val detail: String? = null,
  ) : WifiGuardCheckResult()

  data class DetectedOnButFailedToDisable(
    val message: String,
    val errorCode: String? = null,
  ) : WifiGuardCheckResult()
}

data class RouterVersionInfo(
  val waInnerVersion: String,
  val crVersion: String,
)

/**
 * Implements the 5-step local HTTP protocol for ZTE MU500-series mobile routers.
 *
 * Each operation creates a fresh session [ZteCookieJar] so authentication runs at trigger time
 * rather than reusing an expired router session.
 */
class ZteRouterClient(
  private val wifiNetworkProvider: WifiNetworkProvider? = null,
  private val baseHttpClient: OkHttpClient = defaultOkHttpClient(),
) {

  suspend fun testLogin(rawBaseUrl: String, password: String): RouterActionResult {
    if (password.isBlank()) {
      return RouterActionResult.Error("Admin password is required.")
    }
    return testLoginWithPasswordHash(rawBaseUrl, sha256Upper(password))
  }

  suspend fun testLoginWithPasswordHash(
    rawBaseUrl: String,
    passwordSha256Upper: String,
  ): RouterActionResult =
    withContext(Dispatchers.IO) {
      val baseUrl = normalizeBaseUrl(rawBaseUrl)
        ?: return@withContext RouterActionResult.Error("Invalid router URL. Example: http://192.168.0.1")

      if (passwordSha256Upper.isBlank()) {
        return@withContext RouterActionResult.Error("Admin password is required.")
      }

      val cookieJar = ZteCookieJar()
      val client = buildSessionClient(cookieJar)

      when (val auth = performLoginSteps(client, cookieJar, baseUrl, passwordSha256Upper)) {
        is AuthOutcome.Authenticated -> {
          val stokNote = if (cookieJar.currentCookieValue("stok") != null) "Session token received." else "Authenticated."
          val versionSummary =
            listOf(auth.versions.waInnerVersion, auth.versions.crVersion)
              .filter { it.isNotBlank() }
              .joinToString(" / ")
              .ifBlank { "Router reachable" }
          RouterActionResult.Success(
            message = "Login succeeded (result=${auth.loginResultCode}). $stokNote",
            detail = versionSummary,
          )
        }
        is AuthOutcome.Failed -> auth.error
      }
    }

  suspend fun turnOffWifi(rawBaseUrl: String, password: String): RouterActionResult {
    if (password.isBlank()) {
      return RouterActionResult.Error("Admin password is missing. Save it in Router Settings first.")
    }
    return turnOffWifiWithPasswordHash(rawBaseUrl, sha256Upper(password))
  }

  suspend fun turnOffWifiWithPasswordHash(
    rawBaseUrl: String,
    passwordSha256Upper: String,
  ): RouterActionResult =
    withContext(Dispatchers.IO) {
      val baseUrl = normalizeBaseUrl(rawBaseUrl)
        ?: return@withContext RouterActionResult.Error("Invalid router URL. Example: http://192.168.0.1")

      if (passwordSha256Upper.isBlank()) {
        return@withContext RouterActionResult.Error("Admin password is missing. Save it in Router Settings first.")
      }

      val cookieJar = ZteCookieJar()
      val client = buildSessionClient(cookieJar)

      val auth =
        when (val outcome = performLoginSteps(client, cookieJar, baseUrl, passwordSha256Upper)) {
          is AuthOutcome.Authenticated -> outcome
          is AuthOutcome.Failed -> return@withContext outcome.error
        }

      // Step 4: Fetch RD
      val rd1 =
        when (val rdOutcome = fetchRd(client, cookieJar, baseUrl)) {
          is ValueOutcome.Value -> rdOutcome.value
          is ValueOutcome.Failed -> return@withContext rdOutcome.error
        }

      // Step 5 (primary): AD = sha256Upper(sha256Upper(wa_inner_version + cr_version) + RD)
      val primaryAd =
        computeAd(
          firstVersion = auth.versions.waInnerVersion,
          secondVersion = auth.versions.crVersion,
          rd = rd1,
        )

      when (val firstAttempt = sendSwitchWifiOff(client, cookieJar, baseUrl, primaryAd)) {
        is SwitchOutcome.Succeeded -> {
          return@withContext RouterActionResult.Success(
            message = firstAttempt.message,
            detail = firstAttempt.detail,
          )
        }
        is SwitchOutcome.RouterRejected -> {
          // Retry once with a fresh RD and swapped version concatenation: cr_version + wa_inner_version
          val rd2 =
            when (val rdRetry = fetchRd(client, cookieJar, baseUrl)) {
              is ValueOutcome.Value -> rdRetry.value
              is ValueOutcome.Failed -> return@withContext rdRetry.error
            }

          val fallbackAd =
            computeAd(
              firstVersion = auth.versions.crVersion,
              secondVersion = auth.versions.waInnerVersion,
              rd = rd2,
            )

          when (val secondAttempt = sendSwitchWifiOff(client, cookieJar, baseUrl, fallbackAd)) {
            is SwitchOutcome.Succeeded ->
              RouterActionResult.Success(
                message = secondAttempt.message,
                detail = secondAttempt.detail ?: "Succeeded on alternate AD order.",
              )
            is SwitchOutcome.RouterRejected ->
              RouterActionResult.Error(
                message = "Router rejected Wi-Fi shutdown after retry (result=${secondAttempt.resultValue}).",
                errorCode = secondAttempt.resultValue,
              )
          }
        }
      }
    }

  /**
   * Probes the local ZTE router to detect whether Wi-Fi is enabled.
   *
   * - If the phone is not on Wi-Fi, the router is unreachable, or the router explicitly reports
   *   `RadioOff == "1"`, `wifi_onoff_state == "0"`, or `wifi_enable == "0"`, returns
   *   [WifiGuardCheckResult.StillOff].
   * - If the ZTE router responds with Wi-Fi enabled, immediately executes the full login +
   *   `switchWiFiModule` (`SwitchOption=0`) shutdown flow.
   */
  suspend fun enforceWifiOffIfEnabled(
    rawBaseUrl: String,
    passwordSha256Upper: String,
  ): WifiGuardCheckResult =
    withContext(Dispatchers.IO) {
      val baseUrl = normalizeBaseUrl(rawBaseUrl)
        ?: return@withContext WifiGuardCheckResult.DetectedOnButFailedToDisable(
          "Invalid router URL. Example: http://192.168.0.1"
        )

      if (wifiNetworkProvider != null && !wifiNetworkProvider.isWifiConnected()) {
        return@withContext WifiGuardCheckResult.StillOff("Device is not connected to Wi-Fi.")
      }

      val probeCookieJar = ZteCookieJar()
      val probeClient = buildSessionClient(probeCookieJar)
      val probeUrl =
        "$baseUrl/goform/goform_get_cmd_process?isTest=false&cmd=Language,cr_version,wa_inner_version,RadioOff,wifi_onoff_state,wifi_enable&multi_data=1"

      val probeJson =
        try {
          probeClient.newCall(buildGetRequest(probeUrl, baseUrl)).execute().use { response ->
            if (!response.isSuccessful) {
              return@withContext WifiGuardCheckResult.StillOff(
                "Router returned HTTP ${response.code}; assuming Wi-Fi is off."
              )
            }
            val bodyText = response.body?.string().orEmpty().trim()
            runCatching { JSONObject(bodyText) }.getOrNull()
              ?: return@withContext WifiGuardCheckResult.StillOff(
                "Non-JSON response from local host; router Wi-Fi not detected."
              )
          }
        } catch (_: SocketTimeoutException) {
          return@withContext WifiGuardCheckResult.StillOff(
            "Router unreachable over Wi-Fi (timed out) — Wi-Fi remains off."
          )
        } catch (_: IOException) {
          return@withContext WifiGuardCheckResult.StillOff(
            "Router unreachable over Wi-Fi — Wi-Fi remains off."
          )
        } catch (e: SecurityException) {
          return@withContext WifiGuardCheckResult.DetectedOnButFailedToDisable(
            "Local network permission denied while probing router: ${e.message ?: "grant Local Network access"}."
          )
        } catch (_: Exception) {
          return@withContext WifiGuardCheckResult.StillOff(
            "Router could not be probed over Wi-Fi — assuming Wi-Fi remains off."
          )
        }

      val hasZteSignature =
        probeJson.has("RadioOff") ||
          probeJson.has("wifi_onoff_state") ||
          probeJson.has("wifi_enable") ||
          probeJson.has("wa_inner_version") ||
          probeJson.has("cr_version") ||
          probeJson.has("Language")

      if (!hasZteSignature) {
        return@withContext WifiGuardCheckResult.StillOff(
          "Connected network host at $baseUrl is not a ZTE router."
        )
      }

      val radioOff = probeJson.optString("RadioOff", "").trim()
      val wifiOnOffState = probeJson.optString("wifi_onoff_state", "").trim()
      val wifiEnable = probeJson.optString("wifi_enable", "").trim()

      val explicitlyOn =
        radioOff == "0" || wifiOnOffState == "1" || wifiEnable == "1"
      val explicitlyOff =
        !explicitlyOn && (radioOff == "1" || wifiOnOffState == "0" || wifiEnable == "0")

      if (explicitlyOff) {
        return@withContext WifiGuardCheckResult.StillOff(
          "Router explicitly reported Wi-Fi radio is off."
        )
      }

      // Router Wi-Fi is ON — immediately run the full login + shutdown flow!
      when (val shutdown = turnOffWifiWithPasswordHash(baseUrl, passwordSha256Upper)) {
        is RouterActionResult.Success ->
          WifiGuardCheckResult.DetectedOnAndDisabled(
            message = shutdown.message,
            detail = shutdown.detail,
          )
        is RouterActionResult.Error ->
          WifiGuardCheckResult.DetectedOnButFailedToDisable(
            message = shutdown.message,
            errorCode = shutdown.errorCode,
          )
      }
    }

  private sealed class AuthOutcome {
    data class Authenticated(
      val versions: RouterVersionInfo,
      val loginResultCode: String,
    ) : AuthOutcome()

    data class Failed(val error: RouterActionResult.Error) : AuthOutcome()
  }

  private sealed class ValueOutcome {
    data class Value(val value: String) : ValueOutcome()
    data class Failed(val error: RouterActionResult.Error) : ValueOutcome()
  }

  private sealed class SwitchOutcome {
    data class Succeeded(val message: String, val detail: String? = null) : SwitchOutcome()
    data class RouterRejected(val resultValue: String) : SwitchOutcome()
  }

  private fun performLoginSteps(
    client: OkHttpClient,
    cookieJar: ZteCookieJar,
    baseUrl: String,
    passwordSha256Upper: String,
  ): AuthOutcome {
    // Step 1: GET version fields
    val step1Url =
      "$baseUrl/goform/goform_get_cmd_process?isTest=false&cmd=Language,cr_version,wa_inner_version&multi_data=1"
    val step1Json =
      when (val res = executeJsonRequest(client, cookieJar, buildGetRequest(step1Url, baseUrl), "Step 1 (Router Info)")) {
        is JsonOutcome.Ok -> res.json
        is JsonOutcome.Err -> return AuthOutcome.Failed(res.error)
      }
    val versions =
      RouterVersionInfo(
        waInnerVersion = step1Json.optString("wa_inner_version", ""),
        crVersion = step1Json.optString("cr_version", ""),
      )

    // Step 2: GET LD challenge token
    val step2Url = "$baseUrl/goform/goform_get_cmd_process?isTest=false&cmd=LD"
    val step2Json =
      when (val res = executeJsonRequest(client, cookieJar, buildGetRequest(step2Url, baseUrl), "Step 2 (LD Token)")) {
        is JsonOutcome.Ok -> res.json
        is JsonOutcome.Err -> return AuthOutcome.Failed(res.error)
      }
    val ld = step2Json.optString("LD", "")
    if (ld.isBlank()) {
      return AuthOutcome.Failed(
        RouterActionResult.Error("Router did not return an LD login token.")
      )
    }

    // Step 3: POST LOGIN with sha256Upper(storedPasswordHash + LD)
    val hashedPassword = computeLoginHashFromStoredHash(passwordSha256Upper, ld)
    val loginBody =
      FormBody.Builder()
        .add("isTest", "false")
        .add("goformId", "LOGIN")
        .add("password", hashedPassword)
        .build()

    val step3Url = "$baseUrl/goform/goform_set_cmd_process"
    val step3Json =
      when (
        val res =
          executeJsonRequest(
            client = client,
            cookieJar = cookieJar,
            request = buildPostRequest(step3Url, baseUrl, loginBody),
            stepName = "Step 3 (Login)",
          )
      ) {
        is JsonOutcome.Ok -> res.json
        is JsonOutcome.Err -> return AuthOutcome.Failed(res.error)
      }

    val loginResult = step3Json.optString("result", "").trim()
    return if (loginResult == "0" || loginResult == "4") {
      AuthOutcome.Authenticated(versions = versions, loginResultCode = loginResult)
    } else {
      AuthOutcome.Failed(
        RouterActionResult.Error(
          message = describeLoginError(loginResult),
          errorCode = loginResult.ifBlank { "unknown" },
        )
      )
    }
  }

  private fun fetchRd(
    client: OkHttpClient,
    cookieJar: ZteCookieJar,
    baseUrl: String,
  ): ValueOutcome {
    val step4Url = "$baseUrl/goform/goform_get_cmd_process?isTest=false&cmd=RD"
    val json =
      when (val res = executeJsonRequest(client, cookieJar, buildGetRequest(step4Url, baseUrl), "Step 4 (RD Token)")) {
        is JsonOutcome.Ok -> res.json
        is JsonOutcome.Err -> return ValueOutcome.Failed(res.error)
      }
    val rd = json.optString("RD", "")
    return if (rd.isNotBlank()) {
      ValueOutcome.Value(rd)
    } else {
      ValueOutcome.Failed(RouterActionResult.Error("Router did not return an RD token (session may have expired)."))
    }
  }

  private fun sendSwitchWifiOff(
    client: OkHttpClient,
    cookieJar: ZteCookieJar,
    baseUrl: String,
    ad: String,
  ): SwitchOutcome {
    val body =
      FormBody.Builder()
        .add("goformId", "switchWiFiModule")
        .add("isTest", "false")
        .add("SwitchOption", "0")
        .add("AD", ad)
        .build()

    val request = buildPostRequest("$baseUrl/goform/goform_set_cmd_process", baseUrl, body)

    return try {
      client.newCall(request).execute().use { response ->
        cookieJar.captureRawSetCookieHeaders(request.url, response.headers("Set-Cookie"))
        val responseText = response.body?.string().orEmpty().trim()
        if (!response.isSuccessful) {
          return SwitchOutcome.RouterRejected("HTTP ${response.code}")
        }
        val json = runCatching { JSONObject(responseText) }.getOrNull()
        val resultVal = json?.optString("result", "")?.trim().orEmpty()
        if (resultVal.equals("success", ignoreCase = true)) {
          SwitchOutcome.Succeeded(
            message = "Wi-Fi shutdown succeeded.",
            detail = "Router confirmed result=success.",
          )
        } else {
          SwitchOutcome.RouterRejected(resultVal.ifBlank { "empty" })
        }
      }
    } catch (_: SocketTimeoutException) {
      // Disabling Wi-Fi drops the radio before the HTTP response can finish.
      SwitchOutcome.Succeeded(
        message = "Wi-Fi shutdown command sent.",
        detail = "Connection timed out after command dispatch, which is expected when router Wi-Fi powers down.",
      )
    } catch (_: IOException) {
      // Socket reset / connection abort immediately after sending switchWiFiModule=0 is expected.
      SwitchOutcome.Succeeded(
        message = "Wi-Fi shutdown command sent.",
        detail = "Connection dropped immediately after command dispatch, indicating router Wi-Fi turned off.",
      )
    } catch (e: SecurityException) {
      SwitchOutcome.RouterRejected("SecurityException: ${e.message ?: "Local network permission required"}")
    } catch (e: Exception) {
      SwitchOutcome.RouterRejected(e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName)
    }
  }

  private sealed class JsonOutcome {
    data class Ok(val json: JSONObject) : JsonOutcome()
    data class Err(val error: RouterActionResult.Error) : JsonOutcome()
  }

  private fun executeJsonRequest(
    client: OkHttpClient,
    cookieJar: ZteCookieJar,
    request: Request,
    stepName: String,
  ): JsonOutcome {
    return try {
      client.newCall(request).execute().use { response ->
        cookieJar.captureRawSetCookieHeaders(request.url, response.headers("Set-Cookie"))
        val bodyText = response.body?.string().orEmpty().trim()
        if (!response.isSuccessful) {
          return JsonOutcome.Err(
            RouterActionResult.Error(
              message = "$stepName failed with HTTP ${response.code}.",
              errorCode = "HTTP_${response.code}",
            )
          )
        }
        val json =
          runCatching { JSONObject(bodyText) }.getOrNull()
            ?: return JsonOutcome.Err(
              RouterActionResult.Error("$stepName returned non-JSON response from router.")
            )
        JsonOutcome.Ok(json)
      }
    } catch (e: SocketTimeoutException) {
      JsonOutcome.Err(
        RouterActionResult.Error(
          "$stepName timed out. Verify you are connected to the router Wi-Fi and Local Network permission is granted."
        )
      )
    } catch (e: IOException) {
      JsonOutcome.Err(
        RouterActionResult.Error(
          "$stepName network error: ${e.message ?: "Could not reach router"}."
        )
      )
    } catch (e: SecurityException) {
      JsonOutcome.Err(
        RouterActionResult.Error(
          "$stepName blocked by Android network permission: ${e.message ?: "Grant Local Network access"}."
        )
      )
    } catch (e: Exception) {
      JsonOutcome.Err(
        RouterActionResult.Error(
          "$stepName failed: ${e.message ?: e.javaClass.simpleName}."
        )
      )
    }
  }

  private fun buildSessionClient(cookieJar: ZteCookieJar): OkHttpClient {
    val builder = baseHttpClient.newBuilder().cookieJar(cookieJar)
    runCatching {
      wifiNetworkProvider?.socketFactoryOrNull()?.let { socketFactory ->
        builder.socketFactory(socketFactory)
      }
    }
    runCatching {
      wifiNetworkProvider?.dnsOrNull()?.let { dns ->
        builder.dns(dns)
      }
    }
    return builder.build()
  }

  private fun buildGetRequest(url: String, baseUrl: String): Request =
    Request.Builder()
      .url(url)
      .get()
      .applyZteHeaders(baseUrl)
      .build()

  private fun buildPostRequest(url: String, baseUrl: String, body: FormBody): Request =
    Request.Builder()
      .url(url)
      .post(body)
      .applyZteHeaders(baseUrl)
      .build()

  private fun Request.Builder.applyZteHeaders(baseUrl: String): Request.Builder =
    header("Referer", "$baseUrl/")
      .header("Origin", baseUrl)
      .header("X-Requested-With", "XMLHttpRequest")

  companion object {
    const val DEFAULT_BASE_URL = "http://192.168.0.1"

    fun defaultOkHttpClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun sha256Upper(input: String): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
      val sb = StringBuilder(digest.size * 2)
      for (byte in digest) {
        sb.append(String.format("%02X", byte))
      }
      return sb.toString()
    }

    fun computeLoginHashFromStoredHash(passwordSha256Upper: String, ld: String): String =
      sha256Upper(passwordSha256Upper + ld)

    fun computeLoginPasswordHash(password: String, ld: String): String =
      computeLoginHashFromStoredHash(sha256Upper(password), ld)

    fun computeAd(firstVersion: String, secondVersion: String, rd: String): String =
      sha256Upper(sha256Upper(firstVersion + secondVersion) + rd)

    fun normalizeBaseUrl(raw: String): String? {
      val trimmed = raw.trim().trimEnd('/')
      if (trimmed.isEmpty()) return null
      val withScheme =
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
          trimmed
        } else {
          "http://$trimmed"
        }
      val parsed = withScheme.toHttpUrlOrNull() ?: return null
      return "${parsed.scheme}://${parsed.host}${if (parsed.port != defaultPortForScheme(parsed.scheme)) ":${parsed.port}" else ""}"
    }

    private fun defaultPortForScheme(scheme: String): Int =
      if (scheme.equals("https", ignoreCase = true)) 443 else 80

    fun describeLoginError(code: String): String {
      val cleanCode = code.ifBlank { "unknown" }
      val reason =
        when (cleanCode) {
          "1" -> "Login failed — check admin password"
          "2" -> "Another user is already logged in"
          "3" -> "Incorrect admin password"
          "5" -> "Login locked temporarily (too many attempts)"
          else -> "Router rejected login"
        }
      return "$reason (error code: $cleanCode)."
    }
  }
}
