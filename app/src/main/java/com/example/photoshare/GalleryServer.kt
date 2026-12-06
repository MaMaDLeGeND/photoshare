package com.example.photoshare

import android.content.Context
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface

class GalleryServer(private val context: Context) {

    private var engine: ApplicationEngine? = null

    fun start() {
        Thread {
            engine = embeddedServer(CIO, port = 8080, host = "0.0.0.0") {
                routing {

                    // صفحهٔ گالری
                    get("/a/{token}") {
                        val html = this@GalleryServer.context.resources.openRawResource(R.raw.gallery)
                            .bufferedReader().readText()
                        call.respondText(html, ContentType.Text.Html)
                    }

                    // اطلاعات آلبوم (فعلاً آزمایشی)
                    get("/api/album/{token}") {
                        val photos = JSONArray()
                        for (i in 1..12) {
                            photos.put(
                                JSONObject()
                                    .put("id", i.toString())
                                    .put("url", "/thumb/demo/$i")
                            )
                        }
                        val tiers = JSONObject()
                            .put("1", 150000)
                            .put("3", 300000)
                            .put("6", 450000)
                        val album = JSONObject()
                            .put("photos", photos)
                            .put("priceTiers", tiers)
                            .put("cardNumber", "6037 0000 0000 0000")
                            .put("cardOwner", "نام عکاس")
                            .put("paid", false)
                        call.respondText(album.toString(), ContentType.Application.Json)
                    }

                    // عکس آزمایشی (یک مستطیل رنگی)
                    get("/thumb/{token}/{id}") {
                        val id = call.parameters["id"]?.toIntOrNull() ?: 0
                        val svg = """
                            <svg xmlns="http://www.w3.org/2000/svg" width="300" height="400">
                              <rect width="300" height="400" fill="hsl(${id * 30}, 70%, 50%)"/>
                              <text x="150" y="215" font-size="60" fill="white"
                                    text-anchor="middle">$id</text>
                            </svg>
                        """.trimIndent()
                        call.respondText(svg, ContentType("image", "svg+xml"))
                    }

                    // ثبت انتخاب مشتری
                    post("/api/album/{token}/select") {
                        val body = call.receiveText()
                        android.util.Log.d("GalleryServer", "انتخاب مشتری: $body")
                        call.respond(HttpStatusCode.OK)
                    }
                }
            }.also { it.start(wait = false) }
        }.start()
    }

    fun stop() {
        Thread { engine?.stop(500, 1000) }.start()
    }
}

// آدرس IP گوشی در شبکه (وای‌فای یا هات‌اسپات)
fun getLocalIp(): String? {
    val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
    var fallback: String? = null
    for (ni in interfaces) {
        val name = ni.name.lowercase()
        for (addr in ni.inetAddresses) {
            if (addr.isLoopbackAddress || addr !is Inet4Address || !addr.isSiteLocalAddress) continue
            if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan")) {
                return addr.hostAddress
            }
            if (fallback == null && !name.startsWith("rmnet") &&
                !name.startsWith("ccmni") && !name.startsWith("v4-")) {
                fallback = addr.hostAddress
            }
        }
    }
    return fallback
}