package dev.slne.surf.survival.events.spleef.command.util

import com.github.shynixn.mccoroutine.folia.scope
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.core.util.runAtFixedRate
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import kotlinx.coroutines.Job
import org.bukkit.Sound
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

object ArenaSelectionFeedback {
    private val actionBarJobs = ConcurrentHashMap<UUID, Job>()

    fun startActionBar(player: Player, variant: SpleefVariant) {
        actionBarJobs.put(player.uniqueId, plugin.scope.runAtFixedRate(1.seconds) {
            player.sendActionBar(
                buildText {
                    success("Arena-Modus aktiv (${variant.displayName}): Ecken per Linksklick setzen")
                }
            )
        })?.cancel()
    }

    fun stop(uuid: UUID) {
        actionBarJobs.remove(uuid)?.cancel()
    }

    fun playActivated(player: Player) = player.playSound(true) {
        type(Sound.BLOCK_NOTE_BLOCK_PLING)
        volume(1f)
        pitch(1.5f)
    }

    fun playDeactivated(player: Player) = player.playSound(true) {
        type(Sound.BLOCK_NOTE_BLOCK_BASS)
        volume(1f)
        pitch(0.7f)
    }

    fun playPositionSet(player: Player) = player.playSound(true) {
        type(Sound.UI_BUTTON_CLICK)
        volume(1f)
        pitch(1f)
    }

    fun playAreaSaved(player: Player) = player.playSound(true) {
        type(Sound.ENTITY_EXPERIENCE_ORB_PICKUP)
        volume(1f)
        pitch(1f)
    }
}
