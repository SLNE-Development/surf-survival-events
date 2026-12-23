package dev.slne.surf.survival.events.spleef.service

import dev.slne.surf.survival.events.base.game.GameContext
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import java.util.UUID

internal fun currentSpleefContext(): GameContext? =
    GameService.snapshot()?.takeIf { it.key == SpleefGame.KEY }

internal fun isSpleefEventPlayer(uuid: UUID): Boolean =
    GameService.isActiveGame(SpleefGame.KEY) && (GameService.isParticipant(uuid) || GameService.isSpectator(uuid))
