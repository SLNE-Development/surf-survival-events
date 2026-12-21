package dev.slne.surf.survival.events.spleef.config

import dev.slne.surf.api.core.config.SpongeYmlConfigClass
import dev.slne.surf.api.core.config.constraints.PositiveNumber
import dev.slne.surf.survival.events.base.util.GamePosition
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.service.SpleefVariant
import org.bukkit.util.BoundingBox
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import org.spongepowered.configurate.objectmapping.meta.Comment

@ConfigSerializable
data class SpleefConfig(
    @param:Comment("Wartebereich für Zuschauer, Ausgeschiedene und alle Spieler zwischen den Runden. Gilt für beide Modi und muss begehbar sein.")
    var spectatorSpawn: GamePosition = GamePosition(0.0, 0.0, 0.0),

    @param:Comment("Einstellungen, die für Spleef und Brittle Ice gleich sind.")
    var gameplay: GameplayConfig = GameplayConfig(),

    @param:Comment("Spleef: Die Spieler bauen den Boden mit einer Schaufel ab und werfen sich mit Schneebällen runter.")
    var spleef: SpleefVariantConfig = SpleefVariantConfig(),

    @param:Comment("Brittle Ice: Die Spieler spawnen ohne Items, der Boden zerbricht kurz nachdem jemand darauf getreten ist.")
    var brittleIce: BrittleIceVariantConfig = BrittleIceVariantConfig()
) {
    fun arenaOf(variant: SpleefVariant): ArenaConfig = when (variant) {
        SpleefVariant.SPLEEF -> spleef.arena
        SpleefVariant.BRITTLE_ICE -> brittleIce.arena
    }

    companion object : SpongeYmlConfigClass<SpleefConfig>(
        SpleefConfig::class.java,
        plugin.dataPath,
        "config.yml"
    ) {
        fun editArena(variant: SpleefVariant, transform: (ArenaConfig) -> ArenaConfig) = edit {
            when (variant) {
                SpleefVariant.SPLEEF -> spleef = spleef.copy(arena = transform(spleef.arena))
                SpleefVariant.BRITTLE_ICE -> brittleIce = brittleIce.copy(arena = transform(brittleIce.arena))
            }
        }
    }

    @ConfigSerializable
    data class GameplayConfig(
        @param:Comment("Countdown in Sekunden nach dem Rundenstart, bevor es losgeht.")
        @PositiveNumber
        var startCountdownSeconds: Int = 5,

        @param:Comment("Standard-Anzahl der Teams (2 bis 4), wenn bei /frostfall <modus> start teams keine Zahl angegeben wird. Die Spieler werden zufällig und gleichmäßig verteilt.")
        @PositiveNumber
        var teamCount: Int = 2,

        @param:Comment("Sekunden nach Rundenende, bis alle Spieler der Runde zurück in den Wartebereich kommen und ihren normalen Spielmodus zurückbekommen.")
        @PositiveNumber
        var roundEndReturnDelaySeconds: Int = 5
    )

    @ConfigSerializable
    data class ArenaConfig(
        @param:Comment("Arena-Bereich. Nur X/Z zählen, die Höhe reicht über die ganze Welt.")
        var area: BoundingBox = BoundingBox(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),

        @param:Comment("Optionale feste Spawnpunkte. Sie kommen zusammen mit zufälligen Punkten auf dem Arenaboden in einen Topf, aus dem die Spawns gezogen werden.")
        var spawns: List<GamePosition> = emptyList(),

        @param:Comment("Wenn aktiv, scheidet jeder Spieler aus, der unter deathHeight fällt (z. B. bei Wasser unter der Arena).")
        var deathHeightEnabled: Boolean = false,

        @param:Comment("Y-Koordinate, unter der ein Spieler ausscheidet, wenn deathHeightEnabled aktiv ist.")
        var deathHeight: Double = 0.0,

        @param:Comment("Mindestabstand in Blöcken (nur waagerecht) zwischen den Spawns zweier Spieler. Ist die Arena dafür zu klein, wird der größtmögliche Abstand genommen und eine Warnung geloggt.")
        var minSpawnDistance: Double = 5.0,

        @param:Comment("Abstand in Blöcken zum Arenarand, in dem keine zufälligen Spawns liegen. Feste Spawnpunkte gelten trotzdem.")
        var spawnEdgeMargin: Int = 2
    )

    @ConfigSerializable
    data class SpleefVariantConfig(
        var arena: ArenaConfig = ArenaConfig(),

        @param:Comment("Blöcke, die in der Arena abgebaut werden dürfen (Material-Namen, z. B. SNOW_BLOCK).")
        var breakableBlocks: List<String> = listOf("SNOW_BLOCK"),

        @param:Comment("Effizienz-Stufe der Netherite-Schaufel. 0 bedeutet keine Verzauberung.")
        var shovelEfficiencyLevel: Int = 5,

        @param:Comment("Sekunden, die ein Schneeball-Treffer zählt, um einen Tod dem Werfer zuzuschreiben.")
        @PositiveNumber
        var killCreditSeconds: Int = 10,

        @param:Comment("Schneebälle, die ein Spieler pro abgebautem Schneeblock bekommt.")
        @PositiveNumber
        var snowballsPerBlock: Int = 1,

        @param:Comment("Maximale Anzahl Schneebälle, die ein Spieler gleichzeitig im Inventar haben kann.")
        @PositiveNumber
        var maxSnowballs: Int = 16,

        @param:Comment("Stärke des Rückstoßes, wenn ein Spieler von einem Schneeball getroffen wird.")
        @PositiveNumber
        var snowballKnockbackStrength: Double = 0.5
    )

    @ConfigSerializable
    data class BrittleIceVariantConfig(
        var arena: ArenaConfig = ArenaConfig(),

        @param:Comment("Blöcke, die unter den Spielern zerbrechen (Material-Namen). Brüchiges Eis heißt FROSTED_ICE und bekommt vor dem Verschwinden sichtbare Risse.")
        var decayBlocks: List<String> = listOf("FROSTED_ICE"),

        @param:Comment("Millisekunden, bis ein Block verschwindet, nachdem ein Spieler darauf getreten ist.")
        @PositiveNumber
        var decayDelayMillis: Int = 500
    )
}
