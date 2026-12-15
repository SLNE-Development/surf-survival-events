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
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

object SpleefKit {

    private val shovelKey = NamespacedKey(plugin, "spleef_shovel")
    private val snowballKey = NamespacedKey(plugin, "spleef_snowball")

    private fun createShovel(): ItemStack = buildItem(Material.NETHERITE_SHOVEL) {
        displayName { primary("Spleef-Schaufel") }
        meta { isUnbreakable = true }

        val efficiency = SpleefConfig.getConfig().gameplay.shovelEfficiencyLevel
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

    fun equip(player: Player) {
        player.inventory.clear()
        player.inventory.setItem(0, createShovel())
        player.inventory.heldItemSlot = 0
    }

    fun grantSnowballs(player: Player) {
        val gameplay = SpleefConfig.getConfig().gameplay
        val held = player.inventory.contents
            .filterNotNull()
            .filter { it.persistentDataContainer.has(snowballKey) }
            .sumOf { it.amount }

        val amount = minOf(gameplay.snowballsPerBlock, gameplay.maxSnowballs - held)
        if (amount <= 0) return

        player.inventory.addItem(createSnowballs(amount))
    }

    fun removeKitItems(player: Player) {
        val inventory = player.inventory
        inventory.contents.forEachIndexed { slot, item ->
            val container = item?.persistentDataContainer ?: return@forEachIndexed
            if (container.has(shovelKey) || container.has(snowballKey)) {
                inventory.setItem(slot, null)
            }
        }
    }
}
