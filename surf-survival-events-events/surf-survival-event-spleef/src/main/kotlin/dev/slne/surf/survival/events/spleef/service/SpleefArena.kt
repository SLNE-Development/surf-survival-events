package dev.slne.surf.survival.events.spleef.service

import com.github.shynixn.mccoroutine.folia.regionDispatcher
import dev.slne.surf.survival.events.base.game.GameWorldService
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.plugin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.data.BlockData
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object SpleefArena {

    private val worldKey by lazy { GameWorldService.worldKeyFor(SpleefGame.KEY) }

    private val brokenBlocks = ConcurrentHashMap<TrackedBlock, BlockData>()

    @Volatile
    private var breakableCache: Pair<List<String>, Set<Material>> = emptyList<String>() to emptySet()

    fun isConfigured(): Boolean = SpleefConfig.getConfig().arena.volume > 0.0

    fun isArenaWorld(world: World): Boolean = world.key == worldKey

    fun worldName(): String = worldKey.asString()

    fun contains(x: Double, z: Double): Boolean {
        val arena = SpleefConfig.getConfig().arena
        return x >= arena.minX && x < arena.maxX + 1.0 &&
                z >= arena.minZ && z < arena.maxZ + 1.0
    }

    fun isBreakable(block: Block): Boolean {
        return isArenaWorld(block.world) &&
                contains(block.x.toDouble(), block.z.toDouble()) &&
                block.type in breakableMaterials()
    }

    fun breakableMaterials(): Set<Material> {
        val names = SpleefConfig.getConfig().gameplay.breakableBlocks
        val cached = breakableCache
        if (cached.first === names) return cached.second

        val resolved = names.mapNotNull { Material.matchMaterial(it) }.filter { it.isBlock }.toSet()
        breakableCache = names to resolved
        return resolved
    }

    fun track(block: Block) {
        brokenBlocks.putIfAbsent(TrackedBlock(block.world.uid, block.x, block.y, block.z), block.blockData)
    }

    suspend fun restore() {
        val pending = brokenBlocks.keys.mapNotNull { key -> brokenBlocks.remove(key)?.let { key to it } }
        if (pending.isEmpty()) return

        coroutineScope {
            pending
                .groupBy { (block, _) -> ChunkKey(block.worldId, block.x shr 4, block.z shr 4) }
                .forEach { (chunk, blocks) ->
                    val world = Bukkit.getWorld(chunk.worldId) ?: return@forEach

                    launch(plugin.regionDispatcher(world, chunk.x, chunk.z)) {
                        blocks.forEach { (block, data) ->
                            world.getBlockAt(block.x, block.y, block.z).setBlockData(data, false)
                        }
                    }
                }
        }
    }

    private data class TrackedBlock(val worldId: UUID, val x: Int, val y: Int, val z: Int)

    private data class ChunkKey(val worldId: UUID, val x: Int, val z: Int)
}
