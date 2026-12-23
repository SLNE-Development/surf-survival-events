package dev.slne.surf.survival.events.spleef.service

import com.github.shynixn.mccoroutine.folia.entityDispatcher
import com.github.shynixn.mccoroutine.folia.globalRegionDispatcher
import com.github.shynixn.mccoroutine.folia.launch
import dev.slne.surf.survival.events.base.game.GameContext
import dev.slne.surf.survival.events.base.game.ParticipantRole
import dev.slne.surf.survival.events.base.game.PlayerRemoveReason
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.base.service.GameService.MoveParticipantResult
import dev.slne.surf.survival.events.base.util.GamePosition
import dev.slne.surf.survival.events.spleef.command.ROOT_COMMAND
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.messaging.SpleefMessenger
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.utils.isFolia
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withTimeoutOrNull
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.persistence.PersistentDataType
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

object SpleefService {

    private val UNSET_POSITION = GamePosition(0.0, 0.0, 0.0)
    private val PREPARE_TIMEOUT = 15.seconds
    private const val VOID_RESCUE_COOLDOWN_MILLIS = 1000L

    private val previousGameModeKey = NamespacedKey(plugin, "previous_game_mode")

    private val lock = ReentrantLock()

    @Volatile
    private var state = SpleefState.IDLE
    private var roundId = 0
    private var roundNumber = 0
    private var roundStartedAt = 0L
    private var startingPlayerCount = 0
    private var roundJob: Job? = null
    private var lastRound: RoundResult? = null
    private val roster = LinkedHashSet<UUID>()
    private val alive = LinkedHashSet<UUID>()
    private val prepared = HashSet<UUID>()
    private val eliminations = ArrayList<RoundStanding>()
    private val totals = HashMap<SpleefVariant, HashMap<UUID, OverallStanding>>()
    private val excluded = LinkedHashSet<UUID>()
    private var variant = SpleefVariant.SPLEEF
    private var mode = SpleefMode.SOLO
    private val teams = HashMap<UUID, SpleefTeam>()

    private val names = ConcurrentHashMap<UUID, String>()
    private val previousGameModes = ConcurrentHashMap<UUID, GameMode>()
    private val lastAttacks = ConcurrentHashMap<UUID, Attack>()
    private val lastVoidRescues = ConcurrentHashMap<UUID, Long>()

    private data class Attack(val attacker: UUID, val timestamp: Long)

    private data class SpawnAssignment(val player: Player, val spawn: Location, val team: SpleefTeam?)

    private data class RoundStart(
        val round: Int,
        val displayNumber: Int,
        val participants: List<Player>,
        val teamAssignment: Map<UUID, SpleefTeam>
    )

    private class CountdownStart(val dropped: List<UUID>, val roster: Set<UUID>, val teamCount: Int)

    private class RoundEnd(val round: Int, val result: RoundResult, val members: List<UUID>, val survivors: List<UUID>)

    fun state(): SpleefState = state

    fun variant(): SpleefVariant = lock.withLock { variant }

    fun mode(): SpleefMode = lock.withLock { mode }

    fun teamOf(uuid: UUID): SpleefTeam? = lock.withLock { teams[uuid] }

    fun areTeammates(first: UUID, second: UUID): Boolean = lock.withLock {
        val team = teams[first]
        mode == SpleefMode.TEAMS && team != null && team == teams[second]
    }

    fun aliveTeamCounts(): Map<SpleefTeam, Int> = lock.withLock {
        SpleefTeam.entries
            .filter { teams.containsValue(it) }
            .associateWith { team -> alive.count { teams[it] == team } }
    }

    fun roundNumber(): Int = lock.withLock { roundNumber }

    fun aliveCount(): Int = lock.withLock { alive.size }

    fun rosterSize(): Int = lock.withLock { roster.size }

    fun isAlive(uuid: UUID): Boolean = lock.withLock { uuid in alive }

