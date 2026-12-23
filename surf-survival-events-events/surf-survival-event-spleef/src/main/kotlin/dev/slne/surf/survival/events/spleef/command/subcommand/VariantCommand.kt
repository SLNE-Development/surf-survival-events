package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.variantCommand(variant: SpleefVariant) = subcommand(variant.commandName) {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    startCommand(variant)
    arenaCommand(variant)
    spawnCommand(variant)
    deathHeightCommand(variant)

    if (variant == SpleefVariant.BRITTLE_ICE) {
        decayDelayCommand()
    }
}
