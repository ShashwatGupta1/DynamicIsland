package com.shashwat.island.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A saved theme: appearance fields only (not enable flags or privacy choices). */
@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val name: String,
    val compactW: Int, val compactH: Int, val expandedW: Int, val expandedH: Int,
    val cornerRadius: Int, val animSpeed: Float, val animStyle: String,
    val bgColor: Int, val bgAlpha: Float, val glass: Boolean, val borderOn: Boolean, val glowOn: Boolean,
    val accent: Int, val accent2: Int, val iconSize: Int, val textSize: Int
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY name") fun all(): Flow<List<PresetEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(p: PresetEntity)
    @Query("DELETE FROM presets WHERE name = :name") suspend fun delete(name: String)
}

@Database(entities = [PresetEntity::class], version = 1, exportSchema = false)
abstract class PresetDb : RoomDatabase() {
    abstract fun dao(): PresetDao
    companion object {
        @Volatile private var inst: PresetDb? = null
        fun get(c: Context): PresetDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, PresetDb::class.java, "island.db").build().also { inst = it }
        }
    }
}

fun IslandSettings.toPreset(name: String) = PresetEntity(name, compactW, compactH, expandedW, expandedH, cornerRadius,
    animSpeed, animStyle, bgColor, bgAlpha, glass, borderOn, glowOn, accent, accent2, iconSize, textSize)

fun IslandSettings.withPreset(p: PresetEntity) = copy(
    compactW = p.compactW, compactH = p.compactH, expandedW = p.expandedW, expandedH = p.expandedH,
    cornerRadius = p.cornerRadius, animSpeed = p.animSpeed, animStyle = p.animStyle, bgColor = p.bgColor,
    bgAlpha = p.bgAlpha, glass = p.glass, borderOn = p.borderOn, glowOn = p.glowOn, accent = p.accent,
    accent2 = p.accent2, iconSize = p.iconSize, textSize = p.textSize
)

/** Built-in looks. */
val BUILT_IN_PRESETS: List<Pair<String, (IslandSettings) -> IslandSettings>> = listOf(
    "Classic Black" to { s -> s.copy(bgColor = 0xFF000000.toInt(), bgAlpha = 1f, glass = false, glowOn = false, borderOn = false, accent = 0xFF3D7BFF.toInt(), accent2 = 0xFF8A5CFF.toInt()) },
    "Electric" to { s -> s.copy(bgColor = 0xFF000000.toInt(), bgAlpha = 1f, glowOn = true, borderOn = true, accent = 0xFF00B4FF.toInt(), accent2 = 0xFF7A3DFF.toInt()) },
    "Glass" to { s -> s.copy(bgColor = 0xFF101018.toInt(), bgAlpha = 0.85f, glass = true, glowOn = false, borderOn = true) },
    "Large & Bouncy" to { s -> s.copy(compactW = 160, compactH = 40, animStyle = "spring", animSpeed = 0.8f, cornerRadius = 32) }
)
