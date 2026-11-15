package com.ournotes.data.api

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class PairingConfig(
    val baseUrl: String,
    val workspaceKey: String,
    val username: String = "",
    val password: String = ""
)

object QrPairingParser {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun parse(raw: String): Result<PairingConfig> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty QR code"))
        }

        return when {
            trimmed.startsWith("{") -> parseJson(trimmed)
            trimmed.startsWith("ournotes://", ignoreCase = true) -> parseUri(trimmed)
            else -> Result.failure(IllegalArgumentException("Not an ournotes pairing QR code"))
        }
    }

    private fun parseUri(raw: String): Result<PairingConfig> {
        val uri = try {
            URI(raw)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Invalid pairing URI"))
        }

        if (!"ournotes".equals(uri.scheme, ignoreCase = true) ||
            !"pair".equals(uri.host, ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Not an ournotes pairing QR code"))
        }

        val params = parseQueryParams(uri.rawQuery)

        val version = params["v"]?.trim()
        if (!version.isNullOrEmpty() && version != "1") {
            return Result.failure(IllegalArgumentException("Unsupported pairing version: $version"))
        }

        val url = params["url"] ?: params["baseUrl"] ?: params["syncBaseUrl"] ?: ""
        val key = params["key"] ?: params["workspaceKey"] ?: params["sharedKey"] ?: ""
        val username = params["username"] ?: params["user"] ?: ""
        val password = params["password"] ?: params["pass"] ?: ""

        return validateAndBuild(url, key, username, password)
    }

    private fun parseJson(raw: String): Result<PairingConfig> {
        val map = try {
            mapAdapter.fromJson(raw)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Not an ournotes pairing QR code"))
        } ?: return Result.failure(IllegalArgumentException("Not an ournotes pairing QR code"))

        val type = map["type"]?.toString()?.trim()
        if (!type.isNullOrEmpty() && !type.equals("ournotes-pair", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Not an ournotes pairing QR code"))
        }

        val versionRaw = map["v"]
        if (versionRaw != null) {
            val versionInt = when (versionRaw) {
                is Number -> versionRaw.toInt()
                is String -> versionRaw.trim().toIntOrNull()
                else -> null
            }
            if (versionInt != 1) {
                return Result.failure(IllegalArgumentException("Unsupported pairing version: $versionRaw"))
            }
        }

        val url = (map["url"] ?: map["baseUrl"] ?: map["syncBaseUrl"])?.toString() ?: ""
        val key = (map["key"] ?: map["workspaceKey"] ?: map["sharedKey"])?.toString() ?: ""
        val username = (map["username"] ?: map["user"])?.toString() ?: ""
        val password = (map["password"] ?: map["pass"])?.toString() ?: ""

        return validateAndBuild(url, key, username, password)
    }

    private fun validateAndBuild(
        rawUrl: String,
        rawKey: String,
        rawUsername: String,
        rawPassword: String
    ): Result<PairingConfig> {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pairing code is missing server URL"))
        }

        val parsedServerUri = try {
            URI(cleanUrl)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Invalid server URL in pairing code"))
        }

        val scheme = parsedServerUri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return Result.failure(IllegalArgumentException("Server URL must use http or https"))
        }

        if (parsedServerUri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Server URL is missing a valid host"))
        }

        val normalizedUrl = if (cleanUrl.startsWith(scheme, ignoreCase = true)) {
            scheme + cleanUrl.substring(scheme.length)
        } else {
            cleanUrl
        }

        val cleanKey = rawKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pairing code is missing shared key"))
        }

        return Result.success(
            PairingConfig(
                baseUrl = normalizedUrl,
                workspaceKey = cleanKey,
                username = rawUsername,
                password = rawPassword
            )
        )
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        val charset = StandardCharsets.UTF_8.name()
        for (pair in rawQuery.split("&")) {
            if (pair.isEmpty()) continue
            val parts = pair.split("=", limit = 2)
            val key = URLDecoder.decode(parts[0], charset)
            val value = if (parts.size > 1) URLDecoder.decode(parts[1], charset) else ""
            if (key.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    fun saveToPrefs(context: Context, config: PairingConfig) {
        context.getSharedPreferences("SyncPrefs", Context.MODE_PRIVATE)
            .edit()
            .putString("sync_base_url", config.baseUrl)
            .putString("sync_workspace_key", config.workspaceKey)
            .putString("sync_username", config.username)
            .putString("sync_password", config.password)
            .apply()
    }
}