    fun isRoundInProgress(): Boolean {
        val current = state
        return current == SpleefState.PREPARING || current == SpleefState.COUNTDOWN || current == SpleefState.RUNNING
    }

    fun isAliveInRunningRound(uuid: UUID): Boolean {
        if (state != SpleefState.RUNNING) return false
        return lock.withLock { state == SpleefState.RUNNING && uuid in alive }
    }

    fun isAliveInRound(uuid: UUID, round: Int): Boolean {
        if (state != SpleefState.RUNNING) return false
        return lock.withLock { state == SpleefState.RUNNING && roundId == round && uuid in alive }
    }

    fun isFrozen(uuid: UUID): Boolean {
        if (state != SpleefState.PREPARING && state != SpleefState.COUNTDOWN) return false
        return lock.withLock {
            (state == SpleefState.PREPARING || state == SpleefState.COUNTDOWN) && uuid in alive
        }
    }

    fun placementOf(uuid: UUID): Int? = lock.withLock {
        eliminations.firstOrNull { it.uuid == uuid }?.placement
    }

    fun survivalMillisOf(uuid: UUID): Long? = lock.withLock {
        val eliminated = eliminations.firstOrNull { it.uuid == uuid }
        when {
            eliminated != null -> eliminated.survivalMillis
            state == SpleefState.RUNNING && uuid in alive -> System.currentTimeMillis() - roundStartedAt
            else -> null
        }
    }

    fun lastRoundResult(): RoundResult? = lock.withLock { lastRound }

    fun isExcluded(uuid: UUID): Boolean = lock.withLock { uuid in excluded }

    fun excludedPlayers(): List<UUID> = lock.withLock { excluded.toList() }

    fun overallStandings(variant: SpleefVariant): List<OverallStanding> = lock.withLock {
        totals[variant].orEmpty().values.sortedWith(
            compareByDescending<OverallStanding> { it.totalSurvivalMillis }
                .thenByDescending { it.wins }
                .thenBy { it.name.lowercase() }
        )
    }

    fun recordAttack(target: UUID, attacker: UUID) {
        lastAttacks[target] = Attack(attacker, System.currentTimeMillis())
    }

    fun isSpectatorSpawnSet(): Boolean = SpleefConfig.getConfig().spectatorSpawn != UNSET_POSITION

    fun configChecks(variant: SpleefVariant): List<ConfigCheck> {
        val blocks = when (variant) {
            SpleefVariant.SPLEEF -> ConfigCheck("Abbaubare Blöcke", SpleefArena.breakableMaterials().isNotEmpty())
            SpleefVariant.BRITTLE_ICE -> ConfigCheck("Zerbrechende Blöcke", SpleefArena.decayMaterials().isNotEmpty())
        }

        return listOf(
            ConfigCheck("Arena", SpleefArena.isConfigured(variant)),
            blocks
        )
    }

    fun isReady(variant: SpleefVariant): Boolean {
        return isSpectatorSpawnSet() && configChecks(variant).all { it.configured }
    }

    fun validateConfig() {
        check(isSpectatorSpawnSet()) {
            "Der Zuschauer-Spawn ist nicht gesetzt. Geh mit /$ROOT_COMMAND tp in die Event-Welt und setze ihn mit /$ROOT_COMMAND set-spectator-spawn."
        }
        check(SpleefVariant.entries.any(::isReady)) {
            "Weder Spleef noch Brittle Ice ist fertig eingerichtet (/$ROOT_COMMAND status)."
        }
    }

    context(context: GameContext)
    fun onSessionStarted() {
        val previousJob = lock.withLock {
            val job = roundJob
            roundJob = null
            state = SpleefState.IDLE
            roundNumber = 0
            startingPlayerCount = 0
            lastRound = null
            roster.clear()
            alive.clear()
            prepared.clear()
            eliminations.clear()
            totals.clear()
            excluded.clear()
            teams.clear()
            variant = SpleefVariant.SPLEEF
            mode = SpleefMode.SOLO
            job
        }
        previousJob?.cancel()
        lastAttacks.clear()
        lastVoidRescues.clear()

        context.onlineEventPlayers.forEach { sendToWaitingArea(it) }
        plugin.launch(plugin.globalRegionDispatcher) { restoreArenaSafely() }
    }

