package dev.slne.surf.survival.events.freebuild.certificate

import dev.slne.surf.core.api.playtime.SurfPlaytimeApi
import dev.slne.surf.core.api.playtime.session.PlaytimeFilter
import dev.slne.surf.survival.events.freebuild.plugin
import org.bukkit.Bukkit
import java.time.LocalDate
import java.util.*
import java.util.logging.Level

/**
 * Reads event participation from surf-core's playtime feature (formerly surf-player). All playtime access stays
 * in here.
 */
object CertificatePlaytime {
    private const val PLUGIN_NAME = "surf-core-paper"

    /**
     * Returns the playtime in seconds per player on [server] during [date], or `null` if surf-core is not
     * enabled or too old.
     */
    suspend fun playtimeOn(server: String, date: LocalDate): Map<UUID, Long>? {
        if (!Bukkit.getPluginManager().isPluginEnabled(PLUGIN_NAME)) {
            return null
        }

        return try {
            SurfPlaytimeApi.getPlaytimePerPlayer(
                PlaytimeFilter(
                    from = date.atStartOfDay(),
                    to = date.plusDays(1).atStartOfDay(),
                    servers = setOf(server)
                )
            )
        } catch (error: LinkageError) {
            plugin.logger.log(Level.WARNING, "surf-core 3.0.0 or newer is required for certificates", error)
            null
        }
    }
}
