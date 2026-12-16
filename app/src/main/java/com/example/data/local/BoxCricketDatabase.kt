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
import com.example.domain.model.Match
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val teamAName: String,
    val teamBName: String,
    val status: String,
    val matchJson: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "saved_teams")
data class SavedTeamEntity(
    @PrimaryKey val name: String,
    val playersPipeSeparated: String,
    val lastUsedMillis: Long
)

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY updatedAtMillis DESC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: String): MatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(entity: MatchEntity)

    @Query("DELETE FROM matches WHERE id = :matchId")
    suspend fun deleteMatchById(matchId: String)

    @Query("SELECT * FROM saved_teams ORDER BY lastUsedMillis DESC LIMIT 20")
    fun observeSavedTeams(): Flow<List<SavedTeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedTeam(team: SavedTeamEntity)
}

@Database(
    entities = [MatchEntity::class, SavedTeamEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BoxCricketDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao

    companion object {
        @Volatile
        private var INSTANCE: BoxCricketDatabase? = null

        fun getInstance(context: Context): BoxCricketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoxCricketDatabase::class.java,
                    "box_cricket_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object MatchJsonSerializer {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val matchAdapter = moshi.adapter(Match::class.java)

    fun toJson(match: Match): String = matchAdapter.toJson(match)

    fun fromJson(json: String): Match? = runCatching { matchAdapter.fromJson(json) }.getOrNull()
}

class LocalMatchRepository(private val dao: MatchDao) {

    fun observeMatches(): Flow<List<Match>> = dao.observeAllMatches().map { entities ->
        entities.mapNotNull { MatchJsonSerializer.fromJson(it.matchJson) }
    }

    fun observeMatch(matchId: String): Flow<Match?> = dao.observeMatchById(matchId).map { entity ->
        entity?.let { MatchJsonSerializer.fromJson(it.matchJson) }
    }

    suspend fun getMatch(matchId: String): Match? {
        return dao.getMatchById(matchId)?.let { MatchJsonSerializer.fromJson(it.matchJson) }
    }

    suspend fun saveMatch(match: Match) {
        val json = MatchJsonSerializer.toJson(match)
        dao.upsertMatch(
            MatchEntity(
                id = match.id,
                teamAName = match.teamA.name,
                teamBName = match.teamB.name,
                status = match.status.name,
                matchJson = json,
                updatedAtMillis = match.updatedAtMillis
            )
        )
    }

    suspend fun saveTeamPreset(name: String, players: List<String>) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val filtered = players.map { it.trim() }.filter { it.isNotBlank() }
        dao.upsertSavedTeam(
            SavedTeamEntity(
                name = cleanName,
                playersPipeSeparated = filtered.joinToString("|"),
                lastUsedMillis = System.currentTimeMillis()
            )
        )
    }

    fun observeSavedTeams(): Flow<List<Pair<String, List<String>>>> =
        dao.observeSavedTeams().map { list ->
            list.map { entity ->
                val players = if (entity.playersPipeSeparated.isBlank()) {
                    emptyList()
                } else {
                    entity.playersPipeSeparated.split("|").filter { it.isNotBlank() }
                }
                entity.name to players
            }
        }

    suspend fun deleteMatch(matchId: String) {
        dao.deleteMatchById(matchId)
    }
}