    suspend fun onSessionStopped() {
        val disabling = !plugin.isEnabled

        val previousJob = lock.withLock {
            val job = roundJob
            roundJob = null
            state = SpleefState.IDLE
            roster.clear()
            alive.clear()
            prepared.clear()
            eliminations.clear()
            excluded.clear()
            teams.clear()
            mode = SpleefMode.SOLO
            job
        }
        previousJob?.cancel()
        lastAttacks.clear()
        lastVoidRescues.clear()

        val pendingPlayers = previousGameModes.keys.mapNotNull(Bukkit::getPlayer)

        if (disabling) {
            if (!isFolia) {
                pendingPlayers.filter { Bukkit.isOwnedByCurrentRegion(it) }.forEach(::resetPlayer)
            }
            return
        }

        pendingPlayers.forEach { player ->
            plugin.launch(plugin.entityDispatcher(player)) { resetPlayer(player) }
        }
        restoreArenaSafely()
    }

    suspend fun restoreArenaSafely(): Int {
        return try {
            SpleefArena.restore()
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            plugin.componentLogger.error("Failed to restore the spleef arena.", e)
            0
        }
    }

    context(context: GameContext)
    fun sendToWaitingArea(player: Player) {
        val location = SpleefConfig.getConfig().spectatorSpawn.toLocation()
        plugin.launch(plugin.entityDispatcher(player)) {
            player.teleportAsync(location).await()
        }
    }

    context(context: GameContext)
    fun rescueFromVoid(player: Player) {
        val now = System.currentTimeMillis()
        val previous = lastVoidRescues[player.uniqueId]
        if (previous != null && now - previous < VOID_RESCUE_COOLDOWN_MILLIS) return

        lastVoidRescues[player.uniqueId] = now
        sendToWaitingArea(player)
    }

    const val MIN_TEAM_COUNT = 2

    fun maxTeamCount(): Int = SpleefTeam.entries.size

    fun defaultTeamCount(): Int = SpleefConfig.getConfig().gameplay.teamCount.coerceIn(MIN_TEAM_COUNT, maxTeamCount())

    context(context: GameContext)
    fun startRound(
        roundVariant: SpleefVariant,
        roundMode: SpleefMode,
        requestedTeamCount: Int = defaultTeamCount()
    ): StartRoundResult {
        if (!isReady(roundVariant)) return StartRoundResult.CONFIG_INCOMPLETE

        val candidates = context.participantPlayers.mapNotNull(Bukkit::getPlayer)
        val teamCount = requestedTeamCount.coerceIn(MIN_TEAM_COUNT, maxTeamCount())

        val (round, displayNumber, participants, teamAssignment) = lock.withLock {
            if (state != SpleefState.IDLE && state != SpleefState.FINISHED) {
                return StartRoundResult.ALREADY_RUNNING
            }

            val players = candidates.filter { it.uniqueId !in excluded }.shuffled()
            if (players.isEmpty()) return StartRoundResult.NO_PLAYERS
            if (roundMode == SpleefMode.TEAMS && players.size < teamCount) {
                return StartRoundResult.NOT_ENOUGH_PLAYERS_FOR_TEAMS
            }

            state = SpleefState.PREPARING
            roundId++
            roundNumber++
            startingPlayerCount = 0
            variant = roundVariant
            mode = roundMode
            roster.clear()
            alive.clear()
            prepared.clear()
            eliminations.clear()
            teams.clear()
            players.forEachIndexed { index, player ->
                roster += player.uniqueId
                alive += player.uniqueId
                if (roundMode == SpleefMode.TEAMS) {
                    teams[player.uniqueId] = SpleefTeam.entries[index % teamCount]
                }
            }
            RoundStart(roundId, roundNumber, players, teams.toMap())
        }

        lastAttacks.clear()
        participants.forEach {
            names[it.uniqueId] = it.name
            GameService.setParticipantRole(it.uniqueId, ParticipantRole.PLAYER)
        }

        val job = plugin.launch(plugin.globalRegionDispatcher, CoroutineStart.LAZY) {
            runRound(round, displayNumber, roundVariant, roundMode, participants, teamAssignment, teamCount)
        }

        val stillPreparing = lock.withLock {
            if (roundId == round && state == SpleefState.PREPARING) {
                roundJob = job
                true
            } else {
                false
            }
        }

        if (stillPreparing) job.start() else job.cancel()

        return StartRoundResult.STARTED
    }

