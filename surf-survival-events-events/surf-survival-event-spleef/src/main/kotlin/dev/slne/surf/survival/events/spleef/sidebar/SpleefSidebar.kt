package dev.slne.surf.survival.events.spleef.sidebar

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.paper.sidebar.SidebarLine
import dev.slne.surf.api.paper.sidebar.SurfAutoUpdatingSidebar
import dev.slne.surf.api.paper.sidebar.autoUpdatingSidebar
import dev.slne.surf.survival.events.spleef.messaging.formatDuration
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefMode
import dev.slne.surf.survival.events.spleef.service.SpleefService
import dev.slne.surf.survival.events.spleef.service.SpleefState
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.entity.Player
import kotlin.time.Duration.Companion.milliseconds

private const val TOP_COUNT = 3
private const val SIDEBAR_MAX_LINES = 15
private val UPDATE_INTERVAL = 250.milliseconds

private val sidebarLock = Any()
private var sidebar: SurfAutoUpdatingSidebar? = null

fun openSpleefSidebar() {
    val previous = synchronized(sidebarLock) {
        val old = sidebar
        sidebar = createSpleefSidebar()
        old
    }
    previous?.close()
}

fun closeSpleefSidebar() {
    val previous = synchronized(sidebarLock) {
        val old = sidebar
        sidebar = null
        old
    }
    previous?.close()
}

fun Player.addToSpleefSidebar() {
    synchronized(sidebarLock) {
        sidebar?.addViewer(this)
    }
}

fun Player.removeFromSpleefSidebar() {
    synchronized(sidebarLock) {
        sidebar?.removeViewer(this)
    }
}

private fun createSpleefSidebar(): SurfAutoUpdatingSidebar = autoUpdatingSidebar(plugin) {
    maxLines = SIDEBAR_MAX_LINES
    updateInterval = UPDATE_INTERVAL

    buildTitle {
        primary("Frostfall".toSmallCaps(), TextDecoration.BOLD)
    }

    sharedLine { roundLine() }
    sharedLine { modeLine() }
    sharedLine { phaseLine() }
    sharedLine { aliveLine() }
    lines { viewer -> selfTeamLines(viewer) }
    line { viewer -> selfStatusLine(viewer) }
    line { viewer -> selfTimeLine(viewer) }
    emptyLine()
    sharedLine { topHeaderLine() }

    repeat(TOP_COUNT) { index ->
        sharedLine { topLine(index) }
    }
}

private fun roundLine(): Component = buildText {
    val round = SpleefService.roundNumber()

    primary("Runde:".toSmallCaps())
    appendSpace()
    variableValue(if (round > 0) round.toString() else "-")
}

private fun modeLine(): Component = buildText {
    primary("Modus:".toSmallCaps())
    appendSpace()

    if (SpleefService.roundNumber() == 0) {
        variableValue("-")
        return@buildText
    }

    variableValue(SpleefService.variant().displayName)
    if (SpleefService.mode() == SpleefMode.TEAMS) {
        spacer(" · ")
        info(SpleefMode.TEAMS.displayName)
    }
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
    val teamCounts = SpleefService.aliveTeamCounts()

    primary("Lebend:".toSmallCaps())
    appendSpace()

    if (teamCounts.isEmpty()) {
        variableValue(SpleefService.aliveCount().toString())
        spacer("/")
        variableValue(SpleefService.rosterSize().toString())
        return@buildText
    }

    teamCounts.entries.forEachIndexed { index, (team, count) ->
        if (index > 0) spacer(" · ")
        text("${team.displayName} $count", team.textColor)
    }
}

private fun selfTeamLines(viewer: Player): List<SidebarLine> {
    val team = SpleefService.teamOf(viewer.uniqueId) ?: return emptyList()

    return listOf(
        SidebarLine(
            buildText {
                primary("Team:".toSmallCaps())
                appendSpace()
                text(team.displayName, team.textColor)
            }
        )
    )
}

private fun selfStatusLine(viewer: Player): Component {
    val uuid = viewer.uniqueId
    val placement = SpleefService.placementOf(uuid)
    val wonLastRound = SpleefService.state() == SpleefState.FINISHED &&
            SpleefService.lastRoundResult()?.winners?.contains(uuid) == true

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

private fun selfTimeLine(viewer: Player): Component = buildText {
    val millis = SpleefService.survivalMillisOf(viewer.uniqueId)

    primary("Zeit:".toSmallCaps())
    appendSpace()
    variableValue(millis?.let(::formatDuration) ?: "-")
}

private fun topHeaderLine(): Component = buildText {
    gold("${SpleefService.variant().displayName} Top $TOP_COUNT".toSmallCaps(), TextDecoration.BOLD)
}

private fun topLine(index: Int): Component {
    val standing = SpleefService.overallStandings(SpleefService.variant()).getOrNull(index)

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
