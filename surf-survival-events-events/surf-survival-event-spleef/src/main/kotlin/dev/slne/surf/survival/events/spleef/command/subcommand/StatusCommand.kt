package dev.slne.surf.survival.events.spleef.command.subcommand

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.command.util.readableHeight
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefSpawnPicker
import dev.slne.surf.survival.events.spleef.service.SpleefState
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import dev.slne.surf.survival.events.spleef.utils.PermissionList

fun CommandAPICommand.statusCommand() = subcommand("status") {
    withPermission(PermissionList.COMMAND_COMMUNITY_MANAGER)

    anyExecutor { sender, _ ->
        val active = GameService.isActiveGame(SpleefGame.KEY)
        val state = SpleefService.state()
        val round = SpleefService.roundNumber()
        val variant = SpleefService.variant()

        sender.sendText {
            appendInfoPrefix()
            primary("Frostfall Status")

            appendNewline()
            info("Session:")
            appendSpace()
            if (active) success("AKTIV") else error("INAKTIV")

            appendNewline()
            info("Runde:")
            appendSpace()
            when (state) {
                SpleefState.IDLE -> variableValue(if (round > 0) "Wartet auf Runde ${round + 1}" else "Noch keine Runde")
                SpleefState.PREPARING -> variableValue("Runde $round wird vorbereitet")
                SpleefState.COUNTDOWN -> variableValue("Runde $round im Countdown")
                SpleefState.RUNNING -> {
                    variableValue("Runde $round läuft")
                    appendSpace()
                    spacer("(")
                    variableValue("${SpleefService.aliveCount()}/${SpleefService.rosterSize()}")
                    spacer(" leben)")
                }

                SpleefState.FINISHED -> variableValue("Runde $round beendet")
            }
            if (round > 0 && state != SpleefState.IDLE) {
                spacer(" · ")
                variableValue(variant.displayName)
            }

            val excludedNames = SpleefService.excludedPlayers().map(SpleefService::nameOf)
            appendNewline()
            info("Ausgeschlossen:")
            appendSpace()
            if (excludedNames.isEmpty()) {
                variableValue("niemand")
            } else {
                variableValue(excludedNames.joinToString(", "))
            }

            appendNewline()
            info("Zuschauer-Spawn:")
            appendSpace()
            if (SpleefService.isSpectatorSpawnSet()) success("OK") else error("NICHT GESETZT")

            appendNewline()
            info("Kaputte Blöcke:")
            appendSpace()
            variableValue(SpleefArena.pendingCount().toString())

            SpleefVariant.entries.forEach { configVariant ->
                appendNewline()
                info("${configVariant.displayName}:")
                appendSpace()
                if (SpleefService.isReady(configVariant)) success("BEREIT") else error("NICHT BEREIT")

                SpleefService.configChecks(configVariant).forEach { check ->
                    appendNewline()
                    spacer("- ")
                    variableValue(check.label)
                    spacer(":")
                    appendSpace()
                    if (check.configured) success("OK") else error("NICHT GESETZT")
                }

                val unknownBlocks = SpleefArena.unknownMaterials(configVariant)
                if (unknownBlocks.isNotEmpty()) {
                    appendNewline()
                    spacer("- ")
                    variableValue("Unbekannte Blöcke")
                    spacer(":")
                    appendSpace()
                    error("${unknownBlocks.joinToString(", ")} (werden ignoriert, Schreibweise in der config.yml prüfen)")
                }

                val arena = SpleefConfig.getConfig().arenaOf(configVariant)
                val spawnsOutside = SpleefSpawnPicker.spawnsOutsideArena(configVariant)
                appendNewline()
                spacer("- ")
                variableValue("Spawns")
                spacer(":")
                appendSpace()
                info("zufällig + ${arena.spawns.size} fest, mind. ${readableHeight(arena.minSpawnDistance)} Blöcke Abstand")
                if (spawnsOutside > 0) {
                    appendSpace()
                    error("($spawnsOutside außerhalb der Arena, werden übersprungen)")
                }

                appendNewline()
                spacer("- ")
                variableValue("Todeshöhe")
                spacer(":")
                appendSpace()
                if (arena.deathHeightEnabled) {
                    variableValue("unter Y ${readableHeight(arena.deathHeight)}")
                } else {
                    info("aus")
                }

                if (configVariant == SpleefVariant.BRITTLE_ICE) {
                    appendNewline()
                    spacer("- ")
                    variableValue("Zerfallszeit")
                    spacer(":")
                    appendSpace()
                    info("${SpleefConfig.getConfig().brittleIce.decayDelayMillis} ms")
                }
            }
        }
    }
}
