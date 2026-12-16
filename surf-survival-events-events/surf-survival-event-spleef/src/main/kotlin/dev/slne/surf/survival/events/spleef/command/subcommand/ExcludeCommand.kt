package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.entitySelectorArgumentOnePlayer
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.ExcludeResult
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import org.bukkit.entity.Player

fun CommandAPICommand.excludeCommand() = subcommand("exclude") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)
    entitySelectorArgumentOnePlayer("player", optional = true)

    playerExecutor { sender, args ->
        val target = args["player"] as? Player ?: sender

        if (!sender.requireActiveSpleef()) return@playerExecutor

        val result = GameService.withGameContext(SpleefGame.KEY) {
            SpleefService.exclude(target)
        }

        when (result) {
            ExcludeResult.EXCLUDED -> {
                sender.sendText {
                    appendSuccessPrefix()
                    variableValue(target.name)
                    appendSpace()
                    success("spielt bei Frostfall nicht mehr mit und schaut nur zu.")
                }

                if (sender !== target) {
                    target.sendText {
                        appendInfoPrefix()
                        info("Du spielst bei Frostfall vorerst nicht mit und schaust nur zu.")
                    }
                }
            }

            ExcludeResult.ALREADY_EXCLUDED -> sender.sendText {
                appendErrorPrefix()
                variableValue(target.name)
                appendSpace()
                error("ist bereits ausgeschlossen.")
            }

            ExcludeResult.ROUND_PREPARING -> sender.sendText {
                appendErrorPrefix()
                error("Die Runde wird gerade vorbereitet. Versuche es in ein paar Sekunden erneut.")
            }
        }
    }
}
