package com.quickrevive.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MessageEntity::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messages(): MessageDao

    companion object {
        /** v2: coluna `pending_since` (mensagem cuja notificação sumiu, esperando confirmação). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN pending_since INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_pending_since ON messages (pending_since)")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "quickrevive.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
