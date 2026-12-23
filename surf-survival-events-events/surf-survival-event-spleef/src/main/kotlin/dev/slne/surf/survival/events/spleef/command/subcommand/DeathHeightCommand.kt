package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.doubleArgument
import dev.jorel.commandapi.kotlindsl.getValue
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.spleef.command.util.readableHeight
import dev.slne.surf.survival.events.spleef.command.util.requireSpleefWorld
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import org.bukkit.command.CommandSender

fun CommandAPICommand.deathHeightCommand(variant: SpleefVariant) = subcommand("death-height") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    subcommand("set") {
        doubleArgument("y")

        anyExecutor { sender, args ->
            val y: Double by args
            enableDeathHeight(sender, variant, y)
        }
    }

    subcommand("here") {
        playerExecutor { player, _ ->
            if (!player.requireSpleefWorld()) return@playerExecutor
            enableDeathHeight(player, variant, player.location.blockY.toDouble())
        }
    }

    subcommand("off") {
        anyExecutor { sender, _ ->
            SpleefConfig.editArena(variant) { it.copy(deathHeightEnabled = false) }

            sender.sendText {
                appendSuccessPrefix()
                success("Die Todeshöhe für")
                appendSpace()
                variableValue(variant.displayName)
                appendSpace()
                success("ist jetzt ausgeschaltet.")
            }
        }
    }
}

private fun enableDeathHeight(sender: CommandSender, variant: SpleefVariant, y: Double) {
    SpleefConfig.editArena(variant) { it.copy(deathHeightEnabled = true, deathHeight = y) }

    sender.sendText {
        appendSuccessPrefix()
        success("${variant.displayName}-Todeshöhe gesetzt: Wer unter Y")
        appendSpace()
        variableValue(readableHeight(y))
        appendSpace()
        success("fällt, scheidet aus.")
    }

    val spawnsBelow = SpleefConfig.getConfig().arenaOf(variant).spawns.count { it.y < y }
    if (spawnsBelow == 0) return

    sender.sendText {
        appendErrorPrefix()
        error("Achtung:")
        appendSpace()
        variableValue(spawnsBelow.toString())
        appendSpace()
        error("feste(r) Spawnpunkt(e) liegen unter der Todeshöhe und werden beim Rundenstart übersprungen.")
    }
}
