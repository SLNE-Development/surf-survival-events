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

    fun equip(player: Player) {
        player.inventory.clear()
        player.inventory.setItem(0, createShovel())
        player.inventory.heldItemSlot = 0
    }

    fun isShovel(item: ItemStack?): Boolean {
        return item?.persistentDataContainer?.has(shovelKey) == true
    }

    fun removeShovels(player: Player) {
        val inventory = player.inventory
        inventory.contents.forEachIndexed { slot, item ->
            if (isShovel(item)) inventory.setItem(slot, null)
        }
    }
}
