package zone.vao.claimoYouTube

import org.bukkit.plugin.java.JavaPlugin
import zone.vao.claimo.ClaimoApi
import zone.vao.claimo.requirement.RequirementInput
import zone.vao.claimoYouTube.command.YouTubeCommand
import zone.vao.claimoYouTube.config.ConfigLoader
import zone.vao.claimoYouTube.config.YouTubeConfig
import zone.vao.claimoYouTube.requirement.YouTubeRequirement
import zone.vao.claimoYouTube.requirement.YouTubeRequirementTypes
import zone.vao.claimoYouTube.storage.LinkStorage
import zone.vao.claimoYouTube.storage.StorageFactory
import zone.vao.claimoYouTube.verify.VerifierFactory
import zone.vao.claimoYouTube.verify.YouTubeVerifier
import zone.vao.claimoYouTube.youtube.YouTubeAction
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger

class ClaimoYouTubeAddon : JavaPlugin() {

    val ytExecutor = Executors.newCachedThreadPool(DaemonThreadFactory)

    @Volatile
    lateinit var youTubeConfig: YouTubeConfig
        private set

    @Volatile
    lateinit var linkStorage: LinkStorage
        private set

    @Volatile
    lateinit var verifier: YouTubeVerifier
        private set

    private val configLoader = ConfigLoader(this)

    val dialogsSupported: Boolean by lazy {
        runCatching { Class.forName("io.papermc.paper.dialog.Dialog") }.isSuccess
    }

    override fun onEnable() {
        youTubeConfig = configLoader.load()
        linkStorage = StorageFactory.create(this, youTubeConfig.storage)
        verifier = VerifierFactory.create(youTubeConfig, linkStorage, ytExecutor, logger)

        registerRequirementTypes()
        registerPlaceholders()
        registerMiniPlaceholders()

        val command = YouTubeCommand(this)
        getCommand("youtube")?.apply {
            setExecutor(command)
            tabCompleter = command
        } ?: logger.warning("Command 'youtube' is missing from plugin.yml; the /youtube command is unavailable.")

        logger.info("ClaimoYouTubeAddon enabled - ${YouTubeRequirementTypes.ENTRIES.size} requirement types registered (verifier: ${youTubeConfig.verifierType}).")
    }

    override fun onDisable() {
        if (::linkStorage.isInitialized) runCatching { linkStorage.close() }
        runCatching { YouTubeRequirementTypes.ENTRIES.forEach { ClaimoApi.unregisterRequirement(it.type) } }
        ytExecutor.shutdownNow()
    }

    fun reloadConfiguration() {
        val old = if (::linkStorage.isInitialized) linkStorage else null
        youTubeConfig = configLoader.load()
        linkStorage = StorageFactory.create(this, youTubeConfig.storage)
        verifier = VerifierFactory.create(youTubeConfig, linkStorage, ytExecutor, logger)
        old?.let { runCatching { it.close() } }
    }

    private fun registerPlaceholders() {
        if (!server.pluginManager.isPluginEnabled("PlaceholderAPI")) return
        runCatching {
            val expansion = Class.forName("zone.vao.claimoYouTube.hook.YouTubeExpansion")
                .getConstructor(ClaimoYouTubeAddon::class.java)
                .newInstance(this)
            expansion.javaClass.getMethod("register").invoke(expansion)
        }.onFailure { logger.warning("Failed to register the PlaceholderAPI expansion: ${it.message}") }
    }

    private fun registerMiniPlaceholders() {
        if (!server.pluginManager.isPluginEnabled("MiniPlaceholders")) return
        runCatching {
            val expansion = Class.forName("zone.vao.claimoYouTube.hook.YouTubeMiniExpansion")
                .getConstructor(ClaimoYouTubeAddon::class.java)
                .newInstance(this)
            expansion.javaClass.getMethod("register").invoke(expansion)
        }.onFailure { logger.warning("Failed to register the MiniPlaceholders expansion: ${it.message}") }
    }

    private fun registerRequirementTypes() {
        for (entry in YouTubeRequirementTypes.ENTRIES) {
            ClaimoApi.registerRequirement(
                entry.type,
                { cfg ->
                    YouTubeRequirement(
                        action = entry.action,
                        target = cfg.getString("target") ?: "",
                        storage = linkStorage,
                        verifier = verifier,
                        messages = youTubeConfig.messages,
                        requireVerified = youTubeConfig.requireVerifiedOwnership,
                        executor = ytExecutor,
                    )
                },
                listOf(RequirementInput.TextInput("target", inputLabel(entry.action), maxLength = 200)),
            )
        }
    }

    private fun inputLabel(action: YouTubeAction): String = when (action) {
        YouTubeAction.SUBSCRIBE -> "Channel to subscribe to (URL / @handle / UC… id)"
        YouTubeAction.COMMENT -> "Video to comment on (URL or id)"
        YouTubeAction.LIKE -> "Video to like (URL or id)"
    }

    private object DaemonThreadFactory : ThreadFactory {
        private val counter = AtomicInteger(1)
        override fun newThread(runnable: Runnable): Thread =
            Thread(runnable, "ClaimoYouTube-Worker-${counter.getAndIncrement()}").apply { isDaemon = true }
    }
}
