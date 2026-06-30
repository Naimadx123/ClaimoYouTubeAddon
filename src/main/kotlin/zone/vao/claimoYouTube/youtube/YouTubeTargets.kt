package zone.vao.claimoYouTube.youtube

object YouTubeTargets {

    data class Link(val label: String, val url: String)

    private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")
    private val WATCH_V = Regex("[?&]v=([A-Za-z0-9_-]{11})")
    private val SHORT_VIDEO = Regex("(?:youtu\\.be/|/shorts/|/embed/|/v/)([A-Za-z0-9_-]{11})")
    private val HANDLE = Regex("@([A-Za-z0-9_.\\-]{3,30})")
    private val BARE = Regex("[A-Za-z0-9_.\\-]{3,30}")

    fun videoId(input: String): String? {
        val s = input.trim()
        WATCH_V.find(s)?.let { return it.groupValues[1] }
        SHORT_VIDEO.find(s)?.let { return it.groupValues[1] }
        if (s.matches(VIDEO_ID)) return s
        return null
    }

    fun channelId(input: String): String? = CHANNEL_ID.find(input.trim())?.value

    fun handle(input: String): String? {
        val s = input.trim()
        HANDLE.find(s)?.let { return it.groupValues[1] }
        if (!s.contains('/') && !s.startsWith("UC") && s.matches(BARE)) return s
        return null
    }

    fun ensureHttps(url: String): String {
        val s = url.trim()
        return if (s.startsWith("http://") || s.startsWith("https://")) s else "https://$s"
    }

    fun link(action: YouTubeAction, target: String): Link = when (action) {
        YouTubeAction.SUBSCRIBE -> {
            val handle = handle(target)
            val channelId = channelId(target)
            val url = when {
                handle != null -> "https://youtube.com/@$handle"
                channelId != null -> "https://youtube.com/channel/$channelId"
                else -> ensureHttps(target)
            }
            Link(handle?.let { "@$it" } ?: "the channel", url)
        }
        else -> {
            val id = videoId(target)
            if (id != null) Link("youtu.be/$id", "https://youtu.be/$id") else Link("the video", ensureHttps(target))
        }
    }
}
