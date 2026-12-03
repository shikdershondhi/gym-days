package com.gymdays.app.di

import android.content.Context
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.library.LibraryFetcher
import com.gymdays.app.data.library.UpstreamLibraryFetcher
import com.gymdays.app.data.seed.AssetReader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    fun fetcher(): LibraryFetcher = UpstreamLibraryFetcher

    @Provides
    fun libraryDao(db: GymDaysDatabase) = db.libraryDao()

    @Provides
    fun assets(
        @ApplicationContext context: Context,
    ): AssetReader = AssetReader { context.assets.open(it) }
}
