package io.github.cosmf.tremor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The on-device database: the app's single source of truth. Version 1; any schema change from here on
 * needs a migration, or users lose their unsent reports.
 */
@Database(
    entities = [QuakeEntity::class, FeltReportEntity::class, SyncStatusEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TremorDatabase : RoomDatabase() {
    abstract fun dao(): TremorDao

    companion object {
        fun build(context: Context): TremorDatabase =
            Room.databaseBuilder(context.applicationContext, TremorDatabase::class.java, "tremor.db").build()
    }
}
