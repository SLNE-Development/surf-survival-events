package dev.slne.surf.survival.events.spleef.messaging

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.messages.adventure.showTitle
import dev.slne.surf.api.core.messages.builder.SurfComponentBuilder
import dev.slne.surf.survival.events.spleef.service.RoundResult
import dev.slne.surf.survival.events.spleef.service.RoundStanding
import dev.slne.surf.survival.events.spleef.service.SpleefMode
import dev.slne.surf.survival.events.spleef.service.SpleefTeam
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.FireworkEffect
import org.bukkit.Sound
import org.bukkit.entity.EntityType
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import java.util.UUID

object SpleefMessenger {

    fun broadcastRoundStart(
        recipients: Collection<Player>,
        roundNumber: Int,
        playerCount: Int,
        variant: SpleefVariant,
        mode: SpleefMode
    ) {
        recipients.forEach { viewer ->
            viewer.sendText {
                appendInfoPrefix()
                info(if (mode == SpleefMode.TEAMS) "Team-Runde" else "Runde")
                appendSpace()
                variableValue(roundNumber.toString())
                appendSpace()
                spacer("(")
                variableValue(variant.displayName)
                spacer(")")
                appendSpace()
                info("startet mit")
                appendSpace()
                variableValue(playerCount.toString())
                appendSpace()
                info("Spielern!")
            }
        }
    }

    fun broadcastTeams(recipients: Collection<Player>, lineup: Map<SpleefTeam, List<String>>) {
        recipients.forEach { viewer ->
            viewer.sendText {
                appendInfoPrefix()
                info("Die Teams:")
                lineup.forEach { (team, names) ->
                    appendNewline()
                    spacer("- ")
                    text("Team ${team.displayName}", team.textColor)
                    spacer(": ")
                    variableValue(names.joinToString(", "))
                }
            }
        }
    }

    fun broadcastCountdown(recipients: Collection<Player>, secondsRemaining: Int, teams: Map<UUID, SpleefTeam>) {
        recipients.forEach { player ->
            val team = teams[player.uniqueId]

            player.showTitle {
                title { text(secondsRemaining.toString(), NamedTextColor.GOLD) }
                if (team != null) {
                    subtitle {
                        info("Du bist in")
                        appendSpace()
                        text("Team ${team.displayName}", team.textColor)
                    }
                }
                times {
                    fadeIn(0)
                    stay(20)
                    fadeOut(0)
                }
            }

            player.playSound(true) {
                type(Sound.BLOCK_NOTE_BLOCK_HAT)
                volume(0.6f)
                pitch(1f)
            }
        }
    }

    fun broadcastGo(recipients: Collection<Player>, variant: SpleefVariant) {
        recipients.forEach { player ->
            player.showTitle {
                title { text("LOS!", NamedTextColor.GREEN) }
                subtitle {
                    when (variant) {
                        SpleefVariant.SPLEEF -> info("Abbauen und Schneebälle sind an")
                        SpleefVariant.BRITTLE_ICE -> info("Bleib in Bewegung, das Eis bricht!")
                    }
                }
                times {
                    fadeIn(0)
                    stay(30)
                    fadeOut(10)
                }
            }

            player.playSound(true) {
                type(Sound.ENTITY_PLAYER_LEVELUP)
                volume(0.7f)
                pitch(1f)
            }
        }
    }

    fun playSnowballHit(shooter: Player) {
        shooter.playSound(true) {
            type(Sound.ENTITY_ARROW_HIT_PLAYER)
            volume(0.5f)
            pitch(1.2f)
        }
    }

    fun playEliminationEffects(player: Player) {
        player.world.strikeLightningEffect(player.location)

        player.playSound(true) {
            type(Sound.ENTITY_LIGHTNING_BOLT_THUNDER)
            volume(0.5f)
            pitch(1f)
        }
    }

