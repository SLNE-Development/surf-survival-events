package dev.slne.surf.survival.events.spleef.command.util

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.survival.events.base.service.GameService
import dev.slne.surf.survival.events.base.util.GamePosition
import dev.slne.surf.survival.events.spleef.command.ROOT_COMMAND
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.service.SpleefArena
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import java.util.Locale

fun CommandSender.requireActiveSpleef(): Boolean {
    if (GameService.isActiveGame(SpleefGame.KEY)) return true

    sendText {
        appendErrorPrefix()
        error("Frostfall ist nicht aktiv. Starte das Event zuerst mit /survivalevents start spleef.")
    }
    return false
}

fun Player.requireSpleefWorld(): Boolean {
    if (SpleefArena.isArenaWorld(world)) return true

    sendText {
        appendErrorPrefix()
        error("Du musst dafür in der Spleef-Welt")
        appendSpace()
        variableValue(SpleefArena.worldName())
        appendSpace()
        error("stehen. Mit /$ROOT_COMMAND tp kommst du hin.")
    }
    return false
}

fun GamePosition.readable(): String = "%.1f, %.1f, %.1f".format(Locale.ROOT, x, y, z)

fun readableHeight(y: Double): String = "%.1f".format(Locale.ROOT, y)
