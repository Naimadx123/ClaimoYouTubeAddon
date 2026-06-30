package zone.vao.claimoYouTube.youtube

data class LinkedChannel(
    val handle: String,
    val channelId: String,
    val verified: Boolean = false,
    val ownershipCode: String? = null,
)
