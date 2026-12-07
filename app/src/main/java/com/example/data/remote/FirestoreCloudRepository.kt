package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

@Keep
data class WatchPartyRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val mediaId: String = "",
    val mediaTitle: String = "",
    val posterUrl: String = "",
    val episodeNumber: Int = 1,
    val playing: Boolean = true,
    val positionMs: Long = 0L,
    val active: Boolean = true,
    val memberUids: List<String> = emptyList()
)

@Keep
data class WatchPartyMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
)

class FirestoreCloudRepository(private val context: Context) {

    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private fun handleFirestoreError(error: Exception, operationType: OperationType, path: String?): Nothing {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val payload = """
            {
              "error": "${(error.message ?: "Erreur Firestore").replace("\"", "'")}",
              "operationType": "${operationType.name}",
              "path": "${path ?: ""}",
              "authInfo": {
                "userId": "${auth?.currentUser?.uid ?: ""}",
                "email": "${auth?.currentUser?.email ?: ""}"
              }
            }
        """.trimIndent()
        Log.e("FirestoreError", payload)
        throw IllegalStateException(
            if (error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) {
                "Permission Cloud refusée : vérifiez votre connexion Google."
            } else {
                error.localizedMessage ?: "Erreur de synchronisation Firestore"
            },
            error
        )
    }

    fun observeCloudCatalog(): Flow<List<CatalogMedia>> = callbackFlow {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val registration = db.collection("catalog")
            .whereEqualTo("visibility", "PUBLIC")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreCloudRepo", "Catalog listener warning: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val rawEpisodes = (data["episodes"] as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        ?.map { MediaEpisode.fromMap(it).toMap() }
                        .orEmpty()
                    val rawVariants = (data["variants"] as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        ?.map { com.example.data.model.VideoVariant.fromMap(it) }
                        .orEmpty()
                    CatalogMedia(
                        id = doc.id,
                        creatorId = data["creatorId"] as? String ?: "",
                        creatorName = data["creatorName"] as? String ?: "Studio Faso",
                        visibility = data["visibility"] as? String ?: "PUBLIC",
                        title = data["title"] as? String ?: "",
                        synopsis = data["synopsis"] as? String ?: "",
                        section = data["section"] as? String ?: MediaSection.FILMS.name,
                        category = data["category"] as? String ?: "Drame",
                        genres = (data["genres"] as? List<*>)?.mapNotNull { it as? String } ?: listOf("Drame"),
                        releaseYear = (data["releaseYear"] as? Number)?.toLong() ?: 2026L,
                        durationMinutes = (data["durationMinutes"] as? Number)?.toLong() ?: 90L,
                        maturityRating = data["maturityRating"] as? String ?: "+12",
                        posterUrl = data["posterUrl"] as? String ?: "",
                        backdropUrl = data["backdropUrl"] as? String ?: "",
                        videoUrl = data["videoUrl"] as? String ?: "",
                        trailerUrl = data["trailerUrl"] as? String ?: "",
                        rating = (data["rating"] as? Number)?.toDouble() ?: 8.5,
                        viewsCount = (data["viewsCount"] as? Number)?.toLong() ?: 0L,
                        downloadsCount = (data["downloadsCount"] as? Number)?.toLong() ?: 0L,
                        featured = data["featured"] as? Boolean ?: false,
                        variants = rawVariants,
                        episodes = rawEpisodes,
                        collectionTag = data["collectionTag"] as? String ?: "",
                        bundledOnly = false
                    )
                }
                trySend(list)
            }

        awaitClose { registration.remove() }
    }

