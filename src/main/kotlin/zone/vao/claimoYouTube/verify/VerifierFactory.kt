package zone.vao.claimoYouTube.verify

import zone.vao.claimoYouTube.config.VerifierType
import zone.vao.claimoYouTube.config.YouTubeConfig
import zone.vao.claimoYouTube.storage.LinkStorage
import java.util.concurrent.Executor
import java.util.logging.Logger

object VerifierFactory {

    fun create(config: YouTubeConfig, storage: LinkStorage, executor: Executor, logger: Logger): YouTubeVerifier =
        when (config.verifierType) {
            VerifierType.MANUAL -> ManualVerifier(storage, config.autoVerifyOwnership, executor)
            VerifierType.API -> YouTubeApiVerifier(
                YouTubeDataApi(config.apiKey), storage, config.commentMaxPages, logger, executor,
            )
        }
}
