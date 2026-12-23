package dev.slne.surf.survival.events.spleef

import com.github.shynixn.mccoroutine.folia.SuspendingJavaPlugin
import dev.slne.surf.api.paper.event.register
import dev.slne.surf.survival.events.base.game.GameRegistry
import dev.slne.surf.survival.events.base.game.GameStopReason
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.frostfallCommand
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.listener.ArenaSelectionListener
import dev.slne.surf.survival.events.spleef.listener.SpleefBlockListener
import dev.slne.surf.survival.events.spleef.listener.SpleefConnectionListener
import dev.slne.surf.survival.events.spleef.listener.SpleefDamageListener
import dev.slne.surf.survival.events.spleef.listener.SpleefMovementListener
import dev.slne.surf.survival.events.spleef.listener.SpleefRestrictionListener
import dev.slne.surf.survival.events.spleef.listener.SpleefSnowballListener
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import org.bukkit.plugin.java.JavaPlugin

val plugin get() = JavaPlugin.getPlugin(PaperMain::class.java)

class PaperMain : SuspendingJavaPlugin() {
    override suspend fun onLoadAsync() {
        SpleefConfig.init()
    }

    override suspend fun onEnableAsync() {
        SpleefArena.load()

        frostfallCommand()
        ArenaSelectionListener.register()
        SpleefBlockListener.register()
        SpleefConnectionListener.register()
        SpleefDamageListener.register()
        SpleefMovementListener.register()
        SpleefRestrictionListener.register()
        SpleefSnowballListener.register()

        GameRegistry.register(SpleefGame.KEY, SpleefGame())
    }

    override suspend fun onDisableAsync() {
        if (GameService.isActiveGame(SpleefGame.KEY)) {
            GameService.stopGameAndWait(GameStopReason.PLUGIN_DISABLE)
        }

        GameRegistry.unregister(SpleefGame.KEY)

        SpleefArena.restoreOwnedRegionsNow()
        SpleefArena.save()
    }
}
