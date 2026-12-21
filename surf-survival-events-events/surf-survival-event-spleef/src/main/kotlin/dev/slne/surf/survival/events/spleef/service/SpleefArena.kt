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
import org.bukkit.util.BoundingBox
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object SpleefArena {

    private val worldKey by lazy { GameWorldService.worldKeyFor(SpleefGame.KEY) }

    private val brokenBlocks = ConcurrentHashMap<TrackedBlock, BlockData>()
    private val generation = AtomicLong()

    private val breakableCache = MaterialCache()
    private val decayCache = MaterialCache()

    fun area(variant: SpleefVariant): BoundingBox = SpleefConfig.getConfig().arenaOf(variant).area

    fun isConfigured(variant: SpleefVariant): Boolean = area(variant).volume > 0.0

    fun isArenaWorld(world: World): Boolean = world.key == worldKey

    fun worldName(): String = worldKey.asString()

    fun contains(variant: SpleefVariant, x: Double, z: Double): Boolean {
        val area = area(variant)
        return x >= area.minX && x < area.maxX + 1.0 &&
                z >= area.minZ && z < area.maxZ + 1.0
    }

    fun isInsideAnyArena(block: Block): Boolean {
        if (!isArenaWorld(block.world)) return false
        return SpleefVariant.entries.any {
            isConfigured(it) && contains(it, block.x.toDouble(), block.z.toDouble())
        }
    }

    fun isBreakable(block: Block): Boolean {
        return isArenaWorld(block.world) &&
                contains(SpleefVariant.SPLEEF, block.x.toDouble(), block.z.toDouble()) &&
                block.type in breakableMaterials()
    }

    fun isDecayable(block: Block): Boolean {
        return isArenaWorld(block.world) &&
                contains(SpleefVariant.BRITTLE_ICE, block.x.toDouble(), block.z.toDouble()) &&
                block.type in decayMaterials()
    }

    fun breakableMaterials(): Set<Material> = breakableCache.resolve(SpleefConfig.getConfig().spleef.breakableBlocks)

    fun decayMaterials(): Set<Material> = decayCache.resolve(SpleefConfig.getConfig().brittleIce.decayBlocks)

    fun track(block: Block): Boolean {
        return brokenBlocks.putIfAbsent(TrackedBlock(block.world.uid, block.x, block.y, block.z), block.blockData) == null
    }

    fun generation(): Long = generation.get()

    suspend fun restore(): Int {
        generation.incrementAndGet()

        val pending = brokenBlocks.keys.mapNotNull { key -> brokenBlocks.remove(key)?.let { key to it } }
        if (pending.isEmpty()) return 0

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

        return pending.size
    }

    private class MaterialCache {
        @Volatile
        private var cached: Pair<List<String>, Set<Material>> = emptyList<String>() to emptySet()

        fun resolve(names: List<String>): Set<Material> {
            val current = cached
            if (current.first === names) return current.second

            val resolved = names.mapNotNull { Material.matchMaterial(it) }.filter { it.isBlock }.toSet()
            cached = names to resolved
            return resolved
        }
    }

    private data class TrackedBlock(val worldId: UUID, val x: Int, val y: Int, val z: Int)

    private data class ChunkKey(val worldId: UUID, val x: Int, val z: Int)
}
