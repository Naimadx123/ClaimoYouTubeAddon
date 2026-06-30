package zone.vao.claimoYouTube.verify

import zone.vao.claimoYouTube.storage.LinkStorage
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeTargets
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.logging.Logger

class YouTubeApiVerifier(
    private val api: YouTubeDataApi,
    private val storage: LinkStorage,
    private val commentMaxPages: Int,
    private val logger: Logger,
    private val executor: Executor,
) : YouTubeVerifier {

    override fun resolveChannelId(input: String): CompletableFuture<String?> =
        CompletableFuture.supplyAsync({
            YouTubeTargets.channelId(input)
                ?: YouTubeTargets.handle(input)?.let { runCatching { api.channelIdByHandle(it) }.getOrNull() }
        }, executor)

    override fun verifyOwnership(channelId: String, code: String): CompletableFuture<Boolean> =
        CompletableFuture.supplyAsync({
            if (code.isBlank() || channelId.isBlank()) return@supplyAsync false
            runCatching { api.channelDescription(channelId)?.contains(code, ignoreCase = true) == true }
                .getOrElse { logger.warning("YouTube ownership check failed: ${it.message}"); false }
        }, executor)

    override fun check(uuid: UUID, action: YouTubeAction, channelId: String, target: String): CompletableFuture<Boolean> =
        CompletableFuture.supplyAsync({
            when (action) {
                YouTubeAction.COMMENT -> {
                    val videoId = YouTubeTargets.videoId(target)
                        ?: return@supplyAsync storage.isApproved(uuid, action, target)
                    runCatching { api.hasCommented(videoId, channelId, commentMaxPages) }
                        .getOrElse { fallback(uuid, action, target, it) }
                }

                YouTubeAction.SUBSCRIBE -> {
                    val targetId = YouTubeTargets.channelId(target)
                        ?: YouTubeTargets.handle(target)?.let { runCatching { api.channelIdByHandle(it) }.getOrNull() }
                        ?: return@supplyAsync storage.isApproved(uuid, action, target)
                    runCatching { api.isSubscribed(channelId, targetId) }
                        .getOrElse { fallback(uuid, action, target, it) }
                }

                YouTubeAction.LIKE -> storage.isApproved(uuid, action, target)
            }
        }, executor)

    private fun fallback(uuid: UUID, action: YouTubeAction, target: String, error: Throwable): Boolean {
        if (error is SubscriptionsPrivateException) {
            logger.info("YouTube: ${action.key} subscriptions are private for a player; using manual approval for '$target'.")
        } else {
            logger.warning("YouTube ${action.key} API check failed (${error.message}); using manual approval for '$target'.")
        }
        return storage.isApproved(uuid, action, target)
    }
}
