package zone.vao.claimoYouTube.verify

import zone.vao.claimoYouTube.youtube.YouTubeAction
import java.util.UUID
import java.util.concurrent.CompletableFuture

interface YouTubeVerifier {

    fun resolveChannelId(input: String): CompletableFuture<String?>

    fun verifyOwnership(channelId: String, code: String): CompletableFuture<Boolean>

    fun check(uuid: UUID, action: YouTubeAction, channelId: String, target: String): CompletableFuture<Boolean>
}
