package com.gymdays.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.gymdays.app.data.db.dao.BodyWeightDao
import com.gymdays.app.data.db.dao.CycleDao
import com.gymdays.app.data.db.dao.ExerciseDao
import com.gymdays.app.data.db.dao.LibraryDao
import com.gymdays.app.data.db.dao.RoutineDao
import com.gymdays.app.data.db.dao.SessionDao
import com.gymdays.app.data.db.dao.WeekNoteDao
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.db.entities.LibraryExerciseFts
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeekNoteEntity

@Database(
    entities = [
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineDayEntity::class,
        RoutineExerciseEntity::class,
        CycleEntity::class,
        SessionEntity::class,
        SessionEntryEntity::class,
        WeekNoteEntity::class,
        BodyWeightEntity::class,
        LibraryExerciseEntity::class,
        LibraryExerciseFts::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymDaysDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao

    abstract fun routineDao(): RoutineDao

    abstract fun cycleDao(): CycleDao

    abstract fun sessionDao(): SessionDao

    abstract fun weekNoteDao(): WeekNoteDao

    abstract fun bodyWeightDao(): BodyWeightDao

    abstract fun libraryDao(): LibraryDao
}
