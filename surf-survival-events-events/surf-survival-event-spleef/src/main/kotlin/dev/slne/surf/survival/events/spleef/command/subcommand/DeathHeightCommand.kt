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
import dev.slne.surf.survival.events.spleef.utils.PermissionList
import org.bukkit.command.CommandSender

fun CommandAPICommand.deathHeightCommand() = subcommand("death-height") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    subcommand("set") {
        doubleArgument("y")

        anyExecutor { sender, args ->
            val y: Double by args
            enableDeathHeight(sender, y)
        }
    }

    subcommand("here") {
        playerExecutor { player, _ ->
            if (!player.requireSpleefWorld()) return@playerExecutor
            enableDeathHeight(player, player.location.blockY.toDouble())
        }
    }

    subcommand("off") {
        anyExecutor { sender, _ ->
            SpleefConfig.edit {
                gameplay = gameplay.copy(deathHeightEnabled = false)
            }

            sender.sendText {
                appendSuccessPrefix()
                success("Die Todeshöhe ist jetzt ausgeschaltet.")
            }
        }
    }
}

private fun enableDeathHeight(sender: CommandSender, y: Double) {
    SpleefConfig.edit {
        gameplay = gameplay.copy(deathHeightEnabled = true, deathHeight = y)
    }

    sender.sendText {
        appendSuccessPrefix()
        success("Todeshöhe gesetzt: Wer unter Y")
        appendSpace()
        variableValue(readableHeight(y))
        appendSpace()
        success("fällt, scheidet aus.")
    }

    val spawnsBelow = SpleefConfig.getConfig().spawns.count { it.y < y }
    if (spawnsBelow == 0) return

    sender.sendText {
        appendErrorPrefix()
        error("Achtung:")
        appendSpace()
        variableValue(spawnsBelow.toString())
        appendSpace()
        error("Spawnpunkt(e) liegen unter der Todeshöhe. Spieler dort scheiden direkt nach dem Start aus.")
    }
}
