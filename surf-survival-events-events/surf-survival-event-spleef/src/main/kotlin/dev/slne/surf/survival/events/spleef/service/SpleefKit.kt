package dev.slne.surf.survival.events.spleef.service

import dev.slne.surf.api.paper.builder.buildItem
import dev.slne.surf.api.paper.builder.displayName
import dev.slne.surf.api.paper.builder.meta
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.plugin
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.LeatherArmorMeta
import org.bukkit.persistence.PersistentDataType

object SpleefKit {

    private val shovelKey = NamespacedKey(plugin, "spleef_shovel")
    private val snowballKey = NamespacedKey(plugin, "spleef_snowball")
    private val teamArmorKey = NamespacedKey(plugin, "spleef_team_armor")

    private fun createShovel(): ItemStack = buildItem(Material.NETHERITE_SHOVEL) {
        displayName { primary("Spleef-Schaufel") }
        meta { isUnbreakable = true }

        val efficiency = SpleefConfig.getConfig().spleef.shovelEfficiencyLevel
        if (efficiency > 0) {
            addUnsafeEnchantment(Enchantment.EFFICIENCY, efficiency)
        }

        editPersistentDataContainer {
            it.set(shovelKey, PersistentDataType.BOOLEAN, true)
        }
    }

    private fun createSnowballs(amount: Int): ItemStack = buildItem(Material.SNOWBALL) {
        editPersistentDataContainer {
            it.set(snowballKey, PersistentDataType.BOOLEAN, true)
        }
    }.asQuantity(amount)

    private fun createTeamArmor(material: Material, team: SpleefTeam): ItemStack = ItemStack(material).apply {
        editMeta(LeatherArmorMeta::class.java) { meta ->
            meta.displayName(
                Component.text("Team ${team.displayName}", team.textColor)
                    .decoration(TextDecoration.ITALIC, false)
            )
            meta.setColor(team.armorColor)
            meta.isUnbreakable = true
            meta.persistentDataContainer.set(teamArmorKey, PersistentDataType.BOOLEAN, true)
        }
    }

    fun equip(player: Player, team: SpleefTeam?, variant: SpleefVariant) {
        val inventory = player.inventory
        inventory.clear()
        inventory.heldItemSlot = 0

        if (variant == SpleefVariant.SPLEEF) {
            inventory.setItem(0, createShovel())
        }

        if (team != null) {
            inventory.setHelmet(createTeamArmor(Material.LEATHER_HELMET, team))
            inventory.setChestplate(createTeamArmor(Material.LEATHER_CHESTPLATE, team))
        }
    }

    fun grantSnowballs(player: Player) {
        val spleef = SpleefConfig.getConfig().spleef
        val held = player.inventory.contents
            .filterNotNull()
            .filter { it.persistentDataContainer.has(snowballKey) }
            .sumOf { it.amount }

        val amount = minOf(spleef.snowballsPerBlock, spleef.maxSnowballs - held)
        if (amount <= 0) return

        player.inventory.addItem(createSnowballs(amount))
    }

    fun removeKitItems(player: Player) {
        val inventory = player.inventory
        inventory.contents.forEachIndexed { slot, item ->
            val container = item?.persistentDataContainer ?: return@forEachIndexed
            if (container.has(shovelKey) || container.has(snowballKey) || container.has(teamArmorKey)) {
                inventory.setItem(slot, null)
            }
        }
    }
}
