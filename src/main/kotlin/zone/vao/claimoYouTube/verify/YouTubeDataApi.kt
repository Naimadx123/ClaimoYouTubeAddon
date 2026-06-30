package zone.vao.claimoYouTube.verify

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

class SubscriptionsPrivateException : RuntimeException("The player's YouTube subscriptions are private")

class YouTubeDataApi(private val apiKey: String) {

    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    fun channelIdByHandle(handle: String): String? {
        val clean = handle.removePrefix("@")
        json("$BASE/channels?part=id&forHandle=${enc("@$clean")}&key=${enc(apiKey)}").firstItemId()?.let { return it }
        return json("$BASE/channels?part=id&forUsername=${enc(clean)}&key=${enc(apiKey)}").firstItemId()
    }

    fun channelDescription(channelId: String): String? {
        val items = json("$BASE/channels?part=snippet&id=${enc(channelId)}&key=${enc(apiKey)}")
            .getAsJsonArray("items") ?: return null
        val snippet = items.firstOrNull()?.asJsonObject?.getAsJsonObject("snippet") ?: return null
        return snippet.get("description")?.asString
    }

    fun hasCommented(videoId: String, channelId: String, maxPages: Int): Boolean {
        var pageToken: String? = null
        var pages = 0
        do {
            val token = pageToken
            val url = buildString {
                append("$BASE/commentThreads?part=snippet&maxResults=100&order=time")
                append("&videoId=").append(enc(videoId))
                append("&key=").append(enc(apiKey))
                if (token != null) append("&pageToken=").append(enc(token))
            }
            val root = json(url)
            val items = root.getAsJsonArray("items") ?: return false
            for (element in items) {
                val author = element.asJsonObject
                    .getAsJsonObject("snippet")
                    ?.getAsJsonObject("topLevelComment")
                    ?.getAsJsonObject("snippet")
                    ?.getAsJsonObject("authorChannelId")
                    ?.get("value")?.asString
                if (author == channelId) return true
            }
            pageToken = root.get("nextPageToken")?.asString
            pages++
        } while (pageToken != null && pages < maxPages)
        return false
    }

    fun isSubscribed(userChannelId: String, targetChannelId: String): Boolean {
        val url = "$BASE/subscriptions?part=id&channelId=${enc(userChannelId)}" +
            "&forChannelId=${enc(targetChannelId)}&key=${enc(apiKey)}"
        val items = json(url).getAsJsonArray("items") ?: return false
        return items.size() > 0
    }

    private fun json(url: String): JsonObject {
        val request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15))
            .header("Accept", "application/json")
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        val code = response.statusCode()
        if (code == 403 && url.contains("/subscriptions")) throw SubscriptionsPrivateException()
        if (code !in 200..299) throw IllegalStateException("YouTube API HTTP $code: ${response.body().take(200)}")
        return JsonParser.parseString(response.body()).asJsonObject
    }

    private fun JsonObject.firstItemId(): String? =
        getAsJsonArray("items")?.firstOrNull()?.asJsonObject?.get("id")?.asString

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    private companion object {
        const val BASE = "https://www.googleapis.com/youtube/v3"
    }
}
