// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.podsilo.core.database

import android.content.Context
import android.net.Uri
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.drehtuer.podsilo.core.database.entity.EpisodeEntity
import net.drehtuer.podsilo.core.database.entity.EpisodeLedgerEntity
import net.drehtuer.podsilo.core.database.entity.FeedEntity
import net.drehtuer.podsilo.core.database.entity.SyncStateEntity
import net.drehtuer.podsilo.core.model.LedgerState
import net.drehtuer.podsilo.core.model.port.ArchiveContents
import net.drehtuer.podsilo.core.model.port.ArchiveOutcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.zip.ZipFile

/**
 * Restores a backup that the app wrote while it was still called Podsilo.
 *
 * The backup is a file on purpose. A test that builds its own archive takes the entry names from
 * source code, so a search and replace would change writer, reader and test together, and every
 * backup a user already has would stop working without a test failing. **Never regenerate it.**
 */
@RunWith(RobolectricTestRunner::class)
class OldBackupTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: PodsiloDatabase
    private lateinit var backup: File

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, PodsiloDatabase::class.java).build()
        backup = File(context.cacheDir, "any name.zip")
        checkNotNull(javaClass.getResourceAsStream("/backups/podsilo-0.7.3.zip")).use { input ->
            backup.outputStream().use { input.copyTo(it) }
        }
    }

    @After
    fun tearDown() {
        db.close()
        backup.delete()
    }

    private suspend fun restore() =
        DatabaseArchiveStore(context, db, Dispatchers.Unconfined).importFrom(Uri.fromFile(backup).toString())

    @Test
    fun `the backup has the entry names of the format`() {
        val names = ZipFile(backup).use { zip -> zip.entries().toList().map { it.name } }

        assertEquals(listOf("podsilo-backup.properties", "podsilo.db"), names)
    }

    @Test
    fun `podcasts, episodes, sync position, device and log are those of the backup`() = runTest {
        assertEquals(ArchiveOutcome.Imported(ArchiveContents(feeds = 2, episodes = 9, ledgerRows = 8)), restore())

        assertEquals(
            FeedEntity(
                url = "https://example.org/hafenfunk.xml",
                title = "Hafenfunk",
                imageUrl = "https://example.org/hafenfunk.jpg",
                firstSeenAt = 1_760_000_000_000,
                lastRefreshedAt = 1_766_000_000_000,
                httpEtag = "\"etag-1\"",
                httpLastModified = "Thu, 24 Dec 2026 08:00:00 GMT",
            ),
            db.feedDao().getAll().single { it.title == "Hafenfunk" },
        )
        assertEquals(
            EpisodeEntity(
                episodeKey = "undecided",
                feedUrl = "https://example.org/kuechenlabor.xml",
                guid = "undecided",
                enclosureUrl = "https://example.org/undecided.mp3",
                title = "Brühe in zehn Minuten",
                description = "<p>Made up for this test.</p>",
                pubDate = 1_765_000_000_000,
                durationMs = 1_680_000,
                link = "https://example.org/undecided",
                imageUrl = "https://example.org/undecided.jpg",
                sizeBytes = 26_880_000,
            ),
            db.episodeDao().getAll().single { it.episodeKey == "undecided" },
        )
        assertEquals(
            SyncStateEntity(SyncStateEntity.SINGLETON_ID, 1_766_000_123, "device-from-podsilo"),
            db.syncStateDao().get(),
        )
        with(db.logDao().getAll().single()) {
            assertEquals("Feed server did not respond", message)
            assertEquals(3, occurrences)
        }
    }

    @Test
    fun `every state of the ledger comes back, and only undecided episodes are new`() = runTest {
        restore()

        val ledger = db.episodeLedgerDao().getAll().associateBy { it.episodeKey }
        LedgerState.entries.forEach { state ->
            assertEquals(state.name, ledger.getValue("episode-${state.name}").state)
        }
        assertEquals(
            setOf("undecided", "episode-${LedgerState.UNPLAYED.name}"),
            db.episodeListDao().observeNewEpisodes(feedUrl = null).first().map { it.episode.episodeKey }.toSet(),
        )
    }

    @Test
    fun `a decision that never reached Nextcloud still waits to be sent`() = runTest {
        restore()

        assertEquals(
            listOf(
                EpisodeLedgerEntity(
                    episodeKey = "unsent",
                    feedUrl = "https://example.org/hafenfunk.xml",
                    enclosureUrl = "https://example.org/unsent.mp3",
                    state = "DOWNLOADED",
                    actionedAt = 1_765_900_000_000,
                    syncedToServer = false,
                    attempts = 1,
                    lastError = null,
                    writtenFileName = "20261222_Warum-Hamburg-immer-regnet.mp3",
                    durationSeconds = 2_880,
                ),
            ),
            db.episodeLedgerDao().getAll().filterNot { it.syncedToServer },
        )
    }
}
