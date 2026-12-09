package dev.slne.surf.survival.events.spleef.scoreboard

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.paper.scoreboard.SurfAutoUpdatableScoreboard
import dev.slne.surf.api.paper.scoreboard.SurfScoreboardBuilder
import dev.slne.surf.survival.events.spleef.messaging.formatDuration
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefState
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private val activeScoreboards = ConcurrentHashMap<UUID, SurfAutoUpdatableScoreboard>()
private const val TOP_COUNT = 3
private const val SCOREBOARD_MAX_LINES = 15

fun Player.addToSpleefScoreboard() {
    removeFromSpleefScoreboard()

    val scoreboard = createSpleefScoreboard(this)
    scoreboard.enable()
    scoreboard.addViewer(this)

    activeScoreboards[this.uniqueId] = scoreboard
}

fun Player.removeFromSpleefScoreboard() {
    val scoreboard = activeScoreboards.remove(this.uniqueId) ?: return

    scoreboard.removeViewer(this)
    scoreboard.disable()
}

private fun createSpleefScoreboard(selfPlayer: Player): SurfAutoUpdatableScoreboard {
    val builder = SurfScoreboardBuilder.builder(
        buildText {
            primary("Spleef".toSmallCaps(), TextDecoration.BOLD)
        }
    ).maxLines(SCOREBOARD_MAX_LINES)

    builder.addUpdatableLine { roundLine() }
    builder.addUpdatableLine { phaseLine() }
    builder.addUpdatableLine { aliveLine() }
    builder.addUpdatableLine { selfStatusLine(selfPlayer) }
    builder.addUpdatableLine { selfTimeLine(selfPlayer) }
    builder.addEmptyLine()
    builder.addLine(topHeaderLine())

    repeat(TOP_COUNT) { index ->
        builder.addUpdatableLine { topLine(index) }
    }

    return builder.buildAutoUpdatable()
}

private fun roundLine(): Component = buildText {
    val round = SpleefService.roundNumber()

    primary("Runde:".toSmallCaps())
    appendSpace()
    variableValue(if (round > 0) round.toString() else "-")
}

private fun phaseLine(): Component = buildText {
    primary("Phase:".toSmallCaps())
    appendSpace()
    when (SpleefService.state()) {
        SpleefState.IDLE -> info("Wartet")
        SpleefState.PREPARING -> info("Vorbereitung")
        SpleefState.COUNTDOWN -> text("Countdown", NamedTextColor.GOLD)
        SpleefState.RUNNING -> text("Läuft", NamedTextColor.GREEN)
        SpleefState.FINISHED -> info("Beendet")
    }
}

private fun aliveLine(): Component = buildText {
    primary("Lebend:".toSmallCaps())
    appendSpace()
    variableValue(SpleefService.aliveCount().toString())
    spacer("/")
    variableValue(SpleefService.rosterSize().toString())
}

private fun selfStatusLine(selfPlayer: Player): Component {
    val uuid = selfPlayer.uniqueId
    val placement = SpleefService.placementOf(uuid)
    val wonLastRound = SpleefService.state() == SpleefState.FINISHED &&
            SpleefService.lastRoundResult()?.winner == uuid

    return buildText {
        primary("Status:".toSmallCaps())
        appendSpace()
        when {
            SpleefService.isAlive(uuid) -> success("Im Spiel")
            wonLastRound -> gold("Gewinner")
            placement != null -> {
                error("Raus")
                spacer(" · Platz ")
                variableValue(placement.toString())
            }

            else -> info("Wartet")
        }
    }
}

private fun selfTimeLine(selfPlayer: Player): Component = buildText {
    val millis = SpleefService.survivalMillisOf(selfPlayer.uniqueId)

    primary("Zeit:".toSmallCaps())
    appendSpace()
    variableValue(millis?.let(::formatDuration) ?: "-")
}

private fun topHeaderLine(): Component = buildText {
    gold("Gesamt Top $TOP_COUNT".toSmallCaps(), TextDecoration.BOLD)
}

private fun topLine(index: Int): Component {
    val standing = SpleefService.overallStandings().getOrNull(index)

    return buildText {
        variableValue("#${index + 1}")
        appendSpace()
        if (standing == null) {
            info("-")
        } else {
            info(standing.name)
            appendSpace()
            spacer(formatDuration(standing.totalSurvivalMillis))
        }
    }
}
