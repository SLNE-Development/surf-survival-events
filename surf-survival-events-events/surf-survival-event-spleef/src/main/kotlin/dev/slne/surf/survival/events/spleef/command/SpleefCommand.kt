package dev.slne.surf.survival.events.spleef.command

import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.slne.surf.survival.events.spleef.command.subcommand.arenaCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.deathHeightCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.excludeCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.includeCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.reloadCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.setSpectatorSpawnCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.spawnCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.standingsCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.startCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.statusCommand
import dev.slne.surf.survival.events.spleef.command.subcommand.stopCommand

fun spleefCommand() = commandAPICommand("spleef") {
    startCommand()
    stopCommand()
    arenaCommand()
    spawnCommand()
    setSpectatorSpawnCommand()
    deathHeightCommand()
    excludeCommand()
    includeCommand()
    standingsCommand()
    statusCommand()
    reloadCommand()
}
