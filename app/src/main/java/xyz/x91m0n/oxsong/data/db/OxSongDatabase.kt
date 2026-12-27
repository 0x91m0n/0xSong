package xyz.x91m0n.oxsong.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        ShuffleDeckMetaEntity::class,
        ShuffleDeckEntryEntity::class,
        PlayEventEntity::class,
        TrackWaveformEntity::class,
        EqProfileEntity::class,
        ArtistCacheEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class OxSongDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun shuffleDeckDao(): ShuffleDeckDao
    abstract fun playEventDao(): PlayEventDao
    abstract fun waveformDao(): WaveformDao
    abstract fun eqProfileDao(): EqProfileDao
    abstract fun artistCacheDao(): ArtistCacheDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artist_cache` (" +
                        "`artistName` TEXT NOT NULL, " +
                        "`imageUrl` TEXT, " +
                        "`fetchedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`artistName`))"
                )
            }
        }

        @Volatile
        private var instance: OxSongDatabase? = null

        fun getInstance(context: Context): OxSongDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OxSongDatabase::class.java,
                    "oxsong.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