    context(context: GameContext)
    private suspend fun assignSpawns(
        round: Int,
        roundVariant: SpleefVariant,
        participants: List<Player>,
        teamAssignment: Map<UUID, SpleefTeam>,
        teamCount: Int
    ): List<SpawnAssignment>? {
        val plan = SpleefSpawnPicker.pick(roundVariant, participants.map { it.uniqueId }, teamAssignment, teamCount)

        if (plan == null) {
            plugin.componentLogger.warn("No spawn spot found in the ${roundVariant.displayName} arena, aborting the round.")
            stopRound("In der ${roundVariant.displayName}-Arena wurde kein Platz zum Spawnen gefunden.", round)
            return null
        }

        if (plan.crowded) {
            val minDistance = SpleefConfig.getConfig().arenaOf(roundVariant).minSpawnDistance
            plugin.componentLogger.warn(
                "The ${roundVariant.displayName} arena is too small to keep $minDistance blocks between ${participants.size} spawns, some players spawn closer together."
            )
        }

        return participants.mapNotNull { player ->
            plan.spawns[player.uniqueId]?.let { SpawnAssignment(player, it, teamAssignment[player.uniqueId]) }
        }
    }

    context(context: GameContext)
    private suspend fun runRound(
        round: Int,
        displayNumber: Int,
        roundVariant: SpleefVariant,
        roundMode: SpleefMode,
        participants: List<Player>,
        teamAssignment: Map<UUID, SpleefTeam>,
        teamCount: Int
    ) {
        try {
            SpleefArena.restore()

            val assignments = assignSpawns(round, roundVariant, participants, teamAssignment, teamCount) ?: return
            preparePlayers(round, assignments, roundVariant)

            val countdownStart = beginCountdown(round) ?: return
            releaseUnprepared(countdownStart.dropped)

            val abortReason = when {
                countdownStart.roster.isEmpty() -> "Niemand konnte in die Arena gebracht werden."
                roundMode == SpleefMode.SOLO && participants.size > 1 && countdownStart.roster.size < 2 ->
                    "Nur ein Spieler ist in der Arena angekommen."
                roundMode == SpleefMode.TEAMS && countdownStart.teamCount < 2 ->
                    "Nur ein Team ist in der Arena angekommen."
                else -> null
            }
            if (abortReason != null) {
                stopRound(abortReason, round)
                return
            }

            SpleefMessenger.broadcastRoundStart(eventAudience(), displayNumber, countdownStart.roster.size, roundVariant, roundMode)
            if (roundMode == SpleefMode.TEAMS) {
                val lineup = assignments
                    .filter { it.player.uniqueId in countdownStart.roster }
                    .mapNotNull { assignment -> assignment.team?.let { it to assignment.player.name } }
                    .groupBy({ it.first }, { it.second })
                    .toSortedMap()
                SpleefMessenger.broadcastTeams(eventAudience(), lineup)
            }

            val countdown = SpleefConfig.getConfig().gameplay.startCountdownSeconds
            for (remaining in countdown downTo 1) {
                SpleefMessenger.broadcastCountdown(onlineRoster(), remaining, teamAssignment)
                delay(1.seconds)
            }

            val started = lock.withLock {
                if (roundId != round || state != SpleefState.COUNTDOWN) return@withLock false
                state = SpleefState.RUNNING
                roundStartedAt = System.currentTimeMillis()
                true
            }
            if (!started) return

            val players = onlineRoster()
            SpleefMessenger.broadcastGo(players, roundVariant)
            if (roundVariant == SpleefVariant.BRITTLE_ICE) {
                players.forEach { BrittleIceFloor.watch(it, round) }
            }
            checkRoundEnd()
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            plugin.componentLogger.error("Spleef round $round failed, aborting it.", e)
            stopRound("Es ist ein Fehler aufgetreten, Details stehen in der Konsole.", round)
        }
    }

