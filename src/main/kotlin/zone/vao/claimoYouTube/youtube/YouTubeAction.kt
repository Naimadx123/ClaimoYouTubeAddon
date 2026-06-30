package zone.vao.claimoYouTube.youtube

enum class YouTubeAction(val key: String, val verb: String, val targetsVideo: Boolean) {
    SUBSCRIBE("subscribe", "Subscribe to", false),
    COMMENT("comment", "Comment on", true),
    LIKE("like", "Like", true);

    companion object {
        fun fromInput(value: String): YouTubeAction? =
            entries.firstOrNull { it.key == value.trim().lowercase() }
    }
}
