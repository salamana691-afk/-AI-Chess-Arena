package com.example.data.local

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
import com.example.chess.GameStatus
import com.example.data.AiComment
import com.example.data.MatchConfig
import com.example.data.MatchStatus
import com.example.data.MatchWinner
import com.example.data.RecordedMove
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val modeName: String,
    val whiteName: String,
    val blackName: String,
    val whiteModel: String,
    val blackModel: String,
    val statusName: String,
    val gameStatusName: String,
    val winnerName: String,
    val currentFen: String,
    val totalMoves: Int,
    val durationMs: Long,
    val whiteBlunders: Int,
    val blackBlunders: Int,
    val whiteChecks: Int,
    val blackChecks: Int,
    val currentEvalCp: Int,
    val configJson: String,
    val movesJson: String,
    val commentsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY updatedAtMs DESC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :id LIMIT 1")
    suspend fun getMatchById(id: String): MatchEntity?

    @Query("SELECT * FROM matches WHERE statusName != 'FINISHED' ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getLatestActiveMatch(): MatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Query("DELETE FROM matches WHERE id = :id")
    suspend fun deleteMatch(id: String)

    @Query("DELETE FROM matches")
    suspend fun clearAllMatches()
}

@Database(entities = [MatchEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_chess_arena.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

data class SavedMatchRecord(
    val id: String,
    val config: MatchConfig,
    val matchStatus: MatchStatus,
    val gameStatus: GameStatus,
    val winner: MatchWinner,
    val currentFen: String,
    val totalMoves: Int,
    val durationMs: Long,
    val whiteBlunders: Int,
    val blackBlunders: Int,
    val whiteChecks: Int,
    val blackChecks: Int,
    val currentEvalCp: Int,
    val moves: List<RecordedMove>,
    val comments: List<AiComment>,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

interface MatchStore {
    suspend fun saveMatch(record: SavedMatchRecord)
    suspend fun loadMatchById(id: String): SavedMatchRecord?
}

class MatchRepository(private val matchDao: MatchDao) : MatchStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val allMatches: Flow<List<MatchEntity>> = matchDao.observeAllMatches()

    override suspend fun saveMatch(record: SavedMatchRecord) {
        val entity = MatchEntity(
            id = record.id,
            modeName = record.config.mode.name,
            whiteName = record.config.whitePlayer.displayName,
            blackName = record.config.blackPlayer.displayName,
            whiteModel = record.config.whitePlayer.modelId,
            blackModel = record.config.blackPlayer.modelId,
            statusName = record.matchStatus.name,
            gameStatusName = record.gameStatus.name,
            winnerName = record.winner.name,
            currentFen = record.currentFen,
            totalMoves = record.totalMoves,
            durationMs = record.durationMs,
            whiteBlunders = record.whiteBlunders,
            blackBlunders = record.blackBlunders,
            whiteChecks = record.whiteChecks,
            blackChecks = record.blackChecks,
            currentEvalCp = record.currentEvalCp,
            configJson = json.encodeToString(record.config),
            movesJson = json.encodeToString(record.moves),
            commentsJson = json.encodeToString(record.comments),
            createdAtMs = record.createdAtMs,
            updatedAtMs = record.updatedAtMs
        )
        matchDao.upsertMatch(entity)
    }

    override suspend fun loadMatchById(id: String): SavedMatchRecord? {
        val entity = matchDao.getMatchById(id) ?: return null
        return decodeEntity(entity)
    }

    suspend fun loadLatestActiveMatch(): SavedMatchRecord? {
        val entity = matchDao.getLatestActiveMatch() ?: return null
        return decodeEntity(entity)
    }

    suspend fun deleteMatch(id: String) = matchDao.deleteMatch(id)

    suspend fun clearAllMatches() = matchDao.clearAllMatches()

    fun decodeEntity(entity: MatchEntity): SavedMatchRecord? {
        return try {
            val config = json.decodeFromString<MatchConfig>(entity.configJson)
            val moves = json.decodeFromString<List<RecordedMove>>(entity.movesJson)
            val comments = json.decodeFromString<List<AiComment>>(entity.commentsJson)
            SavedMatchRecord(
                id = entity.id,
                config = config,
                matchStatus = runCatching { MatchStatus.valueOf(entity.statusName) }.getOrDefault(MatchStatus.PAUSED),
                gameStatus = runCatching { GameStatus.valueOf(entity.gameStatusName) }.getOrDefault(GameStatus.IN_PROGRESS),
                winner = runCatching { MatchWinner.valueOf(entity.winnerName) }.getOrDefault(MatchWinner.NONE),
                currentFen = entity.currentFen,
                totalMoves = entity.totalMoves,
                durationMs = entity.durationMs,
                whiteBlunders = entity.whiteBlunders,
                blackBlunders = entity.blackBlunders,
                whiteChecks = entity.whiteChecks,
                blackChecks = entity.blackChecks,
                currentEvalCp = entity.currentEvalCp,
                moves = moves,
                comments = comments,
                createdAtMs = entity.createdAtMs,
                updatedAtMs = entity.updatedAtMs
            )
        } catch (_: Exception) {
            null
        }
    }
}