    context(context: GameContext)
    private suspend fun preparePlayers(round: Int, assignments: List<SpawnAssignment>, roundVariant: SpleefVariant) {
        val jobs = assignments
            .filter { it.player.isOnline }
            .map { assignment ->
                plugin.launch(plugin.entityDispatcher(assignment.player)) {
                    try {
                        preparePlayer(round, assignment, roundVariant)
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        plugin.componentLogger.error("Failed to prepare ${assignment.player.name} for the spleef round.", e)
                    }
                }
            }

        if (withTimeoutOrNull(PREPARE_TIMEOUT) { jobs.joinAll() } == null) {
            plugin.componentLogger.warn("Not every player was ready for spleef round $round within $PREPARE_TIMEOUT.")
        }
    }

    context(context: GameContext)
    private suspend fun preparePlayer(round: Int, assignment: SpawnAssignment, roundVariant: SpleefVariant) {
        val player = assignment.player
        val uuid = player.uniqueId
        if (!player.isOnline || !isPreparing(round, uuid)) return

        rememberGameMode(player)
        player.gameMode = GameMode.SURVIVAL
        SpleefKit.equip(player, assignment.team, roundVariant)
        player.health = player.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0
        player.foodLevel = 20
        player.saturation = 20f
        player.fireTicks = 0
        player.fallDistance = 0f

        val arrived = player.teleportAsync(assignment.spawn).await()
        if (arrived && markPrepared(round, uuid)) return

        if (!arrived) {
            plugin.componentLogger.warn("${player.name} could not be teleported into the spleef arena.")
        }
        if (!player.isOnline) return

        resetPlayer(player)
        if (isSpleefEventPlayer(uuid)) {
            player.teleportAsync(SpleefConfig.getConfig().spectatorSpawn.toLocation()).await()
        } else {
            GameService.teleportToServerLobby(player)
        }
    }

    private fun isPreparing(round: Int, uuid: UUID): Boolean = lock.withLock {
        roundId == round && state == SpleefState.PREPARING && uuid in alive
    }

    private fun markPrepared(round: Int, uuid: UUID): Boolean = lock.withLock {
        if (roundId != round || state != SpleefState.PREPARING || uuid !in alive) return@withLock false
        prepared += uuid
        true
    }

    private fun beginCountdown(round: Int): CountdownStart? = lock.withLock {
        if (roundId != round || state != SpleefState.PREPARING) return@withLock null

        val dropped = alive.filter { it !in prepared }
        alive.removeAll(dropped.toSet())
        roster.removeAll(dropped.toSet())
        dropped.forEach(teams::remove)
        prepared.clear()
        startingPlayerCount = alive.size
        state = SpleefState.COUNTDOWN
        CountdownStart(dropped, roster.toSet(), roster.mapNotNull { teams[it] }.toSet().size)
    }

    context(context: GameContext)
    private fun releaseUnprepared(dropped: List<UUID>) {
        if (dropped.isEmpty()) return

        plugin.componentLogger.warn(
            "${dropped.joinToString(", ", transform = ::nameOf)} could not be moved into the spleef arena in time and sit this round out."
        )

        val waitingArea = SpleefConfig.getConfig().spectatorSpawn.toLocation()
        dropped.filter { GameService.isParticipant(it) }.forEach { uuid ->
            GameService.setParticipantRole(uuid, ParticipantRole.RESERVE)

            val player = Bukkit.getPlayer(uuid) ?: return@forEach
            plugin.launch(plugin.entityDispatcher(player)) {
                resetPlayer(player)
                player.teleportAsync(waitingArea).await()
                SpleefMessenger.sendSittingOut(player)
            }
        }
    }

