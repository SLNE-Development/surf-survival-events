package dev.slne.surf.survival.events.spleef.command

import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.slne.surf.survival.events.spleef.command.subcommand.excludeCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.includeCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.reloadCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.resetArenaCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.setSpectatorSpawnCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.standingsCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.statusCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.stopCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.teleportCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.variantCommand
import dev.slne.surf.survival.events.spleef.service.SpleefVariant

const val ROOT_COMMAND = "frostfall"

fun frostfallCommand() = commandAPICommand(ROOT_COMMAND) {
    SpleefVariant.entries.forEach { variantCommand(it) }
    stopCommand()
    resetArenaCommand()
    teleportCommand()
    setSpectatorSpawnCommand()
    excludeCommand()
    includeCommand()
    standingsCommand()
    statusCommand()
    reloadCommand()
}
