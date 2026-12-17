package com.zimba.data

import android.content.Context
import android.util.Log
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object MacroEventType {
    const val TAP = "TAP"
    const val SWIPE = "SWIPE"
    const val DELAY = "DELAY"
}

@Entity(tableName = "macros")
data class Macro(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "trigger_key") val triggerKey: String,
    @ColumnInfo(name = "events_json") val eventsJson: String = "[]",
    val loop: Boolean = false,
    @ColumnInfo(name = "max_iterations") val maxIterations: Int = 1,
    @ColumnInfo(name = "trigger_x") val triggerX: Float = 0.72f,
    @ColumnInfo(name = "trigger_y") val triggerY: Float = 0.45f,
    @ColumnInfo(name = "button_size_dp") val buttonSizeDp: Int = 52,
    @ColumnInfo(name = "button_alpha") val buttonAlpha: Float = 0.55f,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true
)

@Entity(
    tableName = "macro_events",
    foreignKeys = [
        ForeignKey(
            entity = Macro::class,
            parentColumns = ["id"],
            childColumns = ["macro_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["macro_id"])]
)
data class MacroEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "macro_id") val macroId: Long,
    val order: Int,
    val type: String, // TAP, SWIPE, DELAY
    val x1: Float = 0.5f,
    val y1: Float = 0.5f,
    val x2: Float = 0.5f,
    val y2: Float = 0.5f,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 50L,
    @ColumnInfo(name = "delay_before_ms") val delayBeforeMs: Long = 0L
)

@Dao
interface MacroDao {
    @Query("SELECT * FROM macros ORDER BY id ASC")
    fun getAll(): Flow<List<Macro>>

    @Query("SELECT * FROM macros ORDER BY id ASC")
    suspend fun getAllSync(): List<Macro>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(macro: Macro): Long

    @Update
    suspend fun update(macro: Macro)

    @Delete
    suspend fun delete(macro: Macro)

    @Query("SELECT * FROM macro_events WHERE macro_id = :macroId ORDER BY `order` ASC")
    suspend fun getEventsForMacro(macroId: Long): List<MacroEvent>

    @Query("SELECT * FROM macro_events WHERE macro_id = :macroId ORDER BY `order` ASC")
    fun observeEventsForMacro(macroId: Long): Flow<List<MacroEvent>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<MacroEvent>)

    @Query("DELETE FROM macro_events WHERE macro_id = :macroId")
    suspend fun deleteEventsForMacro(macroId: Long)
}

@Database(entities = [Macro::class, MacroEvent::class], version = 1, exportSchema = false)
abstract class ZimbaMacroDatabase : RoomDatabase() {
    abstract fun macroDao(): MacroDao
}

/**
 * Room/SQLite repository managing saved gesture Macros and their ordered MacroEvents.
 */
object MacroRepository {

    private const val TAG = "Zimba"
    private var database: ZimbaMacroDatabase? = null
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "MacroRepository coroutine error", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private fun db(context: Context): ZimbaMacroDatabase {
        return database ?: synchronized(this) {
            database ?: Room.databaseBuilder(
                context.applicationContext,
                ZimbaMacroDatabase::class.java,
                "zimba_macros.db"
            ).fallbackToDestructiveMigration().build().also { database = it }
        }
    }

