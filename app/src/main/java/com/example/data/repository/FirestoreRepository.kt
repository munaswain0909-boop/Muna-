package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChartDrawingEntity
import com.example.data.model.DrawingObject
import com.example.data.model.PaperTradeEntity
import com.example.data.model.PriceAlertEntity
import com.example.data.model.TradeIdeaEntity
import com.example.data.model.UserProfile
import com.example.data.model.WatchlistItemEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync cloud data.")

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, uid, OperationType.GET, path) }
        )
    }

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifEmpty { "Apex Trader" }.take(60)
                val rawHandle = (email?.substringBefore("@") ?: safeName)
                    .lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9_]"), "")
                    .take(24)
                    .ifEmpty { "trader_${uid.take(6)}" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to rawHandle,
                    "bio" to "Institutional Orderflow & SMC",
                    "themePreset" to "OLED_BLACK",
                    "virtualBalance" to 100000.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVirtualBalance(newBalance: Double): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "virtualBalance" to newBalance.coerceIn(0.0, 100_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeDrawings(): Flow<List<ChartDrawingEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/drawings"
        emitAll(
            db.collection("users").document(uid).collection("drawings")
                .snapshots()
                .map { snap -> snap.toObjects(ChartDrawingEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun saveDrawing(drawing: DrawingObject): Result<String> {
        var path = "users/unknown/drawings"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("drawings")
            val docRef = if (drawing.id.matches(Regex("^[a-zA-Z0-9_\\-]{1,120}$"))) {
                col.document(drawing.id)
            } else {
                col.document()
            }
            path = docRef.path
            val payload = mapOf(
                "symbol" to drawing.symbol.take(40),
                "toolType" to drawing.toolType.take(60),
                "category" to drawing.category.take(40),
                "label" to drawing.label.take(80),
                "colorHex" to drawing.colorHex.take(12),
                "p1Time" to drawing.p1Time,
                "p1Price" to drawing.p1Price,
                "p2Time" to drawing.p2Time,
                "p2Price" to drawing.p2Price,
                "showMidline" to drawing.showMidline,
                "locked" to drawing.locked,
                "visible" to drawing.visible,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDrawing(drawingId: String): Result<Unit> {
        var path = "users/unknown/drawings/$drawingId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("drawings").document(drawingId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTrades(): Flow<List<PaperTradeEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/trades"
        emitAll(
            db.collection("users").document(uid).collection("trades")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaperTradeEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun openPaperTrade(
        symbol: String,
        side: String,
        entryPrice: Double,
        quantity: Double,
        leverage: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        notes: String = ""
    ): Result<String> {
        var path = "users/unknown/trades"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("trades").document()
            path = docRef.path
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val payload = mapOf(
                "symbol" to symbol.take(40),
                "side" to side,
                "status" to "OPEN",
                "entryPrice" to entryPrice,
                "stopLoss" to stopLoss,
                "takeProfit" to takeProfit,
                "quantity" to quantity,
                "leverage" to leverage.coerceIn(1.0, 200.0),
                "realizedPnl" to 0.0,
                "dayKey" to dayKey,
                "notes" to notes.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun closePaperTrade(
        tradeId: String,
        exitPrice: Double,
        realizedPnl: Double
    ): Result<Unit> {
        var path = "users/unknown/trades/$tradeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("trades").document(tradeId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to "CLOSED",
                    "exitPrice" to exitPrice,
                    "realizedPnl" to realizedPnl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAlerts(): Flow<List<PriceAlertEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/alerts"
        emitAll(
            db.collection("users").document(uid).collection("alerts")
                .snapshots()
                .map { snap -> snap.toObjects(PriceAlertEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun createAlert(symbol: String, condition: String, targetPrice: Double, note: String): Result<Unit> {
        var path = "users/unknown/alerts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document()
            path = docRef.path
            val payload = mapOf(
                "symbol" to symbol.take(40),
                "condition" to condition,
                "targetPrice" to targetPrice,
                "note" to note.take(160),
                "active" to true,
                "triggered" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Unit> {
        var path = "users/unknown/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observePublicIdeas(): Flow<List<TradeIdeaEntity>> = flow {
        val uid = requireUserId()
        val path = "ideas"
        emitAll(
            db.collection("ideas")
                .whereEqualTo("visibility", "public")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TradeIdeaEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun publishIdea(
        authorName: String,
        authorHandle: String,
        symbol: String,
        timeframe: String,
        bias: String,
        entryPrice: Double,
        targetPrice: Double,
        stopLoss: Double,
        thesis: String
    ): Result<Unit> {
        var path = "ideas"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("ideas").document()
            path = docRef.path
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifEmpty { "Trader" }.take(60),
                "authorHandle" to authorHandle.trim().ifEmpty { "trader" }.take(32),
                "visibility" to "public",
                "symbol" to symbol.take(40),
                "timeframe" to timeframe.take(16),
                "bias" to bias,
                "entryPrice" to entryPrice,
                "targetPrice" to targetPrice,
                "stopLoss" to stopLoss,
                "thesis" to thesis.trim().take(600),
                "likesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun likeIdea(ideaId: String): Result<Unit> {
        var path = "ideas/$ideaId"
        return try {
            requireUserId()
            val docRef = db.collection("ideas").document(ideaId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "likesCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomWatchlistItem(item: WatchlistItemEntity): Result<Unit> {
        var path = "users/unknown/watchlist"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("watchlist").document()
            path = docRef.path
            val payload = mapOf(
                "symbol" to item.symbol.take(40),
                "displayName" to item.displayName.take(60),
                "category" to item.category,
                "formula" to item.formula.take(120),
                "sortOrder" to item.sortOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
