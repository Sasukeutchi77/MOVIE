package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class MuxAssetSummary(
    val assetId: String,
    val playbackId: String,
    val hlsUrl: String,
    val thumbnailUrl: String,
    val durationMinutes: Int,
    val status: String,
    val createdLabel: String
)

class MuxApiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    fun isConfigured(): Boolean {
        val id = BuildConfig.MUX_TOKEN_ID.trim()
        val secret = BuildConfig.MUX_TOKEN_SECRET.trim()
        return id.isNotEmpty() &&
            secret.isNotEmpty() &&
            !id.startsWith("MY_MUX_") &&
            !secret.startsWith("MY_MUX_")
    }

    private fun authHeader(): String {
        return Credentials.basic(BuildConfig.MUX_TOKEN_ID.trim(), BuildConfig.MUX_TOKEN_SECRET.trim())
    }

    suspend fun fetchReadyAssets(limit: Int = 25): Result<List<MuxAssetSummary>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("Configurez MUX_TOKEN_ID et MUX_TOKEN_SECRET dans le panneau Secrets d'AI Studio.")
            )
        }
        try {
            val request = Request.Builder()
                .url("https://api.mux.com/video/v1/assets?limit=$limit")
                .addHeader("Authorization", authHeader())
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Erreur Mux API (${response.code}) : vérifiez vos identifiants Mux.")
                    )
                }
                val root = JSONObject(rawBody)
                val dataArray = root.optJSONArray("data") ?: JSONArray()
                val assets = mutableListOf<MuxAssetSummary>()
                for (i in 0 until dataArray.length()) {
                    val obj = dataArray.optJSONObject(i) ?: continue
                    val summary = parseAssetObject(obj) ?: continue
                    if (summary.status == "ready") {
                        assets.add(summary)
                    }
                }
                Result.success(assets)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadVideoToMux(
        context: Context,
        videoUri: Uri,
        onStageProgress: (label: String, progress: Float?) -> Unit
    ): Result<MuxAssetSummary> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("Configurez MUX_TOKEN_ID et MUX_TOKEN_SECRET dans le panneau Secrets d'AI Studio.")
            )
        }

        try {
            onStageProgress("Création de l'upload sécurisé Mux...", 0.05f)
            val payload = JSONObject().apply {
                put("cors_origin", "*")
                put(
                    "new_asset_settings",
                    JSONObject().apply {
                        put("playback_policies", JSONArray().put("public"))
                        put(
                            "static_renditions",
                            JSONArray().put(JSONObject().put("resolution", "highest"))
                        )
                    }
                )
            }

            val createUploadReq = Request.Builder()
                .url("https://api.mux.com/video/v1/uploads")
                .addHeader("Authorization", authHeader())
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val (uploadId, uploadUrl) = client.newCall(createUploadReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Impossible d'initialiser l'upload Mux (${resp.code}).")
                }
                val data = JSONObject(body).getJSONObject("data")
                data.getString("id") to data.getString("url")
            }

            val contentLength = queryFileSize(context, videoUri)
            val mimeType = context.contentResolver.getType(videoUri) ?: "video/mp4"

            onStageProgress("Envoi de la vidéo vers Mux...", 0.1f)

            val streamingBody = object : RequestBody() {
                override fun contentType() = mimeType.toMediaType()
                override fun contentLength(): Long = contentLength

                override fun writeTo(sink: BufferedSink) {
                    val input = context.contentResolver.openInputStream(videoUri)
                        ?: throw IOException("Impossible de lire la vidéo sélectionnée.")
                    input.use { stream ->
                        val buffer = ByteArray(64 * 1024)
                        var uploaded = 0L
                        var read: Int
                        var lastUiUpdate = 0L
                        while (stream.read(buffer).also { read = it } != -1) {
                            sink.write(buffer, 0, read)
                            uploaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate > 200L && contentLength > 0L) {
                                lastUiUpdate = now
                                val fraction = (uploaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                val mapped = 0.1f + (fraction * 0.72f)
                                val pct = (fraction * 100f).roundToInt()
                                onStageProgress("Envoi vers Mux ($pct%)...", mapped)
                            }
                        }
                    }
                }
            }

            val putReq = Request.Builder()
                .url(uploadUrl)
                .put(streamingBody)
                .build()

            client.newCall(putReq).execute().use { putResp ->
                if (!putResp.isSuccessful) {
                    throw IllegalStateException("Échec de l'envoi vidéo vers Mux (${putResp.code}).")
                }
            }

            onStageProgress("Traitement et encodage HLS sur Mux...", 0.86f)

            var assetId: String? = null
            repeat(30) {
                val uploadCheckReq = Request.Builder()
                    .url("https://api.mux.com/video/v1/uploads/$uploadId")
                    .addHeader("Authorization", authHeader())
                    .get()
                    .build()
                client.newCall(uploadCheckReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                        val candidateId = data?.optString("asset_id").orEmpty()
                        if (candidateId.isNotBlank()) {
                            assetId = candidateId
                        }
                    }
                }
                if (assetId != null) return@repeat
                delay(1800L)
            }

            val resolvedAssetId = assetId
                ?: throw IllegalStateException("Mux met plus de temps que prévu à créer l'asset. Vérifiez dans « Mes vidéos Mux ».")

            var readySummary: MuxAssetSummary? = null
            repeat(40) {
                val assetReq = Request.Builder()
                    .url("https://api.mux.com/video/v1/assets/$resolvedAssetId")
                    .addHeader("Authorization", authHeader())
                    .get()
                    .build()
                client.newCall(assetReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                        if (data != null) {
                            val summary = parseAssetObject(data)
                            when (summary?.status) {
                                "ready" -> readySummary = summary
                                "errored" -> throw IllegalStateException("Mux n'a pas pu encoder cette vidéo.")
                            }
                        }
                    }
                }
                if (readySummary != null) return@repeat
                delay(2000L)
            }

            val finalAsset = readySummary
                ?: throw IllegalStateException("Encodage Mux toujours en cours. Retrouvez la vidéo dans « Mes vidéos Mux » dans un instant.")

            onStageProgress("Vidéo prête sur Mux !", 1f)
            Result.success(finalAsset)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseAssetObject(obj: JSONObject): MuxAssetSummary? {
        val assetId = obj.optString("id")
        if (assetId.isBlank()) return null
        val status = obj.optString("status", "preparing")
        val playbackIds = obj.optJSONArray("playback_ids") ?: return null
        var publicPlaybackId: String? = null
        for (i in 0 until playbackIds.length()) {
            val pidObj = playbackIds.optJSONObject(i) ?: continue
            if (pidObj.optString("policy") == "public" || publicPlaybackId == null) {
                val pid = pidObj.optString("id")
                if (pid.isNotBlank()) publicPlaybackId = pid
            }
        }
        val playbackId = publicPlaybackId ?: return null
        val durationSec = obj.optDouble("duration", 60.0)
        val durationMin = (durationSec / 60.0).roundToInt().coerceAtLeast(1)
        val createdAt = obj.optString("created_at", "")
        return MuxAssetSummary(
            assetId = assetId,
            playbackId = playbackId,
            hlsUrl = "https://stream.mux.com/$playbackId.m3u8",
            thumbnailUrl = "https://image.mux.com/$playbackId/thumbnail.jpg?time=2&width=960",
            durationMinutes = durationMin,
            status = status,
            createdLabel = createdAt
        )
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                } else -1L
            } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }
}
