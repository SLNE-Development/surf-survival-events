package dev.slne.surf.survival.events.spleef.service

import com.github.shynixn.mccoroutine.folia.regionDispatcher
import dev.slne.surf.survival.events.base.game.GameContext
import dev.slne.surf.survival.events.spleef.config.SpleefConfig
import dev.slne.surf.survival.events.spleef.plugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.util.BoundingBox
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object SpleefSpawnPicker {

    private const val HEADROOM_BLOCKS = 2

    class SpawnPlan(val spawns: Map<UUID, Location>, val crowded: Boolean)

    private class Candidate(val location: Location, val strip: Int)

    context(context: GameContext)
    suspend fun pick(
        variant: SpleefVariant,
        players: List<UUID>,
        teamAssignment: Map<UUID, SpleefTeam>,
        teamCount: Int
    ): SpawnPlan? {
        val arena = SpleefConfig.getConfig().arenaOf(variant)
        val world = context.eventWorld

        val scanned = FloorScan.of(world, arena.area, arena.spawnEdgeMargin, floorMaterials(variant))?.run().orEmpty()

        val (inside, outside) = arena.spawns.partition { SpleefArena.contains(variant, it.x, it.z) }
        if (outside.isNotEmpty()) {
            plugin.componentLogger.warn(
                "${outside.size} manual ${variant.displayName} spawn(s) lie outside the arena and are skipped."
            )
        }

        val manual = inside.map { it.toLocation() }
        val locations = (scanned + manual).filter { !arena.deathHeightEnabled || it.y >= arena.deathHeight }
        if (locations.isEmpty()) return null

        return withContext(Dispatchers.Default) {
            val candidates = locations.map { Candidate(it, stripOf(it, arena.area, teamCount)) }
            distribute(candidates, players, teamAssignment, arena.minSpawnDistance)
        }
    }

    fun spawnsOutsideArena(variant: SpleefVariant): Int {
        return SpleefConfig.getConfig().arenaOf(variant).spawns.count { !SpleefArena.contains(variant, it.x, it.z) }
    }

    private fun floorMaterials(variant: SpleefVariant): Set<Material> = when (variant) {
        SpleefVariant.SPLEEF -> SpleefArena.breakableMaterials()
        SpleefVariant.BRITTLE_ICE -> SpleefArena.decayMaterials()
    }

    private fun distribute(
        candidates: List<Candidate>,
        players: List<UUID>,
        teamAssignment: Map<UUID, SpleefTeam>,
        minDistance: Double
    ): SpawnPlan {
        val minDistanceSquared = minDistance.coerceAtLeast(0.0).let { it * it }
        val shuffled = candidates.shuffled()
        val remaining = shuffled.toMutableList()
        val chosen = ArrayList<Location>()
        val spawns = HashMap<UUID, Location>()
        var crowded = false

        players.forEach { uuid ->
            val strip = teamAssignment[uuid]?.ordinal
            val pool = remaining
                .filter { strip == null || it.strip == strip }
                .ifEmpty { remaining }
                .ifEmpty { shuffled }

            val spot = pool.firstOrNull { isFarEnough(it.location, chosen, minDistanceSquared) }
                ?: pool.maxBy { nearestDistanceSquared(it.location, chosen) }.also { crowded = true }

            remaining.remove(spot)
            chosen += spot.location
            spawns[uuid] = spot.location.clone()
        }

        return SpawnPlan(spawns, crowded)
    }

    private fun isFarEnough(location: Location, chosen: List<Location>, minDistanceSquared: Double): Boolean {
        return chosen.all { horizontalDistanceSquared(it, location) >= minDistanceSquared }
    }

    private fun nearestDistanceSquared(location: Location, chosen: List<Location>): Double {
        return chosen.minOfOrNull { horizontalDistanceSquared(it, location) } ?: Double.MAX_VALUE
    }

    private fun horizontalDistanceSquared(first: Location, second: Location): Double {
        val dx = first.x - second.x
        val dz = first.z - second.z
        return dx * dx + dz * dz
    }

    private fun stripOf(location: Location, area: BoundingBox, teamCount: Int): Int {
        val alongX = area.widthX >= area.widthZ
        val start = if (alongX) area.minX else area.minZ
        val length = (if (alongX) area.widthX else area.widthZ) + 1.0
        val position = if (alongX) location.x else location.z
        return floor((position - start) / length * teamCount).toInt().coerceIn(0, teamCount - 1)
    }

    private class FloorScan(
        private val world: World,
        private val xs: IntRange,
        private val zs: IntRange,
        private val ys: IntRange,
        private val materials: Set<Material>,
        private val centerX: Double,
        private val centerZ: Double
    ) {
        suspend fun run(): List<Location> = coroutineScope {
            val chunks = ((xs.first shr 4)..(xs.last shr 4)).flatMap { chunkX ->
                ((zs.first shr 4)..(zs.last shr 4)).map { chunkZ -> chunkX to chunkZ }
            }

            chunks.map { (chunkX, chunkZ) ->
                async(plugin.regionDispatcher(world, chunkX, chunkZ)) {
                    world.getChunkAtAsync(chunkX, chunkZ).await()
                    scanChunk(chunkX, chunkZ)
                }
            }.awaitAll().flatten()
        }

        private fun scanChunk(chunkX: Int, chunkZ: Int): List<Location> {
            val result = ArrayList<Location>()

            for (x in max(xs.first, chunkX shl 4)..min(xs.last, (chunkX shl 4) + 15)) {
                for (z in max(zs.first, chunkZ shl 4)..min(zs.last, (chunkZ shl 4) + 15)) {
                    val y = floorHeight(x, z) ?: continue
                    val spawnX = x + 0.5
                    val spawnZ = z + 0.5
                    result += Location(world, spawnX, y + 1.0, spawnZ, yawTowardsCenter(spawnX, spawnZ), 0f)
                }
            }

            return result
        }

        private fun floorHeight(x: Int, z: Int): Int? {
            val top = min(ys.last, world.getHighestBlockYAt(x, z))

            for (y in top downTo ys.first) {
                val block = world.getBlockAt(x, y, z)
                if (block.type in materials && hasHeadroom(block)) return y
            }

            return null
        }

        private fun hasHeadroom(block: Block): Boolean {
            return (1..HEADROOM_BLOCKS).all { block.getRelative(BlockFace.UP, it).isPassable }
        }

        private fun yawTowardsCenter(x: Double, z: Double): Float {
            return Math.toDegrees(atan2(x - centerX, centerZ - z)).toFloat()
        }

        companion object {
            fun of(world: World, area: BoundingBox, margin: Int, materials: Set<Material>): FloorScan? {
                if (materials.isEmpty()) return null

                val minX = floor(area.minX).toInt()
                val maxX = floor(area.maxX).toInt()
                val minZ = floor(area.minZ).toInt()
                val maxZ = floor(area.maxZ).toInt()
                val minY = max(world.minHeight, floor(area.minY).toInt())
                val maxY = min(world.maxHeight - 1, floor(area.maxY).toInt())
                if (minY > maxY) return null

                return FloorScan(
                    world = world,
                    xs = shrink(minX, maxX, margin.coerceAtLeast(0)),
                    zs = shrink(minZ, maxZ, margin.coerceAtLeast(0)),
                    ys = minY..maxY,
                    materials = materials,
                    centerX = (minX + maxX + 1) / 2.0,
                    centerZ = (minZ + maxZ + 1) / 2.0
                )
            }

            private fun shrink(min: Int, max: Int, margin: Int): IntRange {
                return (min + margin..max - margin).takeUnless { it.isEmpty() } ?: (min..max)
            }
        }
    }
}
