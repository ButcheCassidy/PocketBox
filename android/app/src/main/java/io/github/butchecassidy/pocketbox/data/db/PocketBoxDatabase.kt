// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The on-device library database. It is never backed up or transferred (see data_extraction_rules.xml).
 * Every schema change ships a migration so playlists and history are never wiped.
 */
@Database(
    entities = [
        FolderEntity::class,
        ExcludedFolderEntity::class,
        HeldFileEntity::class,
        TrackEntity::class,
        TrackFtsEntity::class,
        AlbumEntity::class,
        ArtistEntity::class,
        ReleaseOverrideEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class,
        FavoriteEntity::class,
        PlayStatsEntity::class,
        RecentSearchEntity::class,
        QueueItemEntity::class,
        QueueStateEntity::class,
        EqPresetEntity::class,
        LyricOffsetEntity::class,
        BookProgressEntity::class,
        BookmarkEntity::class,
    ],
    version = 3,
    exportSchema = true,
    // 1 → 2: audiobook folders, bookmarks and listening progress, lyrics timing. Only adds; keeps everything.
    // 2 → 3: no schema change; re-files quality badges under the new Hi-Res rule (see MIGRATION_2_3).
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class PocketBoxDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun scanDao(): ScanDao
    abstract fun userDataDao(): UserDataDao
    abstract fun playbackDao(): PlaybackDao
    abstract fun bookDao(): BookDao

    companion object {
        private const val NAME = "pocketbox.db"

        fun create(context: Context): PocketBoxDatabase =
            Room.databaseBuilder(context.applicationContext, PocketBoxDatabase::class.java, NAME)
                .addMigrations(MIGRATION_2_3)
                .build()

        /**
         * Hi-Res now means above 48 kHz only (24-bit at 44.1 or 48 kHz is Lossless). Songs and albums
         * saved with the old rule are re-filed in place; nothing else changes. Ordinals: 1 Lossless, 2 Hi-Res.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE tracks SET qualityClass = 1 WHERE qualityClass = 2 AND (sampleRate IS NULL OR sampleRate <= 48000)")
                db.execSQL(
                    "UPDATE albums SET bestQuality = (SELECT MAX(t.qualityClass) FROM tracks t " +
                        "WHERE t.albumKey = albums.albumKey AND t.isHidden = 0 AND t.isAudiobook = 0) WHERE bestQuality = 2",
                )
            }
        }
    }
}