    fun initAndSeedIfEmpty(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val dao = db(appContext).macroDao()
                if (dao.getAllSync().isEmpty()) {
                    seedDefaults(dao)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "MacroRepository.initAndSeedIfEmpty failed", t)
            }
        }
    }

    fun getAll(context: Context): Flow<List<Macro>> {
        return try {
            db(context).macroDao().getAll().catch { t ->
                Log.e(TAG, "MacroRepository.getAll flow error", t)
                emit(emptyList())
            }
        } catch (t: Throwable) {
            Log.e(TAG, "MacroRepository.getAll setup error", t)
            flowOf(emptyList())
        }
    }

    suspend fun getAllSync(context: Context): List<Macro> = try {
        db(context).macroDao().getAllSync()
    } catch (t: Throwable) {
        Log.e(TAG, "MacroRepository.getAllSync failed", t)
        emptyList()
    }

    suspend fun getEventsForMacro(context: Context, macroId: Long): List<MacroEvent> = try {
        db(context).macroDao().getEventsForMacro(macroId)
    } catch (t: Throwable) {
        Log.e(TAG, "MacroRepository.getEventsForMacro failed", t)
        emptyList()
    }

    fun observeEventsForMacro(context: Context, macroId: Long): Flow<List<MacroEvent>> {
        return try {
            db(context).macroDao().observeEventsForMacro(macroId).catch { t ->
                Log.e(TAG, "MacroRepository.observeEventsForMacro flow error", t)
                emit(emptyList())
            }
        } catch (t: Throwable) {
            Log.e(TAG, "MacroRepository.observeEventsForMacro setup error", t)
            flowOf(emptyList())
        }
    }

    suspend fun saveMacroWithEvents(
        context: Context,
        macro: Macro,
        events: List<MacroEvent>
    ): Long {
        val dao = db(context).macroDao()
        val json = serializeEventsToJson(events)
        val macroId = dao.insert(macro.copy(eventsJson = json))
        dao.deleteEventsForMacro(macroId)
        val normalized = events.mapIndexed { idx, ev ->
            ev.copy(id = 0L, macroId = macroId, order = idx)
        }
        if (normalized.isNotEmpty()) {
            dao.insertEvents(normalized)
        }
        return macroId
    }

    suspend fun updateMacro(context: Context, macro: Macro) {
        db(context).macroDao().update(macro)
    }

    suspend fun delete(context: Context, macro: Macro) {
        db(context).macroDao().delete(macro)
    }

    fun serializeEventsToJson(events: List<MacroEvent>): String {
        val arr = JSONArray()
        events.forEachIndexed { index, ev ->
            arr.put(JSONObject().apply {
                put("order", index)
                put("type", ev.type)
                put("x1", ev.x1.toDouble())
                put("y1", ev.y1.toDouble())
                put("x2", ev.x2.toDouble())
                put("y2", ev.y2.toDouble())
                put("durationMs", ev.durationMs)
                put("delayBeforeMs", ev.delayBeforeMs)
            })
        }
        return arr.toString()
    }

    private suspend fun seedDefaults(dao: MacroDao) {
        val glooEvents = listOf(
            MacroEvent(
                macroId = 0L,
                order = 0,
                type = MacroEventType.TAP,
                x1 = 0.22f,
                y1 = 0.72f,
                durationMs = 35L,
                delayBeforeMs = 0L
            ),
            MacroEvent(
                macroId = 0L,
                order = 1,
                type = MacroEventType.TAP,
                x1 = 0.86f,
                y1 = 0.82f,
                durationMs = 35L,
                delayBeforeMs = 45L
            ),
            MacroEvent(
                macroId = 0L,
                order = 2,
                type = MacroEventType.SWIPE,
                x1 = 0.78f,
                y1 = 0.50f,
                x2 = 0.78f,
                y2 = 0.68f,
                durationMs = 60L,
                delayBeforeMs = 35L
            )
        )
        val glooId = dao.insert(
            Macro(
                name = "Fast Gloo Wall",
                triggerKey = "T1",
                eventsJson = serializeEventsToJson(glooEvents),
                loop = false,
                maxIterations = 1,
                triggerX = 0.74f,
                triggerY = 0.42f,
                buttonSizeDp = 52,
                buttonAlpha = 0.45f,
                isEnabled = true
            )
        )
        dao.insertEvents(glooEvents.mapIndexed { idx, ev -> ev.copy(macroId = glooId, order = idx) })

        val crouchEvents = listOf(
            MacroEvent(
                macroId = 0L,
                order = 0,
                type = MacroEventType.TAP,
                x1 = 0.85f,
                y1 = 0.78f,
                durationMs = 30L,
                delayBeforeMs = 0L
            ),
            MacroEvent(
                macroId = 0L,
                order = 1,
                type = MacroEventType.SWIPE,
                x1 = 0.82f,
                y1 = 0.64f,
                x2 = 0.82f,
                y2 = 0.44f,
                durationMs = 90L,
                delayBeforeMs = 30L
            )
        )
        val crouchId = dao.insert(
            Macro(
                name = "Quick Crouch Drag",
                triggerKey = "T2",
                eventsJson = serializeEventsToJson(crouchEvents),
                loop = false,
                maxIterations = 1,
                triggerX = 0.64f,
                triggerY = 0.42f,
                buttonSizeDp = 52,
                buttonAlpha = 0.45f,
                isEnabled = false
            )
        )
        dao.insertEvents(crouchEvents.mapIndexed { idx, ev -> ev.copy(macroId = crouchId, order = idx) })
    }
}
