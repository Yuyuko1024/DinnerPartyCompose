package cc.dinnerparty.compose.ui.view.content

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.CheckInFix
import cc.dinnerparty.compose.api.model.CheckInReceipt
import cc.dinnerparty.compose.data.repo.CheckInDraft
import cc.dinnerparty.compose.data.repo.CheckInRepo
import cc.dinnerparty.compose.utils.decodeImage
import cc.dinnerparty.compose.utils.isGranted
import cc.dinnerparty.compose.utils.locateCheckIn
import cc.dinnerparty.compose.utils.toJpegBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal enum class CheckInStep { Idle, Photos, Permission, Locating, Sending }

internal class CheckInForm(
    private val context: Context,
    private val placeId: Long,
    private val lifecycle: Lifecycle,
) {
    private val repo = CheckInRepo()
    private var sent = false
    var draft by mutableStateOf(CheckInDraft())
        private set
    var receipt by mutableStateOf<CheckInReceipt?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var step by mutableStateOf(CheckInStep.Idle)
        private set
    val idle get() = step == CheckInStep.Idle
    val closable get() = idle || step == CheckInStep.Locating
    val done get() = receipt?.canRetry(draft.score) == false

    fun edit(
        text: String = draft.description,
        score: Int? = draft.score,
        photos: List<ByteArray> = draft.photos,
    ) {
        if (!idle || receipt != null) return
        draft = CheckInDraft(text.take(1000), score, photos.take(3))
        sent = false
        error = null
    }

    fun pickPhotos(launch: () -> Unit) {
        step = CheckInStep.Photos
        error = null
        try {
            launch()
        } catch (failure: Exception) {
            photoFailure(failure)
        }
    }

    suspend fun addPhotos(uris: List<Uri>) {
        try {
            val added = withContext(Dispatchers.IO) {
                uris.take(3 - draft.photos.size).map { uri ->
                    val jpeg = decodeImage(context, uri).toJpegBytes(1600, 83, 1024 * 1024)
                    check(jpeg.size <= 3 * 1024 * 1024)
                    jpeg
                }
            }
            step = CheckInStep.Idle
            if (added.isNotEmpty()) edit(photos = draft.photos + added)
        } catch (failure: Exception) {
            photoFailure(failure)
        }
    }

    private fun photoFailure(failure: Exception) {
        if (failure is CancellationException) throw failure
        step = CheckInStep.Idle
        error = context.getString(R.string.check_in_photo_error)
    }

    suspend fun submit(requestPermission: () -> Unit, onSuccess: () -> Unit) {
        if (!idle || done) return
        error = null
        try {
            if (sent && send(null)) {
                onSuccess()
                return
            }
            if (!Manifest.permission.ACCESS_FINE_LOCATION.isGranted(context)) {
                step = CheckInStep.Permission
                requestPermission()
                return
            }
            locateAndSend(onSuccess)
        } catch (failure: Exception) {
            submissionFailure(failure)
        }
    }

    suspend fun permissionResult(onSuccess: () -> Unit) {
        if (step != CheckInStep.Permission) return
        if (!Manifest.permission.ACCESS_FINE_LOCATION.isGranted(context)) {
            error = context.getString(R.string.check_in_permission)
            step = CheckInStep.Idle
            return
        }
        try {
            locateAndSend(onSuccess)
        } catch (failure: Exception) {
            submissionFailure(failure)
        }
    }

    private suspend fun locateAndSend(onSuccess: () -> Unit) {
        step = CheckInStep.Locating
        val fix = locateCheckIn(context)
        check(send(fix))
        onSuccess()
    }

    private suspend fun send(fix: CheckInFix?): Boolean {
        check(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        step = CheckInStep.Sending
        sent = true
        val result = repo.submit(placeId, draft, fix, receipt != null) ?: return false
        receipt = result
        error = result.ratingError
        step = CheckInStep.Idle
        return true
    }

    private fun submissionFailure(failure: Exception) {
        if (failure is CancellationException) throw failure
        error = when {
            failure is ApiException -> failure.serverMessage
            step == CheckInStep.Locating && failure is IOException -> failure.message
            else -> null
        } ?: context.getString(R.string.check_in_failed)
        step = CheckInStep.Idle
    }
}
