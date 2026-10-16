package com.ournotes.data.api

import android.content.Context
import android.util.Log
import com.ournotes.data.database.AppDatabase
import com.ournotes.data.model.Note
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object SyncService {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun getApi(context: Context): Pair<SyncApi?, Any?> {
        val prefs = context.getSharedPreferences("SyncPrefs", Context.MODE_PRIVATE)
        
        // No default server: notes only leave the device once the user sets up their own
        val baseUrl = prefs.getString("sync_base_url", "") ?: ""

        if (baseUrl.isBlank()) return Pair(null, "Sync is off. Add your server in Write together.")

        val formattedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        return try {
            val okHttpClient = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .apply {
                    val username = prefs.getString("sync_username", "") ?: ""
                    val password = prefs.getString("sync_password", "") ?: ""
                    if (username.isNotEmpty() || password.isNotEmpty()) {
                        addInterceptor { chain ->
                            val original = chain.request()
                            val basicToken = android.util.Base64.encodeToString(
                                "$username:$password".toByteArray(kotlin.text.Charsets.UTF_8),
                                android.util.Base64.NO_WRAP
                            )
                            val request = original.newBuilder()
                                .header("Authorization", "Basic $basicToken")
                                .build()
                            chain.proceed(request)
                        }
                    }
                }
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(formattedUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            Pair(retrofit.create(SyncApi::class.java), null)
        } catch (e: Exception) {
            e.printStackTrace()
            Pair(null, e.localizedMessage ?: "Failed to initialize retrofit")
        }
    }

    /**
     * Executes note synchronization.
     * Returns a Result indicating success or the error message.
     */
    suspend fun performSync(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            val db = AppDatabase.getDatabase(context)
            val noteDao = db.noteDao()
            val prefs = context.getSharedPreferences("SyncPrefs", Context.MODE_PRIVATE)
            
            val workspaceKey = prefs.getString("sync_workspace_key", "") ?: ""

            if (workspaceKey.isBlank()) {
                return@withContext Result.failure(Exception("Sync is off. Add a shared key in Write together."))
            }

            val (api, errorInit) = getApi(context)
            if (api == null) {
                return@withContext Result.failure(Exception(errorInit?.toString() ?: "Could not build collaboration client"))
            }

            // 1. Fetch current server note list
            val serverNotes: List<Note> = try {
                val response = api.getNotes(workspaceKey)
                response.notes
            } catch (e: Exception) {
                Log.w("SyncService", "Custom endpoint fetch failed, starting with empty", e)
                emptyList()
            }

            // 2. Fetch current local note list including soft-deleted ones
            val localNotes = noteDao.getAllNotesIncludingDeletedSync()

            // 3. Smart Merge - Resolve conflicts using UUID and timestamp
            val mergedNotesMap = mutableMapOf<String, Note>()

            // Populate with local versions
            for (localNote in localNotes) {
                mergedNotesMap[localNote.uuid] = localNote
            }

            // Merge server versions
            for (serverNote in serverNotes) {
                val existingLocal = mergedNotesMap[serverNote.uuid]
                if (existingLocal == null) {
                    // New note from server, import it
                    mergedNotesMap[serverNote.uuid] = serverNote
                } else {
                    // Conflict: Resolve by newer timestamp
                    if (serverNote.timestamp > existingLocal.timestamp) {
                        // Server is newer. But preserve the local auto-generated Room 'id' so we overwrite the correct row
                        mergedNotesMap[serverNote.uuid] = serverNote.copy(id = existingLocal.id)
                    }
                }
            }

            // 4. Save merged result to local room database
            val finalLocalNotesList = mergedNotesMap.values.toList()

            for (note in finalLocalNotesList) {
                val existingByUuid = noteDao.getNoteByUuid(note.uuid)
                if (existingByUuid != null) {
                    // Overwrite / Update the existing row
                    noteDao.insertNote(note.copy(id = existingByUuid.id))
                } else {
                    // Insert as new local note (remove autogenerated 'id' = 0 so SQLite assigns a new one)
                    noteDao.insertNote(note.copy(id = 0))
                }
            }

            // Now, we can optionally prune local physical notes that are soft-deleted on both ends
            // or just leave them. Let's send the final state back to the server.
            val finalUploadList = noteDao.getAllNotesIncludingDeletedSync()

            // 5. Upload final unified lists to the server
            api.uploadNotes(workspaceKey, SyncPayload(finalUploadList))

            // Save sync status
            prefs.edit()
                .putLong("last_successful_sync", System.currentTimeMillis())
                .apply()

            Result.success("Sync completed successfully! Merged ${finalUploadList.filter { !it.isDeleted }.size} notes.")
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(Exception("Sync failed: " + e.message))
        }
    }
}
