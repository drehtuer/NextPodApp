// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.drehtuer.nextpod.core.datastore.AppPasswordCipher
import net.drehtuer.nextpod.core.datastore.DataStoreSettingsRepository
import net.drehtuer.nextpod.core.datastore.KeystoreAppPasswordCipher
import net.drehtuer.nextpod.core.datastore.createSettingsDataStore
import net.drehtuer.nextpod.core.model.port.SettingsRepository
import net.drehtuer.nextpod.core.model.port.SyncRecordRepository

/**
 * Settings storage. The `@Singleton` on the [DataStore] is load-bearing, not decorative: DataStore
 * permits at most one instance per file per process.
 */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        createSettingsDataStore(context)

    /** The real Keystore binding — untested on the JVM by design (`architecture.adoc` §2). */
    @Provides
    @Singleton
    fun provideAppPasswordCipher(): AppPasswordCipher = KeystoreAppPasswordCipher()

    @Provides
    @Singleton
    fun provideDataStoreSettings(
        dataStore: DataStore<Preferences>,
        cipher: AppPasswordCipher,
    ): DataStoreSettingsRepository = DataStoreSettingsRepository(dataStore, cipher)

    @Provides
    fun provideSettingsRepository(settings: DataStoreSettingsRepository): SettingsRepository = settings

    @Provides
    fun provideSyncRecordRepository(settings: DataStoreSettingsRepository): SyncRecordRepository = settings
}