    context(context: GameContext)
    fun eliminate(player: Player) {
        val uuid = player.uniqueId
        val name = nameOf(uuid)
        val now = System.currentTimeMillis()

        val standing = lock.withLock {
            if (state != SpleefState.RUNNING || !alive.remove(uuid)) return
            RoundStanding(uuid, name, alive.size + 1, now - roundStartedAt, teams[uuid]).also { eliminations += it }
        }

        val killCreditMillis = SpleefConfig.getConfig().spleef.killCreditSeconds * 1000L
        val killer = lastAttacks.remove(uuid)
            ?.takeIf { it.attacker != uuid && now - it.timestamp <= killCreditMillis }
            ?.attacker
        val killerTeam = killer?.let(::teamOf)

        GameService.setParticipantRole(uuid, ParticipantRole.RESERVE)

        plugin.launch(plugin.entityDispatcher(player)) {
            SpleefMessenger.playEliminationEffects(player)
            turnIntoSpectator(player)
        }

        SpleefMessenger.broadcastElimination(eventAudience(), standing, killer?.let(::nameOf), killerTeam)
        checkRoundEnd()
    }

    context(context: GameContext)
    private suspend fun turnIntoSpectator(player: Player) {
        player.fireTicks = 0
        player.inventory.clear()
        rememberGameMode(player)
        player.gameMode = GameMode.SPECTATOR

        if (!player.isDead) {
            player.teleportAsync(SpleefConfig.getConfig().spectatorSpawn.toLocation()).await()
        }
    }

    context(context: GameContext)
    fun onParticipantRemoved(uuid: UUID, player: Player?, reason: PlayerRemoveReason) {
        if (reason == PlayerRemoveReason.STOPPED) return

        val now = System.currentTimeMillis()
        val name = nameOf(uuid)

        val wasAlive = lock.withLock {
            prepared.remove(uuid)
            if (!alive.remove(uuid)) return@withLock false

            if (state == SpleefState.RUNNING) {
                eliminations += RoundStanding(uuid, name, alive.size + 1, now - roundStartedAt, teams[uuid])
            } else {
                roster.remove(uuid)
            }
            true
        }
        lastAttacks.remove(uuid)

        if (wasAlive) {
            SpleefMessenger.broadcastLeft(eventAudience(), name)
        }

        if (player != null && reason != PlayerRemoveReason.DISCONNECT) {
            plugin.launch(plugin.entityDispatcher(player)) {
                resetPlayer(player)
                GameService.teleportToServerLobby(player)
            }
        }

        if (wasAlive) {
            checkRoundEnd()
        }
    }

    context(context: GameContext)
    fun exclude(player: Player): ExcludeResult {
        val uuid = player.uniqueId

        val (wasInRound, leftRunningRound) = lock.withLock {
            if (state == SpleefState.PREPARING) return ExcludeResult.ROUND_PREPARING
            if (!excluded.add(uuid)) return ExcludeResult.ALREADY_EXCLUDED

            val inRound = uuid in roster
            val removedAlive = alive.remove(uuid)
            if (state == SpleefState.COUNTDOWN) roster.remove(uuid)
            if (state != SpleefState.FINISHED) teams.remove(uuid)
            inRound to (removedAlive && state == SpleefState.RUNNING)
        }
        names[uuid] = player.name
        lastAttacks.remove(uuid)

        GameService.setParticipantRole(uuid, ParticipantRole.SPECTATOR)

        val waitingArea = SpleefConfig.getConfig().spectatorSpawn.toLocation()
        plugin.launch(plugin.entityDispatcher(player)) {
            SpleefKit.removeKitItems(player)
            player.fireTicks = 0
            restoreGameMode(player)
            if (wasInRound) player.teleportAsync(waitingArea).await()
        }

        if (leftRunningRound) {
            SpleefMessenger.broadcastLeft(eventAudience(), nameOf(uuid))
            checkRoundEnd()
        }

        return ExcludeResult.EXCLUDED
    }

