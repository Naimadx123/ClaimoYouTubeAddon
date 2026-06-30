package zone.vao.claimoYouTube.verify

import zone.vao.claimoYouTube.storage.LinkStorage
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeTargets
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

class ManualVerifier(
    private val storage: LinkStorage,
    private val autoVerifyOwnership: Boolean,
    private val executor: Executor,
) : YouTubeVerifier {

    override fun resolveChannelId(input: String): CompletableFuture<String?> =
        CompletableFuture.completedFuture(YouTubeTargets.channelId(input))

    override fun verifyOwnership(channelId: String, code: String): CompletableFuture<Boolean> =
        CompletableFuture.completedFuture(autoVerifyOwnership)

    override fun check(uuid: UUID, action: YouTubeAction, channelId: String, target: String): CompletableFuture<Boolean> =
        CompletableFuture.supplyAsync({ storage.isApproved(uuid, action, target) }, executor)
}
