package dev.slne.surf.survival.events.spleef.listener

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.paper.event.cancel
import dev.slne.surf.api.paper.util.readableString
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelection
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelectionFeedback
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.util.BoundingBox
import kotlin.math.abs

object ArenaSelectionListener : Listener {

    @EventHandler
    fun onLeftClickBlock(event: PlayerInteractEvent) {
        if (event.action != Action.LEFT_CLICK_BLOCK) return

        val player = event.player
        val variant = ArenaSelection.targetOf(player.uniqueId) ?: return

        event.cancel()
        val block = event.clickedBlock ?: return

        if (!SpleefArena.isArenaWorld(block.world)) {
            player.sendText {
                appendErrorPrefix()
                error("Die Arena muss in der Spleef-Welt")
                appendSpace()
                variableValue(SpleefArena.worldName())
                appendSpace()
                error("liegen.")
            }
            return
        }

        val location = block.location
        val selection = ArenaSelection.offerBlock(player.uniqueId, location)
        if (selection == null) {
            ArenaSelectionFeedback.playPositionSet(player)

            player.sendText {
                appendSuccessPrefix()
                success("Ecke 1:")
                appendSpace()
                variableValue(location.readableString(true))
            }
            return
        }

        val (pos1, pos2) = selection
        val world = block.world
        val box = BoundingBox(
            pos1.x, world.minHeight.toDouble(), pos1.z,
            pos2.x, world.maxHeight.toDouble(), pos2.z
        )

        SpleefConfig.editArena(variant) { it.copy(area = box) }

        ArenaSelection.disable(player.uniqueId)
        ArenaSelectionFeedback.stop(player.uniqueId)
        ArenaSelectionFeedback.playAreaSaved(player)

        val widthX = abs(pos2.x - pos1.x).toInt() + 1
        val widthZ = abs(pos2.z - pos1.z).toInt() + 1

        player.sendText {
            appendSuccessPrefix()
            success("${variant.displayName}-Arena zwischen")
            appendSpace()
            variableValue(pos1.readableString(true))
            appendSpace()
            success("und")
            appendSpace()
            variableValue(pos2.readableString(true))
            appendSpace()
            success("gespeichert (volle Welthöhe).")
            appendNewline()
            info("Fläche:")
            appendSpace()
            variableValue("${widthX}x$widthZ")
            appendSpace()
            info("Blöcke. Der Arena-Modus ist jetzt aus.")
        }
    }
}
