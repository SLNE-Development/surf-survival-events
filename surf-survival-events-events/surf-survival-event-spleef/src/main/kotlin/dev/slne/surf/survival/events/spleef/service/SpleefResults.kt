package dev.slne.surf.survival.events.spleef.service

import java.util.UUID

data class RoundStanding(
    val uuid: UUID,
    val name: String,
    val placement: Int,
    val survivalMillis: Long
)

data class RoundResult(
    val roundNumber: Int,
    val winner: UUID?,
    val standings: List<RoundStanding>
) {
    val winnerName: String?
        get() = winner?.let { uuid -> standings.firstOrNull { it.uuid == uuid }?.name }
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
    NO_PLAYERS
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
