package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.reloadCommand() = subcommand("reload") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        SpleefConfig.reloadFromFile()

        sender.sendText {
            appendSuccessPrefix()
            success("Die Frostfall-Konfiguration wurde neu geladen.")
        }
    }
}