    suspend fun include(player: Player): IncludeResult {
        val uuid = player.uniqueId
        val wasExcluded = lock.withLock { excluded.remove(uuid) }

        val included = when {
            GameService.isParticipant(uuid) -> {
                if (!wasExcluded) return IncludeResult.ALREADY_PLAYING
                true
            }

            GameService.isSpectator(uuid) -> {
                GameService.setParticipantRole(uuid, ParticipantRole.RESERVE) == MoveParticipantResult.MOVED
            }

            else -> GameService.joinRunningEvent(player).joined
        }

        if (included) return IncludeResult.INCLUDED

        if (wasExcluded) lock.withLock { excluded.add(uuid) }
        return IncludeResult.FAILED
    }

    context(context: GameContext)
    private fun checkRoundEnd() {
        val now = System.currentTimeMillis()

        val roundEnd = lock.withLock {
            if (state != SpleefState.RUNNING) return

            val finished = when (mode) {
                SpleefMode.SOLO -> alive.isEmpty() || (alive.size == 1 && startingPlayerCount > 1)
                SpleefMode.TEAMS -> alive.mapNotNull { teams[it] }.toSet().size <= 1
            }
            if (!finished) return

            val roundSurvivors = alive.toList()
            roundSurvivors.forEach { uuid ->
                eliminations += RoundStanding(uuid, names[uuid] ?: uuid.toString(), 1, now - roundStartedAt, teams[uuid])
            }
            alive.clear()
            state = SpleefState.FINISHED

            val standings = eliminations.sortedBy { it.placement }
            val winner = if (mode == SpleefMode.SOLO) roundSurvivors.singleOrNull() else null
            val winningTeam = if (mode == SpleefMode.TEAMS) roundSurvivors.firstNotNullOfOrNull { teams[it] } else null
            val winners = when (mode) {
                SpleefMode.SOLO -> setOfNotNull(winner)
                SpleefMode.TEAMS -> standings.filter { winningTeam != null && it.team == winningTeam }.map { it.uuid }.toSet()
            }

            val variantTotals = totals.getOrPut(variant) { HashMap() }
            standings.forEach { standing ->
                val previous = variantTotals[standing.uuid]
                variantTotals[standing.uuid] = OverallStanding(
                    uuid = standing.uuid,
                    name = standing.name,
                    totalSurvivalMillis = (previous?.totalSurvivalMillis ?: 0L) + standing.survivalMillis,
                    roundsPlayed = (previous?.roundsPlayed ?: 0) + 1,
                    wins = (previous?.wins ?: 0) + if (standing.uuid in winners) 1 else 0
                )
            }

            val roundResult = RoundResult(roundNumber, variant, mode, winner, winningTeam, winners, standings)
            lastRound = roundResult
            RoundEnd(roundId, roundResult, roster.toList(), roundSurvivors)
        }

        SpleefMessenger.broadcastRoundResult(eventAudience(), roundEnd.result)
        celebrateWinners(roundEnd.survivors, roundEnd.result.winners)
        returnToWaitingAreaAfterRound(roundEnd.round, roundEnd.members)
    }

    private fun celebrateWinners(survivors: List<UUID>, winners: Set<UUID>) {
        survivors.forEach { GameService.setParticipantRole(it, ParticipantRole.RESERVE) }

        winners.mapNotNull(Bukkit::getPlayer).forEach { player ->
            plugin.launch(plugin.entityDispatcher(player)) {
                SpleefMessenger.playWinnerFanfare(player)
            }
        }
    }

