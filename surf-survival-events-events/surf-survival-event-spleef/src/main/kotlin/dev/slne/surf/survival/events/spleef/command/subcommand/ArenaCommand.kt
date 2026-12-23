package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelection
import dev.slne.surf.survival.events.spleef.command.util.ArenaSelectionFeedback
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.arenaCommand(variant: SpleefVariant) = subcommand("arena") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    playerExecutor { player, _ ->
        if (ArenaSelection.toggle(player.uniqueId, variant)) {
            ArenaSelectionFeedback.startActionBar(player, variant)
            ArenaSelectionFeedback.playActivated(player)

            player.sendText {
                appendSuccessPrefix()
                success("Arena-Modus für")
                appendSpace()
                variableValue(variant.displayName)
                appendSpace()
                success("aktiviert. Hau einen Block an für Ecke 1, den nächsten für Ecke 2.")
            }
        } else {
            ArenaSelectionFeedback.stop(player.uniqueId)
            ArenaSelectionFeedback.playDeactivated(player)

            player.sendText {
                appendSuccessPrefix()
                success("Arena-Modus deaktiviert.")
            }
        }
    }
}
