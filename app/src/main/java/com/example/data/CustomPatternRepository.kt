package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CustomPatternRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private fun patternsCollection(userId: String) =
        db.collection("users").document(userId).collection("custom_patterns")

    private fun requireAuthenticatedUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to save custom light patterns.")
    }

    fun observePatterns(userId: String): Flow<List<CustomLightPattern>> {
        return patternsCollection(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(
                            CustomLightPattern::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.GET, doc.reference.path)
                        null
                    }
                }
            }
    }

    suspend fun createPattern(
        name: String,
        durationMs: Long,
        loopPlayback: Boolean,
        tempoMultiplier: Double,
        pulses: List<LightPulseEvent>
    ): Result<String> {
        var targetPath: String? = null
        return try {
            val uid = requireAuthenticatedUid()
            val cleanName = name.trim().take(CustomLightPattern.MAX_NAME_LENGTH)
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter a pattern name before saving."))
            }
            val sanitizedPulses = sanitizePulses(pulses)
            if (sanitizedPulses.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Record at least one light pulse before saving.")
                )
            }
            val sanitizedDuration = computeValidDuration(durationMs, sanitizedPulses)
            val sanitizedTempo = tempoMultiplier.coerceIn(
                CustomLightPattern.MIN_TEMPO,
                CustomLightPattern.MAX_TEMPO
            )

            val docRef = patternsCollection(uid).document()
            targetPath = docRef.path

            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "durationMs" to sanitizedDuration,
                "loopPlayback" to loopPlayback,
                "tempoMultiplier" to sanitizedTempo,
                "pulses" to sanitizedPulses.map { it.toFirestoreMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun updatePattern(
        patternId: String,
        name: String,
        durationMs: Long,
        loopPlayback: Boolean,
        tempoMultiplier: Double,
        pulses: List<LightPulseEvent>
    ): Result<Unit> {
        var targetPath: String? = null
        return try {
            val uid = requireAuthenticatedUid()
            if (patternId.isBlank()) {
                return Result.failure(IllegalArgumentException("Invalid pattern ID."))
            }
            val cleanName = name.trim().take(CustomLightPattern.MAX_NAME_LENGTH)
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter a pattern name before saving."))
            }
            val sanitizedPulses = sanitizePulses(pulses)
            if (sanitizedPulses.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Record at least one light pulse before saving.")
                )
            }
            val sanitizedDuration = computeValidDuration(durationMs, sanitizedPulses)
            val sanitizedTempo = tempoMultiplier.coerceIn(
                CustomLightPattern.MIN_TEMPO,
                CustomLightPattern.MAX_TEMPO
            )

            val docRef = patternsCollection(uid).document(patternId)
            targetPath = docRef.path

            // Partial update preserving immutable userId and createdAt
            val updates = hashMapOf<String, Any>(
                "name" to cleanName,
                "durationMs" to sanitizedDuration,
                "loopPlayback" to loopPlayback,
                "tempoMultiplier" to sanitizedTempo,
                "pulses" to sanitizedPulses.map { it.toFirestoreMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun deletePattern(patternId: String): Result<Unit> {
        var targetPath: String? = null
        return try {
            val uid = requireAuthenticatedUid()
            if (patternId.isBlank()) {
                return Result.failure(IllegalArgumentException("Invalid pattern ID."))
            }
            val docRef = patternsCollection(uid).document(patternId)
            targetPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, targetPath)
            Result.failure(e)
        }
    }

    private fun sanitizePulses(pulses: List<LightPulseEvent>): List<LightPulseEvent> {
        return pulses
            .sortedBy { it.startMs }
            .take(CustomLightPattern.MAX_PULSES)
            .map { pulse ->
                pulse.copy(
                    startMs = pulse.startMs.coerceIn(0L, CustomLightPattern.MAX_DURATION_MS),
                    durationMs = pulse.durationMs.coerceIn(
                        CustomLightPattern.MIN_PULSE_DURATION_MS,
                        CustomLightPattern.MAX_PULSE_DURATION_MS
                    ),
                    intensity = pulse.intensity.coerceIn(0.1, 1.0),
                    style = PulseStyle.fromName(pulse.style).name
                )
            }
    }

    private fun computeValidDuration(
        requestedMs: Long,
        pulses: List<LightPulseEvent>
    ): Long {
        val lastEndMs = pulses.maxOfOrNull { it.startMs + it.durationMs } ?: requestedMs
        return maxOf(requestedMs, lastEndMs)
            .coerceIn(CustomLightPattern.MIN_DURATION_MS, CustomLightPattern.MAX_DURATION_MS)
    }
}