    suspend fun ensureUserDocument(uid: String, account: UserAccount, email: String?) {
        val path = "users/$uid"
        try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanName = account.displayName.trim().ifBlank { "Cinéphile Faso" }.take(60)
            val role = account.roleEnum().name
            val studio = account.cinemaName.trim().take(80)
            val genres = account.favoriteGenres.take(10)
            if (!snap.exists()) {
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "accountRole" to role,
                    "cinemaName" to studio,
                    "subscriptionPlan" to "FREE",
                    "subscriptionStatus" to "ACTIVE",
                    "paymentMethod" to "NONE",
                    "favoriteGenres" to genres,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    payload["email"] = email.take(120)
                }
                docRef.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "displayName" to cleanName,
                    "accountRole" to role,
                    "cinemaName" to studio,
                    "favoriteGenres" to genres,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    updates["email"] = email.take(120)
                }
                docRef.update(updates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun publishCatalogMedia(uid: String, media: CatalogMedia) {
        val cleanId = media.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "media_${System.currentTimeMillis()}" }
        val path = "catalog/$cleanId"
        try {
            val docRef = db.collection("catalog").document(cleanId)
            val existingSnap = docRef.get().await()
            val safeTitle = media.title.trim().let { if (it.length < 2) "Titre Faso" else it }.take(120)
            val safeSynopsis = media.synopsis.trim().let { if (it.length < 10) "$it • Faso.cinema" else it }.take(1200)
            val safeGenres = media.genres.ifEmpty { listOf(media.category.ifBlank { "Drame" }) }.take(8)
            val safeEpisodes = media.episodes.take(100)
            val safeVariants = media.variants.take(10).map { it.toMap() }
            val safeVideoUrl = media.videoUrl.trim()
                .ifBlank { "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4" }
                .take(500)
            if (!existingSnap.exists()) {
                val createPayload = hashMapOf<String, Any>(
                    "creatorId" to uid,
                    "creatorName" to media.creatorName.trim().ifBlank { "Studio Faso" }.take(80),
                    "visibility" to "PUBLIC",
                    "title" to safeTitle,
                    "synopsis" to safeSynopsis,
                    "section" to media.sectionEnum().name,
                    "category" to media.category.trim().ifBlank { "Drame" }.take(50),
                    "genres" to safeGenres,
                    "releaseYear" to media.releaseYear.coerceIn(1950L, 2035L),
                    "durationMinutes" to media.durationMinutes.coerceIn(1L, 600L),
                    "maturityRating" to media.maturityRating.ifBlank { "+12" },
                    "posterUrl" to media.posterUrl.take(500),
                    "backdropUrl" to media.backdropUrl.ifBlank { media.posterUrl }.take(500),
                    "videoUrl" to safeVideoUrl,
                    "trailerUrl" to media.trailerUrl.take(500),
                    "requiredPlan" to "FREE",
                    "collectionTag" to media.collectionTag.take(60),
                    "rating" to media.rating.coerceIn(0.0, 10.0),
                    "viewsCount" to 0L,
                    "downloadsCount" to 0L,
                    "featured" to media.featured,
                    "variants" to safeVariants,
                    "episodes" to safeEpisodes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val ownerUid = existingSnap.getString("creatorId").orEmpty()
                if (ownerUid != uid) {
                    throw IllegalStateException("Vous ne pouvez modifier que vos propres publications Cloud.")
                }
                val updatePayload = hashMapOf<String, Any>(
                    "creatorName" to media.creatorName.trim().ifBlank { "Studio Faso" }.take(80),
                    "title" to safeTitle,
                    "synopsis" to safeSynopsis,
                    "section" to media.sectionEnum().name,
                    "category" to media.category.trim().ifBlank { "Drame" }.take(50),
                    "genres" to safeGenres,
                    "releaseYear" to media.releaseYear.coerceIn(1950L, 2035L),
                    "durationMinutes" to media.durationMinutes.coerceIn(1L, 600L),
                    "maturityRating" to media.maturityRating.ifBlank { "+12" },
                    "posterUrl" to media.posterUrl.take(500),
                    "backdropUrl" to media.backdropUrl.ifBlank { media.posterUrl }.take(500),
                    "videoUrl" to safeVideoUrl,
                    "trailerUrl" to media.trailerUrl.take(500),
                    "requiredPlan" to "FREE",
                    "collectionTag" to media.collectionTag.take(60),
                    "featured" to media.featured,
                    "variants" to safeVariants,
                    "episodes" to safeEpisodes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun deleteCloudCatalogMedia(mediaId: String) {
        val path = "catalog/$mediaId"
        try {
            db.collection("catalog").document(mediaId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun createWatchPartyRoom(
        hostUid: String,
        hostName: String,
        media: CatalogMedia,
        episodeNumber: Int
    ): WatchPartyRoom {
        val codeSuffix = Random.nextInt(1000, 9999)
        val roomCode = "FASO-$codeSuffix"
        val roomId = "wp_${System.currentTimeMillis()}_$codeSuffix"
        val path = "watchParties/$roomId"
        try {
            val cleanHostName = hostName.trim().ifBlank { "Hôte" }.take(60)
            val payload = hashMapOf<String, Any>(
                "roomCode" to roomCode,
                "hostUid" to hostUid,
                "hostName" to cleanHostName,
                "mediaId" to media.id,
                "mediaTitle" to media.title.trim().take(120),
                "posterUrl" to media.posterUrl.take(500),
                "episodeNumber" to episodeNumber.coerceIn(1, 5000),
                "playing" to true,
                "positionMs" to 0L,
                "active" to true,
                "memberUids" to listOf(hostUid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("watchParties").document(roomId).set(payload).await()
            return WatchPartyRoom(
                id = roomId,
                roomCode = roomCode,
                hostUid = hostUid,
                hostName = cleanHostName,
                mediaId = media.id,
                mediaTitle = media.title.trim().take(120),
                posterUrl = media.posterUrl.take(500),
                episodeNumber = episodeNumber.coerceIn(1, 5000),
                playing = true,
                positionMs = 0L,
                active = true,
                memberUids = listOf(hostUid)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun joinWatchPartyRoom(uid: String, rawCode: String): WatchPartyRoom {
        val cleaned = rawCode.trim().uppercase()
        val path = "watchParties"
        try {
            val querySnap = db.collection("watchParties")
                .whereEqualTo("roomCode", cleaned)
                .whereEqualTo("active", true)
                .limit(1)
                .get()
                .await()
            val doc = querySnap.documents.firstOrNull()
                ?: throw IllegalStateException("Salon introuvable ou terminé pour le code « $cleaned »")
            val currentMembers = (doc.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val updatedMembers = if (uid in currentMembers) currentMembers else (currentMembers + uid).take(50)
            if (uid !in currentMembers) {
                doc.reference.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            return doc.toWatchPartyRoom(updatedMembers)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is IllegalStateException && e.message?.contains("Salon introuvable") == true) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    fun observeWatchPartyRoom(roomId: String): Flow<WatchPartyRoom?> = callbackFlow {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentUser == null || roomId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = db.collection("watchParties").document(roomId)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null || !snap.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val members = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                trySend(snap.toWatchPartyRoom(members))
            }
        awaitClose { reg.remove() }
    }

    suspend fun syncWatchPartyPlayback(
        roomId: String,
        playing: Boolean,
        positionMs: Long,
        episodeNumber: Int
    ) {
        val path = "watchParties/$roomId"
        try {
            db.collection("watchParties").document(roomId).update(
                mapOf(
                    "playing" to playing,
                    "positionMs" to positionMs.coerceIn(0L, 86_400_000L),
                    "episodeNumber" to episodeNumber.coerceIn(1, 5000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirestoreCloudRepo", "WatchParty sync error on $path: ${e.message}")
        }
    }

    suspend fun endWatchPartyRoom(roomId: String) {
        val path = "watchParties/$roomId"
        try {
            db.collection("watchParties").document(roomId).update(
                mapOf(
                    "active" to false,
                    "playing" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirestoreCloudRepo", "End WatchParty error on $path: ${e.message}")
        }
    }

    fun observeWatchPartyMessages(roomId: String, currentUid: String): Flow<List<WatchPartyMessage>> = callbackFlow {
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (user == null || roomId.isBlank() || currentUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("watchParties").document(roomId)
            .collection("messages")
            .whereArrayContains("memberUids", currentUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w("FirestoreCloudRepo", "WatchParty messages warning: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val messages = snap?.documents.orEmpty().map { doc ->
                    WatchPartyMessage(
                        id = doc.id,
                        roomId = doc.getString("roomId") ?: roomId,
                        senderUid = doc.getString("senderUid") ?: "",
                        senderName = doc.getString("senderName") ?: "Cinéphile",
                        text = doc.getString("text") ?: "",
                        memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    )
                }.sortedBy { it.createdAtMillis }
                trySend(messages)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendWatchPartyMessage(
        roomId: String,
        senderUid: String,
        senderName: String,
        text: String,
        memberUids: List<String>
    ) {
        val cleanedText = text.trim().take(400)
        if (cleanedText.isEmpty()) return
        val msgId = "msg_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}"
        val path = "watchParties/$roomId/messages/$msgId"
        try {
            val safeMembers = (memberUids + senderUid).distinct().take(50)
            db.collection("watchParties").document(roomId)
                .collection("messages").document(msgId)
                .set(
                    mapOf(
                        "roomId" to roomId,
                        "senderUid" to senderUid,
                        "senderName" to senderName.trim().ifBlank { "Cinéphile" }.take(60),
                        "text" to cleanedText,
                        "memberUids" to safeMembers,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toWatchPartyRoom(members: List<String>): WatchPartyRoom {
        return WatchPartyRoom(
            id = id,
            roomCode = getString("roomCode") ?: "",
            hostUid = getString("hostUid") ?: "",
            hostName = getString("hostName") ?: "Hôte",
            mediaId = getString("mediaId") ?: "",
            mediaTitle = getString("mediaTitle") ?: "",
            posterUrl = getString("posterUrl") ?: "",
            episodeNumber = (getLong("episodeNumber") ?: 1L).toInt(),
            playing = getBoolean("playing") ?: false,
            positionMs = getLong("positionMs") ?: 0L,
            active = getBoolean("active") ?: true,
            memberUids = members
        )
    }
}
