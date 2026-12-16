package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.getValue
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.util.toGamePosition
import dev.slne.surf.survival.events.spleef.command.util.readable
import dev.slne.surf.survival.events.spleef.command.util.requireSpleefWorld
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.spawnCommand(variant: SpleefVariant) = subcommand("spawn") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    subcommand("add") {
        playerExecutor { player, _ ->
            if (!player.requireSpleefWorld()) return@playerExecutor

            val position = player.location.toGamePosition()
            SpleefConfig.editArena(variant) { it.copy(spawns = it.spawns + position) }

            player.sendText {
                appendSuccessPrefix()
                success("${variant.displayName}-Spawnpunkt")
                appendSpace()
                variableValue("#${spawnsOf(variant).size}")
                appendSpace()
                success("gesetzt:")
                appendSpace()
                variableValue(position.readable())
            }
        }
    }

    subcommand("remove") {
        integerArgument("number", min = 1)

        anyExecutor { sender, args ->
            val number: Int by args

            if (number > spawnsOf(variant).size) {
                sender.sendText {
                    appendErrorPrefix()
                    error("Es gibt keinen ${variant.displayName}-Spawnpunkt")
                    appendSpace()
                    variableValue("#$number")
                    error(".")
                }
                return@anyExecutor
            }

            SpleefConfig.editArena(variant) { arena ->
                arena.copy(spawns = arena.spawns.filterIndexed { index, _ -> index != number - 1 })
            }

            sender.sendText {
                appendSuccessPrefix()
                success("${variant.displayName}-Spawnpunkt")
                appendSpace()
                variableValue("#$number")
                appendSpace()
                success("wurde entfernt.")
            }
        }
    }

    subcommand("list") {
        anyExecutor { sender, _ ->
            val spawns = spawnsOf(variant)

            if (spawns.isEmpty()) {
                sender.sendText {
                    appendInfoPrefix()
                    info("Für ${variant.displayName} sind noch keine Spawnpunkte gesetzt.")
                }
                return@anyExecutor
            }

            sender.sendText {
                appendInfoPrefix()
                primary("${variant.displayName}-Spawnpunkte")
                spacer(" (${spawns.size})")
                spawns.forEachIndexed { index, position ->
                    appendNewline()
                    variableValue("#${index + 1}")
                    appendSpace()
                    info(position.readable())
                }
            }
        }
    }

    subcommand("clear") {
        anyExecutor { sender, _ ->
            SpleefConfig.editArena(variant) { it.copy(spawns = emptyList()) }

            sender.sendText {
                appendSuccessPrefix()
                success("Alle ${variant.displayName}-Spawnpunkte wurden entfernt.")
            }
        }
    }
}

private fun spawnsOf(variant: SpleefVariant) = SpleefConfig.getConfig().arenaOf(variant).spawns