    fun broadcastElimination(
        recipients: Collection<Player>,
        standing: RoundStanding,
        killerName: String?,
        killerTeam: SpleefTeam?
    ) {
        recipients.forEach { viewer ->
            viewer.sendText {
                appendErrorPrefix()
                spleefPlayerName(standing.name, standing.team)
                appendSpace()
                if (killerName != null) {
                    error("wurde von")
                    appendSpace()
                    spleefPlayerName(killerName, killerTeam)
                    appendSpace()
                    error("ausgeschaltet!")
                } else {
                    error("ist raus!")
                }
                appendSpace()
                spacer("(Platz ")
                variableValue(standing.placement.toString())
                spacer(", ")
                variableValue(formatDuration(standing.survivalMillis))
                spacer(")")
            }
        }
    }

    fun broadcastLeft(recipients: Collection<Player>, name: String) {
        recipients.forEach { viewer ->
            viewer.sendText {
                appendErrorPrefix()
                variableValue(name)
                appendSpace()
                error("hat die Runde verlassen.")
            }
        }
    }

    fun broadcastRoundResult(recipients: Collection<Player>, result: RoundResult) {
        val winnerName = result.winnerName
        val winningTeam = result.winningTeam

        recipients.forEach { player ->
            player.showTitle {
                title {
                    when {
                        winningTeam != null -> text("Team ${winningTeam.displayName}", winningTeam.textColor)
                        winnerName != null -> text(winnerName, NamedTextColor.GOLD)
                        else -> text("Runde vorbei", NamedTextColor.GOLD)
                    }
                }
                subtitle {
                    if (winningTeam != null || winnerName != null) info("gewinnt Runde ${result.roundNumber}!")
                }
                times {
                    fadeIn(5)
                    stay(60)
                    fadeOut(10)
                }
            }

            player.sendText {
                appendSuccessPrefix()
                success("Runde ${result.roundNumber} ist vorbei.")
                if (winningTeam != null) {
                    appendNewline()
                    info("Gewinner:")
                    appendSpace()
                    text("Team ${winningTeam.displayName}", winningTeam.textColor)
                    appendSpace()
                    spacer("(")
                    variableValue(result.winnerNames.joinToString(", "))
                    spacer(")")
                }
                result.standings.take(3).forEach { standing ->
                    appendNewline()
                    variableValue("#${standing.placement}")
                    appendSpace()
                    spleefPlayerName(standing.name, standing.team)
                    appendSpace()
                    spacer("(")
                    variableValue(formatDuration(standing.survivalMillis))
                    spacer(")")
                }
            }
        }
    }

    fun playWinnerFanfare(player: Player) {
        val firework = player.world.spawnEntity(player.location, EntityType.FIREWORK_ROCKET) as Firework
        firework.fireworkMeta = firework.fireworkMeta.apply {
            addEffect(
                FireworkEffect.builder()
                    .withColor(Color.AQUA, Color.WHITE)
                    .withFade(Color.BLUE)
                    .with(FireworkEffect.Type.BURST)
                    .trail(true)
                    .flicker(true)
                    .build()
            )
            power = 0
        }
        firework.detonate()

        player.playSound(true) {
            type(Sound.UI_TOAST_CHALLENGE_COMPLETE)
            volume(1f)
            pitch(1.2f)
        }
    }

    fun sendSittingOut(player: Player) {
        player.sendText {
            appendErrorPrefix()
            error("Du konntest nicht rechtzeitig in die Arena gebracht werden und schaust diese Runde zu.")
        }
    }

    fun broadcastRoundAborted(recipients: Collection<Player>, reason: String? = null) {
        recipients.forEach { viewer ->
            viewer.sendText {
                appendErrorPrefix()
                error("Die Runde wurde abgebrochen und zählt nicht.")
                if (reason != null) {
                    appendSpace()
                    error(reason)
                }
            }
        }
    }
}

fun SurfComponentBuilder.spleefPlayerName(name: String, team: SpleefTeam?) {
    if (team == null) {
        variableValue(name)
    } else {
        text(name, team.textColor)
    }
}

fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val tenths = (millis % 1000) / 100
    return if (minutes > 0) {
        "%d:%02d.%d".format(minutes, seconds, tenths)
    } else {
        "%d.%ds".format(seconds, tenths)
    }
}
