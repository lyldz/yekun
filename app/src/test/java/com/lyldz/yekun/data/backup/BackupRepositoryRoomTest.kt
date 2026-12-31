package com.lyldz.yekun.data.backup

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.db.TagEntity
import com.lyldz.yekun.data.db.TransactionEntity
import com.lyldz.yekun.data.db.YekunDao
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.domain.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRepositoryRoomTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private lateinit var dao: YekunDao
    private lateinit var backupPreferences: BackupPreferences
    private lateinit var repository: BackupRepository

    private data class DbSnapshot(
        val tags: List<TagEntity>,
        val transactions: List<TransactionEntity>
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.yekunDao()
        backupPreferences = BackupPreferences(context)
        repository = BackupRepository(
            database = database,
            settingsDataStore = SettingsDataStore(context),
            backupPreferences = backupPreferences,
            driveClient = GoogleDriveBackupClient()
        )
    }

    private fun mockDriveClient(
        handler: (Request) -> Response
    ): GoogleDriveBackupClient {
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain -> handler(chain.request()) }
            .build()
        return GoogleDriveBackupClient(httpClient = httpClient)
    }

    private fun driveResponse(
        request: Request,
        code: Int,
        body: String
    ): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code == 200) "OK" else "Error")
        .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
        .build()

    private fun Request.bodySizeBytes(): Long {
        val body = body ?: return 0L
        val buffer = Buffer()
        body.writeTo(buffer)
        return buffer.size
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun snapshot(): DbSnapshot = DbSnapshot(
        tags = dao.getAllTagsOnce(),
        transactions = dao.getAllTransactionsOnce()
    )

    private suspend fun seedExisting(): Long {
        val marketId = dao.insertTag(
            TagEntity(
                name = "Market",
                colorHex = 0xFF34D399L,
                isDefault = true,
                sortOrder = 0
            )
        )
        val faturaId = dao.insertTag(
            TagEntity(
                name = "Fatura",
                colorHex = 0xFF38BDF8L,
                isDefault = true,
                sortOrder = 1
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    uuid = "existing-uuid-1",
                    type = "EXPENSE",
                    amountKurus = 10000L,
                    tagId = marketId,
                    tagName = "Market",
                    note = "mevcut işlem 1",
                    timestampMillis = 1000L,
                    monthKey = "2026-12"
                ),
                TransactionEntity(
                    uuid = "existing-uuid-2",
                    type = "INCOME",
                    amountKurus = 20000L,
                    tagId = faturaId,
                    tagName = "Fatura",
                    note = "mevcut işlem 2",
                    timestampMillis = 2000L,
                    monthKey = "2026-12"
                )
            )
        )
        return marketId
    }

    private fun payload(
        tags: List<BackupTagDto> = emptyList(),
        transactions: List<BackupTransactionDto> = emptyList()
    ) = YekunBackupPayload(
        schemaVersion = CURRENT_BACKUP_SCHEMA_VERSION,
        appVersion = "1.0.0",
        exportedAtEpochMillis = 1_700_000_000_000L,
        tags = tags,
        transactions = transactions
    )

    private fun dto(
        uuid: String,
        amountKurus: Long,
        timestampMillis: Long,
        tagName: String,
        type: String = "EXPENSE",
        note: String = "",
        monthKey: String = "2026-12"
    ) = BackupTransactionDto(
        uuid = uuid,
        type = type,
        amountKurus = amountKurus,
        tagName = tagName,
        note = note,
        timestampMillis = timestampMillis,
        monthKey = monthKey
    )

    @Test
    fun replaceAll_clearsExistingAndWritesBackup() = runBlocking {
        seedExisting()

        val backup = payload(
            tags = listOf(
                BackupTagDto(
                    name = "Yeni Kategori",
                    colorHex = 0xFFFB923CL,
                    isDefault = false,
                    sortOrder = 0
                ),
                BackupTagDto(
                    name = "Sağlık",
                    colorHex = 0xFFFB7185L,
                    isDefault = true,
                    sortOrder = 1
                )
            ),
            transactions = listOf(
                dto(
                    uuid = "backup-uuid-1",
                    amountKurus = 12345L,
                    timestampMillis = 5000L,
                    tagName = "Yeni Kategori",
                    note = "yedek 1"
                ),
                dto(
                    uuid = "backup-uuid-2",
                    amountKurus = 999_999_999_99L,
                    timestampMillis = 6000L,
                    tagName = "Sağlık",
                    type = "INCOME",
                    note = "yedek 2",
                    monthKey = "2026-11"
                )
            )
        )

        val result = repository.restore(backup, BackupRestoreMode.REPLACE_ALL).getOrThrow()

        assertEquals(BackupRestoreMode.REPLACE_ALL, result.mode)
        assertEquals(2, result.insertedTransactions)
        assertEquals(0, result.skippedTransactions)
        assertEquals(2, result.insertedTags)

        val tags = dao.getAllTagsOnce()
        assertEquals(listOf("Yeni Kategori", "Sağlık"), tags.map { it.name })
        assertFalse(tags.any { it.name == "Market" || it.name == "Fatura" })

        val transactions = dao.getAllTransactionsOnce()
        assertEquals(2, transactions.size)
        assertFalse(transactions.any { it.uuid.startsWith("existing-") })

        val byUuid = transactions.associateBy { it.uuid }
        val first = byUuid.getValue("backup-uuid-1")
        assertEquals(12345L, first.amountKurus)
        assertEquals("yedek 1", first.note)
        assertEquals("Yeni Kategori", first.tagName)
        assertEquals(
            tags.first { it.name == "Yeni Kategori" }.id,
            first.tagId
        )

        val second = byUuid.getValue("backup-uuid-2")
        assertEquals(999_999_999_99L, second.amountKurus)
        assertEquals("INCOME", second.type)
        assertEquals("Sağlık", second.tagName)
        assertEquals(tags.first { it.name == "Sağlık" }.id, second.tagId)
    }

    @Test
    fun mergeMissing_preservesExistingAndDeduplicatesByUuidAndFingerprint() = runBlocking {
        seedExisting()

        val backup = payload(
            tags = listOf(
                BackupTagDto(name = "market", colorHex = 0xFF111111L, sortOrder = 5),
                BackupTagDto(name = "Fatura", colorHex = 0xFF222222L, sortOrder = 6),
                BackupTagDto(
                    name = "Yeni Etiket",
                    colorHex = 0xFF2DD4BFL,
                    isDefault = false,
                    sortOrder = 9
                )
            ),
            transactions = listOf(
                // (a) duplicate by uuid: even with different data must be skipped
                dto(
                    uuid = "existing-uuid-1",
                    amountKurus = 77777L,
                    timestampMillis = 7777L,
                    tagName = "Fatura",
                    note = "çakışan uuid"
                ),
                // (b) different uuid, same fingerprint (timestamp, amount, lowercased tag name)
                dto(
                    uuid = "uuid-new-but-fingerprint",
                    amountKurus = 10000L,
                    timestampMillis = 1000L,
                    tagName = "market",
                    note = "parmak izi çakışması"
                ),
                // (c) genuinely new transaction
                dto(
                    uuid = "genuinely-new-uuid",
                    amountKurus = 25000L,
                    timestampMillis = 5000L,
                    tagName = "Yeni Etiket",
                    note = "gerçekten yeni"
                ),
                // (d) duplicate inside the payload itself (same uuid as previous)
                dto(
                    uuid = "genuinely-new-uuid",
                    amountKurus = 99999L,
                    timestampMillis = 6000L,
                    tagName = "Yeni Etiket",
                    note = "payload içi kopya"
                )
            )
        )

        val result = repository.restore(backup, BackupRestoreMode.MERGE_MISSING).getOrThrow()

        assertEquals(BackupRestoreMode.MERGE_MISSING, result.mode)
        assertEquals(1, result.insertedTransactions)
        assertEquals(3, result.skippedTransactions)
        assertEquals(1, result.insertedTags)

        val tags = dao.getAllTagsOnce()
        assertEquals(3, tags.size)
        assertEquals(listOf("Market", "Fatura", "Yeni Etiket"), tags.map { it.name })
        val newTag = tags.first { it.name == "Yeni Etiket" }
        assertEquals(0xFF2DD4BFL, newTag.colorHex)
        assertEquals(2, newTag.sortOrder)
        // Existing tag names were not overwritten by case-variant payload tag
        assertEquals(0xFF34D399L, tags.first { it.name == "Market" }.colorHex)

        val transactions = dao.getAllTransactionsOnce()
        assertEquals(3, transactions.size)
        val byUuid = transactions.associateBy { it.uuid }
        assertEquals(
            setOf("existing-uuid-1", "existing-uuid-2", "genuinely-new-uuid"),
            byUuid.keys
        )
        assertFalse(byUuid.containsKey("uuid-new-but-fingerprint"))

        // Existing rows were preserved untouched
        val existing1 = byUuid.getValue("existing-uuid-1")
        assertEquals(10000L, existing1.amountKurus)
        assertEquals(1000L, existing1.timestampMillis)
        assertEquals("Market", existing1.tagName)
        assertEquals("mevcut işlem 1", existing1.note)

        val existing2 = byUuid.getValue("existing-uuid-2")
        assertEquals(20000L, existing2.amountKurus)
        assertEquals("Fatura", existing2.tagName)

        // Exactly one genuinely new transaction inserted (not the in-payload duplicate)
        val inserted = byUuid.getValue("genuinely-new-uuid")
        assertEquals(25000L, inserted.amountKurus)
        assertEquals(5000L, inserted.timestampMillis)
        assertEquals("gerçekten yeni", inserted.note)
        assertEquals("Yeni Etiket", inserted.tagName)
        assertEquals(newTag.id, inserted.tagId)
    }

    @Test
    fun replaceAll_appliesLowercaseThemeModeCaseInsensitively() = runBlocking {
        seedExisting()
        val settings = SettingsDataStore(context)
        val backup = payload().copy(themeMode = "buckwheat_light", glowEnabled = false)

        val result = repository.restore(
            payload = backup,
            mode = BackupRestoreMode.REPLACE_ALL,
            applySettings = true
        )

        assertTrue(result.isSuccess)
        val current = settings.settings.first()
        assertEquals(AppThemeMode.BUCKWHEAT_LIGHT, current.themeMode)
        assertFalse(current.glowEnabled)
    }

    @Test
    fun mergeMissing_sameFingerprintDifferentTypeIsInserted() = runBlocking {
        seedExisting()

        val backup = payload(
            transactions = listOf(
                dto(
                    uuid = "income-same-fingerprint",
                    amountKurus = 10000L,
                    timestampMillis = 1000L,
                    tagName = "Market",
                    type = "INCOME"
                )
            )
        )

        val result = repository.restore(backup, BackupRestoreMode.MERGE_MISSING).getOrThrow()

        assertEquals(BackupRestoreMode.MERGE_MISSING, result.mode)
        assertEquals(1, result.insertedTransactions)
        assertEquals(0, result.skippedTransactions)
        val inserted = dao.getAllTransactionsOnce().first { it.uuid == "income-same-fingerprint" }
        assertEquals("INCOME", inserted.type)
        assertEquals(10000L, inserted.amountKurus)
    }

    @Test
    fun replaceAll_rollsBackCompletelyOnFailure() = runBlocking {
        seedExisting()
        val before = snapshot()

        val backup = payload(
            tags = listOf(
                BackupTagDto(name = "Yeni Etiket", colorHex = 0xFF2DD4BFL, sortOrder = 0)
            ),
            transactions = listOf(
                dto(
                    uuid = "backup-replace-uuid",
                    amountKurus = 54321L,
                    timestampMillis = 9000L,
                    tagName = "Yeni Etiket"
                )
            )
        )

        val result = repository.restoreAtomic(
            payload = backup,
            mode = BackupRestoreMode.REPLACE_ALL,
            onBeforeCommit = { throw IllegalStateException("Simulated failure") }
        )

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("Simulated failure", error?.message)

        val after = snapshot()
        assertEquals(before, after)
        assertEquals(2, after.tags.size)
        assertEquals(2, after.transactions.size)
        assertTrue(after.tags.any { it.name == "Market" })
        assertFalse(after.transactions.any { it.uuid == "backup-replace-uuid" })
    }

    @Test
    fun mergeMissing_rollsBackCompletelyOnFailure() = runBlocking {
        seedExisting()
        val before = snapshot()

        val backup = payload(
            tags = listOf(
                BackupTagDto(name = "Geri Alınacak Etiket", colorHex = 0xFF2DD4BFL, sortOrder = 0)
            ),
            transactions = listOf(
                dto(
                    uuid = "backup-merge-uuid",
                    amountKurus = 88888L,
                    timestampMillis = 9000L,
                    tagName = "Geri Alınacak Etiket"
                )
            )
        )

        val result = repository.restoreAtomic(
            payload = backup,
            mode = BackupRestoreMode.MERGE_MISSING,
            onBeforeCommit = { throw IllegalStateException("Simulated merge failure") }
        )

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("Simulated merge failure", error?.message)

        val after = snapshot()
        assertEquals(before, after)
        assertEquals(2, after.tags.size)
        assertEquals(2, after.transactions.size)
        assertFalse(after.tags.any { it.name == "Geri Alınacak Etiket" })
        assertFalse(after.transactions.any { it.uuid == "backup-merge-uuid" })
    }

    @Test
    fun uploadBackupToDrive_queriesExistingFileAndPatchesWhenLocalFileIdIsNull() = runBlocking {
        repository.clearDriveState()
        val requests = mutableListOf<Pair<String, String>>()
        val uploadedBodySizes = mutableListOf<Long>()
        val modifiedIso = "2026-03-04T05:06:07.000Z"
        val driveClient = mockDriveClient { request ->
            requests.add(request.method to request.url.toString())
            when {
                request.method == "GET" && request.url.encodedPath == "/drive/v3/files" ->
                    driveResponse(
                        request,
                        200,
                        """{"files":[{"id":"remote-file-1","name":"yekun_backup_v1.json",""" +
                            """"modifiedTime":"$modifiedIso","size":"123"}]}"""
                    )
                request.method == "PATCH" &&
                    request.url.encodedPath == "/upload/drive/v3/files/remote-file-1" -> {
                    uploadedBodySizes.add(request.bodySizeBytes())
                    driveResponse(
                        request,
                        200,
                        """{"id":"remote-file-1","name":"yekun_backup_v1.json",""" +
                            """"modifiedTime":"$modifiedIso","size":"999"}"""
                    )
                }
                else -> driveResponse(
                    request,
                    500,
                    """{"error":"unexpected ${request.method} ${request.url}"}"""
                )
            }
        }
        val driveRepository = BackupRepository(
            database = database,
            settingsDataStore = SettingsDataStore(context),
            backupPreferences = backupPreferences,
            driveClient = driveClient
        )

        val result = driveRepository.uploadBackupToDrive(
            accessToken = "test-token",
            appVersion = "1.0.0"
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf("GET", "PATCH"), requests.map { it.first })
        assertTrue(requests[0].second.contains("appDataFolder"))
        assertTrue(requests[1].second.contains("/remote-file-1"))
        assertTrue(requests[1].second.contains("uploadType=media"))
        assertEquals(1, uploadedBodySizes.size)

        val state = backupPreferences.driveBackupState.first()
        assertTrue(state.driveConnected)
        assertEquals("remote-file-1", state.driveFileId)
        assertEquals(Instant.parse(modifiedIso).toEpochMilli(), state.driveLastBackupEpochMillis)
        assertEquals(uploadedBodySizes.first(), state.driveLastBackupSizeBytes)
    }

    @Test
    fun downloadBackupFromDrive_preservesRemoteModifiedTime() = runBlocking {
        repository.clearDriveState()
        val requests = mutableListOf<Pair<String, String>>()
        val modifiedIso = "2025-12-31T23:59:58.000Z"
        val driveClient = mockDriveClient { request ->
            requests.add(request.method to request.url.toString())
            when {
                request.method == "GET" && request.url.encodedPath == "/drive/v3/files" ->
                    driveResponse(
                        request,
                        200,
                        """{"files":[{"id":"remote-file-2","name":"yekun_backup_v1.json",""" +
                            """"modifiedTime":"$modifiedIso","size":"777"}]}"""
                    )
                request.method == "GET" &&
                    request.url.encodedPath == "/drive/v3/files/remote-file-2" -> {
                    assertTrue(request.url.toString().contains("alt=media"))
                    driveResponse(request, 200, """{"schemaVersion":1}""")
                }
                else -> driveResponse(
                    request,
                    500,
                    """{"error":"unexpected ${request.method} ${request.url}"}"""
                )
            }
        }
        val driveRepository = BackupRepository(
            database = database,
            settingsDataStore = SettingsDataStore(context),
            backupPreferences = backupPreferences,
            driveClient = driveClient
        )

        val result = driveRepository.downloadBackupFromDrive("test-token")

        assertTrue(result.isSuccess)
        assertEquals("remote-file-2", result.getOrThrow().first.fileId)
        assertEquals(listOf("GET", "GET"), requests.map { it.first })

        val state = backupPreferences.driveBackupState.first()
        assertEquals("remote-file-2", state.driveFileId)
        assertEquals(Instant.parse(modifiedIso).toEpochMilli(), state.driveLastBackupEpochMillis)
        assertEquals(777L, state.driveLastBackupSizeBytes)
    }

    @Test
    fun refreshDriveMetadata_persistsRemoteFileMetadata() = runBlocking {
        repository.clearDriveState()
        val modifiedIso = "2026-07-08T09:10:11.123Z"
        val driveClient = mockDriveClient { request ->
            if (request.method == "GET" && request.url.encodedPath == "/drive/v3/files") {
                driveResponse(
                    request,
                    200,
                    """{"files":[{"id":"remote-file-3","name":"yekun_backup_v1.json",""" +
                        """"modifiedTime":"$modifiedIso","size":"4321"}]}"""
                )
            } else {
                driveResponse(
                    request,
                    500,
                    """{"error":"unexpected ${request.method} ${request.url}"}"""
                )
            }
        }
        val driveRepository = BackupRepository(
            database = database,
            settingsDataStore = SettingsDataStore(context),
            backupPreferences = backupPreferences,
            driveClient = driveClient
        )

        val result = driveRepository.refreshDriveMetadata("test-token")

        assertTrue(result.isSuccess)
        val meta = result.getOrThrow()
        assertNotNull(meta)
        assertEquals("remote-file-3", meta?.fileId)

        val state = backupPreferences.driveBackupState.first()
        assertTrue(state.driveConnected)
        assertEquals("remote-file-3", state.driveFileId)
        assertEquals(Instant.parse(modifiedIso).toEpochMilli(), state.driveLastBackupEpochMillis)
        assertEquals(4321L, state.driveLastBackupSizeBytes)
    }

    @Test
    fun migration_1_to_2_addsUniqueUuidColumn() {
        val dbName = "migration-1-2-test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `transactions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `type` TEXT NOT NULL,
                            `amount_kurus` INTEGER NOT NULL,
                            `tag_id` INTEGER,
                            `tag_name` TEXT NOT NULL,
                            `note` TEXT NOT NULL,
                            `timestamp_millis` INTEGER NOT NULL,
                            `month_key` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO transactions " +
                            "(id, type, amount_kurus, tag_id, tag_name, note, timestamp_millis, month_key) " +
                            "VALUES (1, 'EXPENSE', 12345, NULL, 'Market', 'eski 1', 1700000000000, '2023-11')"
                    )
                    db.execSQL(
                        "INSERT INTO transactions " +
                            "(id, type, amount_kurus, tag_id, tag_name, note, timestamp_millis, month_key) " +
                            "VALUES (2, 'INCOME', 67890, NULL, 'Fatura', 'eski 2', 1700000001000, '2023-11')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            YekunDatabase.MIGRATION_1_2.migrate(db)

            var uuidColumnType: String? = null
            var uuidColumnNotNull = false
            db.query("PRAGMA table_info(`transactions`)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                val typeIndex = cursor.getColumnIndexOrThrow("type")
                val notNullIndex = cursor.getColumnIndexOrThrow("notnull")
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == "uuid") {
                        uuidColumnType = cursor.getString(typeIndex)
                        uuidColumnNotNull = cursor.getInt(notNullIndex) != 0
                    }
                }
            }
            assertNotNull("uuid column should exist after migration", uuidColumnType)
            assertEquals("TEXT", uuidColumnType)
            assertTrue("uuid column should be NOT NULL", uuidColumnNotNull)

            val rows = mutableListOf<Pair<Long, String>>()
            db.query("SELECT id, uuid FROM transactions ORDER BY id ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    rows.add(cursor.getLong(0) to cursor.getString(1))
                }
            }
            assertEquals(2, rows.size)
            assertEquals(listOf(1L, 2L), rows.map { it.first })
            rows.forEach { (_, uuid) ->
                assertTrue("Migrated uuid must not be blank", uuid.isNotBlank())
            }
            assertEquals("UUIDs must be distinct", 2, rows.map { it.second }.toSet().size)

            // Existing data should still be intact
            val amounts = mutableListOf<Long>()
            db.query("SELECT amount_kurus FROM transactions ORDER BY id ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    amounts.add(cursor.getLong(0))
                }
            }
            assertEquals(listOf(12345L, 67890L), amounts)

            var uniqueIndexFound = false
            db.query("PRAGMA index_list(`transactions`)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                val uniqueIndex = cursor.getColumnIndexOrThrow("unique")
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == "index_transactions_uuid" &&
                        cursor.getInt(uniqueIndex) != 0
                    ) {
                        uniqueIndexFound = true
                    }
                }
            }
        assertTrue(
            "Unique index index_transactions_uuid should exist after migration",
            uniqueIndexFound
        )
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun mergeMissing_deduplicatesTurkishCaseVariantTagsAndFingerprints() = runBlocking {
        val icecekId = dao.insertTag(
            TagEntity(name = "İçecek", colorHex = 0xFF34D399L, isDefault = false, sortOrder = 0)
        )
        dao.insertTransaction(
            TransactionEntity(
                uuid = "tr-existing-1",
                type = "EXPENSE",
                amountKurus = 5000L,
                tagId = icecekId,
                tagName = "İçecek",
                note = "su",
                timestampMillis = 3000L,
                monthKey = "2026-12"
            )
        )

        val backup = payload(
            tags = listOf(
                BackupTagDto(name = "içecek", colorHex = 0xFF111111L, sortOrder = 1)
            ),
            transactions = listOf(
                dto(
                    uuid = "tr-dup-fingerprint",
                    amountKurus = 5000L,
                    timestampMillis = 3000L,
                    tagName = "içecek"
                ),
                dto(
                    uuid = "tr-new-linked",
                    amountKurus = 7500L,
                    timestampMillis = 4000L,
                    tagName = "içecek"
                )
            )
        )

        val result = repository.restore(backup, BackupRestoreMode.MERGE_MISSING).getOrThrow()

        assertEquals(0, result.insertedTags)
        assertEquals(1, result.insertedTransactions)
        assertEquals(1, result.skippedTransactions)
        assertEquals(listOf("İçecek"), dao.getAllTagsOnce().map { it.name })
        val inserted = dao.getAllTransactionsOnce().first { it.uuid == "tr-new-linked" }
        assertEquals(icecekId, inserted.tagId)
    }

    @Test
    fun replaceAll_linksTransactionsWithTurkishCaseVariantTagNames() = runBlocking {
        val backup = payload(
            tags = listOf(
                BackupTagDto(name = "İçecek", colorHex = 0xFF34D399L, sortOrder = 0)
            ),
            transactions = listOf(
                dto(
                    uuid = "tr-replace-1",
                    amountKurus = 4200L,
                    timestampMillis = 5000L,
                    tagName = "içecek"
                )
            )
        )

        val result = repository.restore(backup, BackupRestoreMode.REPLACE_ALL).getOrThrow()

        assertEquals(1, result.insertedTags)
        assertEquals(1, result.insertedTransactions)
        val tag = dao.getAllTagsOnce().single()
        val tx = dao.getAllTransactionsOnce().single()
        assertEquals("İçecek", tag.name)
        assertEquals(tag.id, tx.tagId)
    }

    @Test
    fun uploadBackupToDrive_cancelledUploadDoesNotMarkDriveConnected() = runBlocking {
        repository.clearDriveState()
        val uploadStarted = CompletableDeferred<Unit>()
        val allowFinish = CompletableDeferred<Unit>()
        val driveClient = mockDriveClient { request ->
            when {
                request.method == "GET" && request.url.encodedPath == "/drive/v3/files" ->
                    driveResponse(request, 200, """{"files":[]}""")
                request.method == "POST" && request.url.encodedPath == "/upload/drive/v3/files" -> {
                    uploadStarted.complete(Unit)
                    runBlocking { allowFinish.await() }
                    driveResponse(
                        request,
                        200,
                        """{"id":"new-file","name":"yekun_backup_v1.json",""" +
                            """"modifiedTime":"2026-03-04T05:06:07.000Z","size":"100"}"""
                    )
                }
                else -> driveResponse(request, 500, "{}")
            }
        }
        val driveRepository = BackupRepository(
            database = database,
            settingsDataStore = SettingsDataStore(context),
            backupPreferences = backupPreferences,
            driveClient = driveClient
        )

        var caughtCancellation = false
        val job = launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                driveRepository.uploadBackupToDrive("test-token", "1.0.0")
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        uploadStarted.await()
        job.cancel()
        allowFinish.complete(Unit)
        job.join()

        assertTrue(caughtCancellation)
        val state = backupPreferences.driveBackupState.first()
        assertFalse(state.driveConnected)
        assertEquals(null, state.driveFileId)
    }
}
