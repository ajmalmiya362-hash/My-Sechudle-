package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.ScheduleDateUtils
import com.example.ui.theme.EventColorTag
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class ScannedScheduleItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val note: String = "",
    val colorKey: String = "cobalt"
)

class TimetableScanner {
    companion object {
        private const val TAG = "TimetableScanner"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_IMAGE_DIM = 1600

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val timetableSchema = Schema.obj(
        properties = mapOf(
            "entries" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Class, subject, or task title in its original language (Nepali or English)"),
                        "day" to Schema.integer(description = "Day of week integer 0-6 where 0=Sunday, 1=Monday, 2=Tuesday, 3=Wednesday, 4=Thursday, 5=Friday, 6=Saturday"),
                        "start" to Schema.string(description = "24-hour start time in HH:MM format"),
                        "end" to Schema.string(description = "24-hour end time in HH:MM format, or empty string if unknown"),
                        "note" to Schema.string(description = "Optional room number, teacher name, or brief note")
                    ),
                    optionalProperties = listOf("end", "note")
                ),
                description = "Extracted timetable schedule entries"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = timetableSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun loadDownscaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > MAX_IMAGE_DIM * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext null

        val maxSide = max(decoded.width, decoded.height)
        if (maxSide <= MAX_IMAGE_DIM) {
            decoded
        } else {
            val ratio = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        }
    }

    suspend fun scanTimetable(bitmap: Bitmap): List<ScannedScheduleItem> {
        val prompt = content {
            image(bitmap)
            text(
                "This is a photo of a weekly class, college, or work timetable (text may be in Nepali or English). " +
                    "Extract every filled schedule entry. Nepal weeks start on Sunday (0=Sunday, 1=Monday, ..., 6=Saturday). " +
                    "If the timetable is a grid with periods as rows and days as columns, create one entry per filled cell using that period's time range. " +
                    "Skip empty cells and headers. Convert 12-hour times (e.g. 1:30 PM) to 24-hour HH:MM format. " +
                    "If no timetable is visible, return {\"entries\": []}."
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) return emptyList()
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("entries") ?: return emptyList()

        val palette = EventColorTag.entries
        val titleColors = mutableMapOf<String, String>()
        val results = mutableListOf<ScannedScheduleItem>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim().take(80)
            val day = obj.optInt("day", -1)
            val rawStart = obj.optString("start").trim()
            val rawEnd = obj.optString("end").trim()
            val note = obj.optString("note").trim().take(80)

            val startMins = ScheduleDateUtils.parseTimeMinutes(rawStart)
            if (title.isEmpty() || day !in 0..6 || startMins == null) continue

            val normStart = ScheduleDateUtils.formatTime(startMins / 60, startMins % 60)
            val endMins = ScheduleDateUtils.parseTimeMinutes(rawEnd)
            val normEnd = if (endMins != null && endMins > startMins) {
                ScheduleDateUtils.formatTime(endMins / 60, endMins % 60)
            } else {
                ""
            }
            val colorKey = titleColors.getOrPut(title.lowercase()) {
                palette[titleColors.size % palette.size].key
            }

            results.add(
                ScannedScheduleItem(
                    title = title,
                    dayOfWeek = day,
                    startTime = normStart,
                    endTime = normEnd,
                    note = note,
                    colorKey = colorKey
                )
            )
        }

        return results.sortedWith(compareBy({ it.dayOfWeek }, { it.startTime }))
    }
}
