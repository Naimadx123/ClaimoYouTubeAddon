package zone.vao.claimoYouTube.storage

import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeProfile
import java.util.UUID

interface LinkStorage {

    fun loadProfile(uuid: UUID): YouTubeProfile

    fun saveProfile(profile: YouTubeProfile)

    fun isApproved(uuid: UUID, action: YouTubeAction, target: String): Boolean

    fun approve(uuid: UUID, action: YouTubeAction, target: String)

    fun revoke(uuid: UUID, action: YouTubeAction, target: String)

    fun close()

    companion object {
        fun normalizeTarget(target: String): String =
            target.trim().lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .trimEnd('/')
    }
}
