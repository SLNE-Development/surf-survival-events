package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.paper.command.executors.anyExecutorSuspend
import dev.slne.surf.survival.events.spleef.command.ROOT_COMMAND
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.resetArenaCommand() = subcommand("reset-arena") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutorSuspend { sender, _ ->
        if (SpleefService.isRoundInProgress()) {
            sender.sendText {
                appendErrorPrefix()
                error("Während einer Runde geht das nicht. Brich sie zuerst mit /$ROOT_COMMAND stop ab.")
            }
            return@anyExecutorSuspend
        }

        val restored = SpleefService.restoreArenaSafely()
        val remaining = SpleefArena.pendingCount()

        if (restored == 0 && remaining == 0) {
            sender.sendText {
                appendInfoPrefix()
                info("Es gibt keine kaputten Blöcke zum Zurücksetzen.")
            }
            return@anyExecutorSuspend
        }

        if (restored > 0) {
            sender.sendText {
                appendSuccessPrefix()
                success("Die Arenen wurden zurückgesetzt:")
                appendSpace()
                variableValue(restored.toString())
                appendSpace()
                success("Blöcke wiederhergestellt.")
            }
        }

        if (remaining > 0) {
            sender.sendText {
                appendErrorPrefix()
                variableValue(remaining.toString())
                appendSpace()
                error("Blöcke konnten nicht zurückgesetzt werden. Lade die Event-Welt mit /$ROOT_COMMAND tp und versuch es dann noch einmal, sonst steht der Grund in der Konsole.")
            }
        }
    }
}