    context(context: GameContext)
    private fun returnToWaitingAreaAfterRound(round: Int, members: List<UUID>) {
        val returnDelay = SpleefConfig.getConfig().gameplay.roundEndReturnDelaySeconds.seconds

        plugin.launch(plugin.globalRegionDispatcher) {
            delay(returnDelay)
            if (!isBetweenRounds(round)) return@launch

            val waitingArea = SpleefConfig.getConfig().spectatorSpawn.toLocation()
            members
                .filter { GameService.isParticipant(it) }
                .mapNotNull(Bukkit::getPlayer)
                .forEach { player ->
                    plugin.launch(plugin.entityDispatcher(player)) {
                        if (!isBetweenRounds(round) || !player.isOnline) return@launch

                        resetPlayer(player)
                        player.teleportAsync(waitingArea).await()
                    }
                }

            if (isBetweenRounds(round)) restoreArenaSafely()
        }
    }

    private fun isBetweenRounds(round: Int): Boolean = lock.withLock {
        roundId == round && state == SpleefState.FINISHED
    }

    context(context: GameContext)
    fun stopRound(reason: String? = null, round: Int? = null): Boolean {
        val (previousJob, members) = lock.withLock {
            if (state != SpleefState.PREPARING && state != SpleefState.COUNTDOWN && state != SpleefState.RUNNING) {
                return false
            }
            if (round != null && roundId != round) return false

            val job = roundJob
            val roundMembers = roster.toList()
            roundJob = null
            state = SpleefState.IDLE
            roundNumber--
            roster.clear()
            alive.clear()
            prepared.clear()
            eliminations.clear()
            teams.clear()
            job to roundMembers
        }
        previousJob?.cancel()
        lastAttacks.clear()

        val waitingArea = SpleefConfig.getConfig().spectatorSpawn.toLocation()
        members.filter { GameService.isParticipant(it) }.forEach { uuid ->
            GameService.setParticipantRole(uuid, ParticipantRole.RESERVE)

            val player = Bukkit.getPlayer(uuid) ?: return@forEach
            plugin.launch(plugin.entityDispatcher(player)) {
                resetPlayer(player)
                player.teleportAsync(waitingArea).await()
            }
        }

        SpleefMessenger.broadcastRoundAborted(eventAudience(), reason)
        plugin.launch(plugin.globalRegionDispatcher) { restoreArenaSafely() }
        return true
    }

    fun applyPendingRestore(player: Player) {
        restoreGameMode(player)
        SpleefKit.removeKitItems(player)
    }

    fun nameOf(uuid: UUID): String {
        return names[uuid] ?: Bukkit.getOfflinePlayer(uuid).name ?: uuid.toString()
    }

    private fun resetPlayer(player: Player) {
        SpleefKit.removeKitItems(player)
        player.fireTicks = 0
        restoreGameMode(player)
    }

    private fun rememberGameMode(player: Player) {
        val original = previousGameModes[player.uniqueId] ?: storedGameMode(player) ?: player.gameMode
        previousGameModes.putIfAbsent(player.uniqueId, original)
        player.persistentDataContainer.set(previousGameModeKey, PersistentDataType.STRING, original.name)
    }

    private fun restoreGameMode(player: Player) {
        val stored = storedGameMode(player)
        player.persistentDataContainer.remove(previousGameModeKey)

        val previous = previousGameModes.remove(player.uniqueId) ?: stored ?: return
        player.gameMode = previous
    }

    private fun storedGameMode(player: Player): GameMode? {
        val name = player.persistentDataContainer.get(previousGameModeKey, PersistentDataType.STRING) ?: return null
        return runCatching { GameMode.valueOf(name) }.getOrNull()
    }

    private fun eventAudience(): List<Player> = currentSpleefContext()?.onlineEventPlayers ?: emptyList()

    private fun onlineRoster(): List<Player> = lock.withLock { roster.toList() }.mapNotNull(Bukkit::getPlayer)
}
