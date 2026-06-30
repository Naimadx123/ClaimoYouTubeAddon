package zone.vao.claimoYouTube.youtube

import java.util.UUID

data class YouTubeProfile(
    val uuid: UUID,
    val channel: LinkedChannel? = null,
) {
    fun verifiedChannelId(): String? = channel?.takeIf { it.verified && it.channelId.isNotBlank() }?.channelId
}
