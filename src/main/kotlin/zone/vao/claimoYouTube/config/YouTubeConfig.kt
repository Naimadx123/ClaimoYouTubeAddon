package zone.vao.claimoYouTube.config

import zone.vao.claimoYouTube.storage.StorageConfig

enum class VerifierType { API, MANUAL }

data class YouTubeConfig(
    val storage: StorageConfig,
    val verifierType: VerifierType,
    val apiKey: String,
    val commentMaxPages: Int,
    val requireVerifiedOwnership: Boolean,
    val autoVerifyOwnership: Boolean,
    val placeholderTrue: String,
    val placeholderFalse: String,
    val messages: Messages,
)
