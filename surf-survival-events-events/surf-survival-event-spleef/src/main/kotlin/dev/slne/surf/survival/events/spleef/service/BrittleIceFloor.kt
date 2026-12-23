package dev.slne.surf.survival.events.spleef.service

import com.github.shynixn.mccoroutine.folia.entityDispatcher
import com.github.shynixn.mccoroutine.folia.launch
import com.github.shynixn.mccoroutine.folia.regionDispatcher
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.plugin
import kotlinx.coroutines.delay
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.data.Ageable
import org.bukkit.entity.Player
import kotlin.math.floor
import kotlin.time.Duration.Companion.milliseconds

object BrittleIceFloor {

    private val CHECK_INTERVAL = 50.milliseconds
    private const val CRACK_STAGES = 3
    private const val FEET_TOLERANCE = 0.05
    private const val EDGE_EPSILON = 1.0E-3

    fun watch(player: Player, round: Int) {
        val uuid = player.uniqueId

        plugin.launch(plugin.entityDispatcher(player)) {
            while (player.isOnline && SpleefService.isAliveInRound(uuid, round)) {
                crumbleBlocksBelow(player)
                delay(CHECK_INTERVAL)
            }
        }
    }

    private fun crumbleBlocksBelow(player: Player) {
        val world = player.world
        if (!SpleefArena.isArenaWorld(world)) return

        val box = player.boundingBox
        val y = floor(box.minY - FEET_TOLERANCE).toInt()
        val generation = SpleefArena.generation()

        for (x in floor(box.minX).toInt()..floor(box.maxX - EDGE_EPSILON).toInt()) {
            for (z in floor(box.minZ).toInt()..floor(box.maxZ - EDGE_EPSILON).toInt()) {
                val block = world.getBlockAt(x, y, z)
                if (!SpleefArena.isDecayable(block) || !SpleefArena.track(block)) continue

                crumble(world, x, y, z, block.type, generation)
            }
        }
    }

    private fun crumble(world: World, x: Int, y: Int, z: Int, material: Material, generation: Long) {
        val stepDelay = (SpleefConfig.getConfig().brittleIce.decayDelayMillis / (CRACK_STAGES + 1)).milliseconds

        plugin.launch(plugin.regionDispatcher(world, x shr 4, z shr 4)) {
            for (age in 1..CRACK_STAGES) {
                delay(stepDelay)

                val block = world.getBlockAt(x, y, z)
                if (!isUnchanged(block, material, generation)) return@launch

                val data = block.blockData as? Ageable ?: continue
                if (age > data.maximumAge) continue

                data.age = age
                block.setBlockData(data, false)
            }

            delay(stepDelay)

            val block = world.getBlockAt(x, y, z)
            if (!isUnchanged(block, material, generation)) return@launch

            block.setType(Material.AIR, false)
        }
    }

    private fun isUnchanged(block: Block, material: Material, generation: Long): Boolean {
        return SpleefArena.generation() == generation && block.type == material
    }
}
