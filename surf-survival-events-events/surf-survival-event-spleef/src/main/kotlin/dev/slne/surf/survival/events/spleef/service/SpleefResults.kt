package dev.slne.surf.survival.events.spleef.service

import java.util.UUID

data class RoundStanding(
    val uuid: UUID,
    val name: String,
    val placement: Int,
    val survivalMillis: Long,
    val team: SpleefTeam? = null
)

data class RoundResult(
    val roundNumber: Int,
    val variant: SpleefVariant,
    val mode: SpleefMode,
    val winner: UUID?,
    val winningTeam: SpleefTeam?,
    val winners: Set<UUID>,
    val standings: List<RoundStanding>
) {
    val winnerName: String?
        get() = winner?.let { uuid -> standings.firstOrNull { it.uuid == uuid }?.name }

    val winnerNames: List<String>
        get() = standings.filter { it.uuid in winners }.map { it.name }
}

data class OverallStanding(
    val uuid: UUID,
    val name: String,
    val totalSurvivalMillis: Long,
    val roundsPlayed: Int,
    val wins: Int
)

data class ConfigCheck(val label: String, val configured: Boolean)

enum class StartRoundResult {
    STARTED,
    ALREADY_RUNNING,
    CONFIG_INCOMPLETE,
    NO_PLAYERS,
    NOT_ENOUGH_PLAYERS_FOR_TEAMS
}

enum class ExcludeResult {
    EXCLUDED,
    ALREADY_EXCLUDED,
    ROUND_PREPARING
}

enum class IncludeResult {
    INCLUDED,
    ALREADY_PLAYING,
    FAILED
}
