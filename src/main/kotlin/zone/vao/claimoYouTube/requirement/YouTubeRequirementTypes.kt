package zone.vao.claimoYouTube.requirement

import zone.vao.claimoYouTube.youtube.YouTubeAction

object YouTubeRequirementTypes {

    data class Entry(val type: String, val action: YouTubeAction)

    val ENTRIES: List<Entry> = listOf(
        Entry("youtube_subscribe", YouTubeAction.SUBSCRIBE),
        Entry("youtube_comment", YouTubeAction.COMMENT),
        Entry("youtube_like", YouTubeAction.LIKE),
    )
}
