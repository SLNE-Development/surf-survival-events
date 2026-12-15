package dev.slne.surf.survival.events.spleef.service

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color

enum class SpleefTeam(val displayName: String, val textColor: NamedTextColor, val armorColor: Color) {
    RED("Rot", NamedTextColor.RED, Color.RED),
    BLUE("Blau", NamedTextColor.BLUE, Color.BLUE),
    GREEN("Grün", NamedTextColor.GREEN, Color.LIME),
    YELLOW("Gelb", NamedTextColor.YELLOW, Color.YELLOW)
}
