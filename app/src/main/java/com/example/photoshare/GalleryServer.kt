package com.example.photoshare

import android.content.Context
import android.util.Log
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream


class GalleryServer(private val appContext: Context) {

    private var engine: ApplicationEngine? = null

    private fun endedPage(): String {
        val english = L10n.isEnglish(appContext)
        val dir = if (english) "ltr" else "rtl"
        val lang = if (english) L10n.ENGLISH else L10n.PERSIAN
        val title = L10n.t(appContext, R.string.ended_title)
        val desc = L10n.t(appContext, R.string.ended_desc)
        return """
            <html lang="$lang" dir="$dir"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1"></head>
            <body style="font-family:sans-serif;text-align:center;padding:48px">
            <h2>$title</h2>
            <p>$desc</p>
            </body></html>
        """.trimIndent()
    }

    // فقط توکن مشتری فعلی معتبر است؛ بقیه (مشتری‌های قبلی یا حدسی) رد می‌شوند
    private fun validToken(token: String): Boolean =
        token.isNotEmpty() && token == AppSettings.currentToken(appContext)

    fun start() {
        Thread {
            engine = embeddedServer(CIO, port = 8080, host = "0.0.0.0") {
                routing {

                    // صفحهٔ گالری
                    get("/a/{token}") {
                        val token = call.parameters["token"] ?: ""
                        if (!validToken(token)) {
                            call.respondText(endedPage(), ContentType.Text.Html, HttpStatusCode.NotFound)
                            return@get
                        }
                        val lang = if (L10n.isEnglish(appContext)) L10n.ENGLISH else L10n.PERSIAN
                        val dir = if (lang == L10n.ENGLISH) "ltr" else "rtl"
                        val html = appContext.resources.openRawResource(R.raw.gallery)
                            .bufferedReader().readText()
                            .replace("__PS_LANG__", lang)
                            .replace("__PS_DIR__", dir)
                            .replace("__PS_TITLE__", L10n.t(appContext, R.string.gallery_title))
                        call.respondText(html, ContentType.Text.Html)
                    }

                    // اطلاعات آلبوم
                    get("/api/album/{token}") {
                        val token = call.parameters["token"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        val photos = JSONArray()
                        for (id in AlbumStore.listIds(appContext, token)) {
                            photos.put(
                                JSONObject()
                                    .put("id", id)
                                    .put("url", "/thumb/$token/$id")
                            )
                        }

                        val album = JSONObject()
                            .put("photos", photos)
                            .put("cardNumber", AppSettings.cardNumber(appContext))
                            .put("cardOwner", AppSettings.cardOwner(appContext))
                            .put("selected", JSONArray(AlbumStore.loadSelection(appContext, token)))
                            .put("paid", AlbumStore.isPaid(appContext, token))
                        // اگر عکاس «قیمت را نشان نده» زده باشد، هیچ قیمتی ارسال نمی‌شود
                        if (!AppSettings.hidePrices(appContext)) {
                            val p = AppSettings.pricing(appContext)
                            album.put(
                                "pricing",
                                JSONObject()
                                    .put("perPhoto", p.perPhoto)
                                    .put("bonusOn", p.bonusOn)
                                    .put("every", p.every)
                                    .put("free", p.free)
                            )
                        }
                        call.respondText(album.toString(), ContentType.Application.Json)
                    }

                    // وضعیت سبک (صفحهٔ مشتری مرتب این را چک می‌کند)
                    get("/api/album/{token}/status") {
                        val token = call.parameters["token"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        val s = JSONObject().put("paid", AlbumStore.isPaid(appContext, token))
                        call.respondText(s.toString(), ContentType.Application.Json)
                    }

                    // پیش‌نمایش واترمارک‌دار
                    get("/thumb/{token}/{id}") {
                        val token = call.parameters["token"] ?: ""
                        val id = call.parameters["id"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        val file = AlbumStore.previewFile(appContext, token, id)
                        if (file == null) {
                            call.respond(HttpStatusCode.NotFound)
                        } else {
                            call.respondBytes(file.readBytes(), ContentType.Image.JPEG)
                        }
                    }

                    // ثبت انتخاب مشتری
                    post("/api/album/{token}/select") {
                        val token = call.parameters["token"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@post
                        }
                        if (AlbumStore.isPaid(appContext, token)) {
                            call.respond(HttpStatusCode.Conflict)
                            return@post
                        }
                        try {
                            val arr = JSONObject(call.receiveText()).optJSONArray("photoIds")
                            val ids = mutableListOf<String>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) ids.add(arr.getString(i))
                            }
                            AlbumStore.saveSelection(appContext, token, ids)
                            val savedCount = AlbumStore.loadSelection(appContext, token).size
                            // اعلان نباید هیچ‌وقت ثبت موفق انتخاب را خراب کند
                            try {
                                if (savedCount > 0) {
                                    GalleryService.notifyCustomerPaying(appContext, savedCount)
                                } else {
                                    GalleryService.clearPaymentNotification(appContext)
                                }
                            } catch (e: Exception) {
                                Log.e("PhotoShare", "payment notification failed", e)
                            }
                            call.respond(HttpStatusCode.OK)
                        } catch (e: Exception) {
                            call.respond(HttpStatusCode.BadRequest)
                        }
                    }

                    // عکس اصلی: فقط بعد از تأیید پرداخت و فقط عکس‌های انتخاب‌شده
                    get("/original/{token}/{id}") {
                        val token = call.parameters["token"] ?: ""
                        val id = call.parameters["id"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        if (!AlbumStore.isPaid(appContext, token) ||
                            id !in AlbumStore.loadSelection(appContext, token)
                        ) {
                            call.respond(HttpStatusCode.Forbidden)
                            return@get
                        }
                        val file = AlbumStore.originalFile(appContext, token, id)
                        if (file == null) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        if (call.request.queryParameters["dl"] == "1") {
                            call.response.header(
                                HttpHeaders.ContentDisposition,
                                "attachment; filename=\"photo_$id.jpg\""
                            )
                        }
                        call.respondOutputStream(ContentType.Image.JPEG) {
                            file.inputStream().use { it.copyTo(this) }
                        }
                    }

                    // دانلود همهٔ عکس‌های انتخاب‌شده در یک فایل ZIP
                    get("/zip/{token}") {
                        val token = call.parameters["token"] ?: ""
                        if (!validToken(token)) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        if (!AlbumStore.isPaid(appContext, token)) {
                            call.respond(HttpStatusCode.Forbidden)
                            return@get
                        }
                        val files = AlbumStore.loadSelection(appContext, token)
                            .mapNotNull { AlbumStore.originalFile(appContext, token, it) }
                        if (files.isEmpty()) {
                            call.respond(HttpStatusCode.NotFound)
                            return@get
                        }
                        call.response.header(
                            HttpHeaders.ContentDisposition,
                            "attachment; filename=\"photos.zip\""
                        )
                        call.respondOutputStream(ContentType.Application.Zip) {
                            ZipOutputStream(this).use { zip ->
                                zip.setLevel(0)
                                files.forEachIndexed { i, f ->
                                    zip.putNextEntry(ZipEntry("photo_${i + 1}.jpg"))
                                    f.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        }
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