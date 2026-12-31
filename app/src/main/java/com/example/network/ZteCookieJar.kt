package com.example.network

import java.util.concurrent.ConcurrentHashMap
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Session-scoped [CookieJar] tailored for ZTE MU500-series routers.
 *
 * Preserves the exact `stok="..."` cookie value (including surrounding double quotes if present)
 * across subsequent `/goform/` requests on the router host.
 */
class ZteCookieJar : CookieJar {

  private val cookiesByName = ConcurrentHashMap<String, Cookie>()

  override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
    for (cookie in cookies) {
      cookiesByName[cookie.name] = cookie
    }
  }

  override fun loadForRequest(url: HttpUrl): List<Cookie> {
    return cookiesByName.values.toList()
  }

  /**
   * Parses raw `Set-Cookie` headers directly so router firmware quirks (such as quoted
   * `stok="..."` tokens, missing/unusual attributes, or `Secure` flags over local HTTP) never
   * drop or alter the session cookie.
   */
  fun captureRawSetCookieHeaders(url: HttpUrl, setCookieHeaders: List<String>) {
    for (rawHeader in setCookieHeaders) {
      val nameValuePart = rawHeader.substringBefore(';').trim()
      val eqIndex = nameValuePart.indexOf('=')
      if (eqIndex <= 0) continue

      val name = nameValuePart.substring(0, eqIndex).trim()
      val rawValue = nameValuePart.substring(eqIndex + 1).trim()
      if (name.isEmpty()) continue

      val exactCookie =
        runCatching {
            Cookie.Builder()
              .name(name)
              .value(rawValue)
              .domain(url.host)
              .path("/")
              .build()
          }
          .getOrNull()

      if (exactCookie != null) {
        cookiesByName[name] = exactCookie
      }
    }
  }

  fun currentCookieValue(name: String): String? = cookiesByName[name]?.value

  fun clear() {
    cookiesByName.clear()
  }
}
