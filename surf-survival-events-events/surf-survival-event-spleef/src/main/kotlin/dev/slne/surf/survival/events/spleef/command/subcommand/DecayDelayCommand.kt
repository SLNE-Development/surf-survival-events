package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.decayDelayCommand() = subcommand("decay-delay") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)
    integerArgument("millis", min = 1, optional = true)

    anyExecutor { sender, args ->
        val millis = args["millis"] as? Int

        if (millis == null) {
            sender.sendText {
                appendInfoPrefix()
                info("Brüchiges Eis bricht aktuell")
                appendSpace()
                variableValue("${SpleefConfig.getConfig().brittleIce.decayDelayMillis} ms")
                appendSpace()
                info("nachdem ein Spieler darauf getreten ist.")
            }
            return@anyExecutor
        }

        SpleefConfig.edit { brittleIce = brittleIce.copy(decayDelayMillis = millis) }

        sender.sendText {
            appendSuccessPrefix()
            success("Brüchiges Eis bricht jetzt")
            appendSpace()
            variableValue("$millis ms")
            appendSpace()
            success("nachdem ein Spieler darauf getreten ist.")
        }
    }
}
