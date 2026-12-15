package dev.slne.surf.survival.events.spleef.config

import dev.slne.surf.api.core.config.SpongeYmlConfigClass
import dev.slne.surf.api.core.config.constraints.PositiveNumber
import dev.slne.surf.survival.events.base.util.GamePosition
import dev.slne.surf.survival.events.spleef.plugin
import org.bukkit.util.BoundingBox
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import org.spongepowered.configurate.objectmapping.meta.Comment

@ConfigSerializable
data class SpleefConfig(
    @param:Comment("Arena-Bereich. Nur X/Z zählen, die Höhe reicht über die ganze Welt. Nur hier darf abgebaut werden.")
    var arena: BoundingBox = BoundingBox(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),

    @param:Comment("Spawnpunkte zum Rundenstart. Die Spieler werden zufällig reihum verteilt.")
    var spawns: List<GamePosition> = emptyList(),

    @param:Comment("Wartebereich für Zuschauer, Ausgeschiedene und alle Spieler zwischen den Runden. Muss begehbar sein.")
    var spectatorSpawn: GamePosition = GamePosition(0.0, 0.0, 0.0),

    var gameplay: GameplayConfig = GameplayConfig()
) {
    companion object : SpongeYmlConfigClass<SpleefConfig>(
        SpleefConfig::class.java,
        plugin.dataPath,
        "config.yml"
    )

    @ConfigSerializable
    data class GameplayConfig(
        @param:Comment("Countdown in Sekunden nach /spleef start, bevor Abbauen und PvP freigeschaltet werden.")
        @PositiveNumber
        var startCountdownSeconds: Int = 5,

        @param:Comment("Blöcke, die in der Arena abgebaut werden dürfen (Material-Namen, z. B. SNOW_BLOCK).")
        var breakableBlocks: List<String> = listOf("SNOW_BLOCK"),

        @param:Comment("Effizienz-Stufe der Netherite-Schaufel. 0 bedeutet keine Verzauberung.")
        var shovelEfficiencyLevel: Int = 5,

        @param:Comment("Wenn aktiv, stirbt jeder Spieler, der unter deathHeight fällt (z. B. bei Wasser unter der Arena).")
        var deathHeightEnabled: Boolean = false,

        @param:Comment("Y-Koordinate, unter der ein Spieler stirbt, wenn deathHeightEnabled aktiv ist.")
        var deathHeight: Double = 0.0,

        @param:Comment("Sekunden, die ein Treffer zählt, um einen Tod dem Angreifer zuzuschreiben.")
        @PositiveNumber
        var killCreditSeconds: Int = 10,

        @param:Comment("Anzahl der Teams bei /spleef start teams (2 bis 4). Die Spieler werden zufällig und gleichmäßig verteilt.")
        @PositiveNumber
        var teamCount: Int = 2,

        @param:Comment("Schneebälle, die ein Spieler pro abgebautem Schneeblock bekommt.")
        @PositiveNumber
        var snowballsPerBlock: Int = 1,

        @param:Comment("Maximale Anzahl Schneebälle, die ein Spieler gleichzeitig im Inventar haben kann.")
        @PositiveNumber
        var maxSnowballs: Int = 16,

        @param:Comment("Stärke des Rückstoßes, wenn ein Spieler von einem Schneeball getroffen wird.")
        @PositiveNumber
        var snowballKnockbackStrength: Double = 0.5,

        @param:Comment("Sekunden nach Rundenende, bis alle Spieler der Runde zurück in den Wartebereich kommen und ihren normalen Spielmodus zurückbekommen.")
        @PositiveNumber
        var roundEndReturnDelaySeconds: Int = 5
    )
}
