package dev.slne.surf.survival.events.spleef.service

import com.github.shynixn.mccoroutine.folia.launch
import com.github.shynixn.mccoroutine.folia.regionDispatcher
import dev.slne.surf.survival.events.base.game.GameWorldService
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.game.SpleefGame
import dev.slne.surf.survival.events.spleef.plugin
import dev.slne.surf.survival.events.spleef.utils.isFolia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.data.BlockData
import org.bukkit.util.BoundingBox
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

object SpleefArena {

    private const val STORE_FILE_NAME = "broken-blocks.txt"
    private val SAVE_DELAY = 2.seconds
    private val RESTORED_RETENTION = 15.minutes

    private val worldKey by lazy { GameWorldService.worldKeyFor(SpleefGame.KEY) }

    private val brokenBlocks = ConcurrentHashMap<TrackedBlock, BlockData>()
    private val recentlyRestored = ConcurrentHashMap<TrackedBlock, RestoredBlock>()
    private val generation = AtomicLong()
    private val saveScheduled = AtomicBoolean()
    private val storeLock = Any()

    private val breakableCache = MaterialCache("spleef.breakableBlocks")
    private val decayCache = MaterialCache("brittleIce.decayBlocks")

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

    fun breakableMaterials(): Set<Material> = breakableCache.resolve(SpleefConfig.getConfig().spleef.breakableBlocks).materials

    fun decayMaterials(): Set<Material> = decayCache.resolve(SpleefConfig.getConfig().brittleIce.decayBlocks).materials

    fun unknownMaterials(variant: SpleefVariant): List<String> = when (variant) {
        SpleefVariant.SPLEEF -> breakableCache.resolve(SpleefConfig.getConfig().spleef.breakableBlocks).unknown
        SpleefVariant.BRITTLE_ICE -> decayCache.resolve(SpleefConfig.getConfig().brittleIce.decayBlocks).unknown
    }

    fun track(block: Block): Boolean {
        val tracked = brokenBlocks.putIfAbsent(TrackedBlock(block.x, block.y, block.z), block.blockData) == null
        if (tracked) scheduleSave()
        return tracked
    }

    fun generation(): Long = generation.get()

    fun pendingCount(): Int = brokenBlocks.size

    suspend fun restore(): Int {
        generation.incrementAndGet()

        val world = Bukkit.getWorld(worldKey) ?: return 0
        val pending = brokenBlocks.entries.map { it.key to it.value }
        if (pending.isEmpty()) return 0

        val restored = AtomicInteger()
        withContext(NonCancellable) {
            supervisorScope {
                pending
                    .groupBy { (block, _) -> ChunkKey(block.x shr 4, block.z shr 4) }
                    .forEach { (chunk, blocks) ->
                        launch(plugin.regionDispatcher(world, chunk.x, chunk.z)) {
                            restored.addAndGet(restoreBlocks(world, blocks))
                        }
                    }
            }
        }

        scheduleSave()
        schedulePrune()
        return restored.get()
    }

    fun restoreOwnedRegionsNow(): Int {
        generation.incrementAndGet()
        if (isFolia) return 0

        val world = Bukkit.getWorld(worldKey) ?: return 0
        val owned = brokenBlocks.entries
            .map { it.key to it.value }
            .filter { (block, _) -> Bukkit.isOwnedByCurrentRegion(world, block.x shr 4, block.z shr 4) }

        return restoreBlocks(world, owned)
    }

