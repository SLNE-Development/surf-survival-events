package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.entitySelectorArgumentOnePlayer
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.paper.command.executors.playerExecutorSuspend
import dev.slne.surf.survival.events.spleef.command.util.requireActiveSpleef
import dev.slne.surf.survival.events.spleef.service.IncludeResult
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import org.bukkit.entity.Player

fun CommandAPICommand.includeCommand() = subcommand("include") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)
    entitySelectorArgumentOnePlayer("player", optional = true)

    playerExecutorSuspend { sender, args ->
        val target = args["player"] as? Player ?: sender

        if (!sender.requireActiveSpleef()) return@playerExecutorSuspend

        when (SpleefService.include(target)) {
            IncludeResult.INCLUDED -> {
                sender.sendText {
                    appendSuccessPrefix()
                    variableValue(target.name)
                    appendSpace()
                    success("spielt ab der nächsten Runde wieder mit.")
                }

                if (sender !== target) {
                    target.sendText {
                        appendInfoPrefix()
                        info("Du spielst ab der nächsten Frostfall-Runde wieder mit.")
                    }
                }
            }

            IncludeResult.ALREADY_PLAYING -> sender.sendText {
                appendErrorPrefix()
                variableValue(target.name)
                appendSpace()
                error("spielt bereits mit.")
            }

            IncludeResult.FAILED -> sender.sendText {
                appendErrorPrefix()
                variableValue(target.name)
                appendSpace()
                error("konnte nicht ins Event aufgenommen werden. Versuche es gleich noch einmal.")
            }
        }
    }
}