    private fun restoreBlocks(world: World, blocks: List<Pair<TrackedBlock, BlockData>>): Int {
        var restored = 0
        try {
            blocks.forEach { (block, data) ->
                world.getBlockAt(block.x, block.y, block.z).setBlockData(data, false)
                if (brokenBlocks.remove(block, data)) {
                    recentlyRestored[block] = RestoredBlock(data, System.currentTimeMillis())
                    restored++
                }
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            plugin.componentLogger.error("Failed to restore spleef arena blocks, they stay pending for the next reset.", e)
        }
        return restored
    }

    fun load() {
        val file = storeFile()
        if (!Files.exists(file)) return

        val lines = try {
            Files.readAllLines(file)
        } catch (e: IOException) {
            plugin.componentLogger.error("Failed to read the broken spleef arena blocks from $file.", e)
            return
        }

        lines.forEach { line ->
            val parts = line.split(' ', limit = 4)
            if (parts.size != 4) return@forEach

            val x = parts[0].toIntOrNull() ?: return@forEach
            val y = parts[1].toIntOrNull() ?: return@forEach
            val z = parts[2].toIntOrNull() ?: return@forEach
            val data = runCatching { Bukkit.createBlockData(parts[3]) }.getOrNull() ?: return@forEach

            brokenBlocks.putIfAbsent(TrackedBlock(x, y, z), data)
        }

        if (brokenBlocks.isNotEmpty()) {
            plugin.componentLogger.info("${brokenBlocks.size} broken spleef arena blocks from the last run are restored at the next reset.")
        }
    }

    fun save() {
        synchronized(storeLock) {
            saveScheduled.set(false)

            val file = storeFile()
            val cutoff = System.currentTimeMillis() - RESTORED_RETENTION.inWholeMilliseconds
            recentlyRestored.entries.removeIf { it.value.restoredAt < cutoff }

            val broken = brokenBlocks.entries.map { it.key to it.value }
            val restored = recentlyRestored.entries
                .filter { !brokenBlocks.containsKey(it.key) }
                .map { it.key to it.value.data }
            val lines = (broken + restored).map { (block, data) -> "${block.x} ${block.y} ${block.z} ${data.asString}" }

            try {
                if (lines.isEmpty()) {
                    Files.deleteIfExists(file)
                    return
                }

                Files.createDirectories(file.parent)
                val temp = file.resolveSibling("$STORE_FILE_NAME.tmp")
                Files.write(temp, lines)
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: IOException) {
                plugin.componentLogger.error("Failed to save the broken spleef arena blocks to $file.", e)
            }
        }
    }

    private fun scheduleSave() {
        if (!saveScheduled.compareAndSet(false, true)) return

        runCatching {
            plugin.launch(Dispatchers.IO) {
                delay(SAVE_DELAY)
                save()
            }
        }.onFailure { saveScheduled.set(false) }
    }

    private fun schedulePrune() {
        runCatching {
            plugin.launch(Dispatchers.IO) {
                delay(RESTORED_RETENTION + SAVE_DELAY)
                save()
            }
        }.onFailure { plugin.componentLogger.warn("Could not schedule pruning of restored spleef arena blocks.", it) }
    }

    private fun storeFile(): Path = plugin.dataFolder.toPath().resolve(STORE_FILE_NAME)

    private class ResolvedMaterials(val materials: Set<Material>, val unknown: List<String>)

    private class MaterialCache(private val configPath: String) {
        @Volatile
        private var cached: Pair<List<String>, ResolvedMaterials> = emptyList<String>() to ResolvedMaterials(emptySet(), emptyList())

        fun resolve(names: List<String>): ResolvedMaterials {
            val current = cached
            if (current.first === names) return current.second

            val materials = names.associateWith { name -> Material.matchMaterial(name)?.takeIf { it.isBlock } }
            val unknown = materials.filterValues { it == null }.keys.toList()
            val resolved = ResolvedMaterials(materials.values.filterNotNull().toSet(), unknown)

            if (unknown.isNotEmpty()) {
                plugin.componentLogger.warn("Unknown block names in $configPath are ignored: ${unknown.joinToString(", ")}")
            }

            cached = names to resolved
            return resolved
        }
    }

    private class RestoredBlock(val data: BlockData, val restoredAt: Long)

    private data class TrackedBlock(val x: Int, val y: Int, val z: Int)

    private data class ChunkKey(val x: Int, val z: Int)
}
