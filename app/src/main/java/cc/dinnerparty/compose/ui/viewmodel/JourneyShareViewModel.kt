package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.ShareOptions
import cc.dinnerparty.compose.data.journey.*
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.data.repo.ShareDraftRepo
import com.google.gson.JsonParseException
import kotlinx.coroutines.*

internal class JourneyShareViewModel(
    private val app: Application,
    userId: String?,
    private val entryId: String,
) : AndroidViewModel(app) {
    private val repo = JourneyRepo()
    private val renderer = ShareRenderer(app, repo, entryId)
    private val localRepo = ShareDraftRepo(app, userId, entryId)
    private var saveJob: Job? = null
    private var drawing: Job? = null
    private var range = ""
    var draft by mutableStateOf(ShareDraft(ShareOptions()))
        private set
    var visited by mutableStateOf(emptyMap<String, String>())
        private set
    var privatePhotos by mutableStateOf(emptySet<String>())
        private set
    var revision by mutableIntStateOf(0)
        private set
    var mapAllowed by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var generating by mutableStateOf(false)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    var images by mutableStateOf(emptyList<ShareImage>())
        private set
    var rendering by mutableStateOf(false)
        private set
    var renderError by mutableStateOf<String?>(null)
        private set

    init {
        load()
        viewModelScope.launch {
            try {
                mapAllowed = repo.capabilities().mapExport
                if (mapAllowed && draft.design.basemap) redraw()
            } catch (error: java.io.IOException) {
                android.util.Log.w("JourneyShare", "Map capability unavailable", error)
            }
        }
    }

    fun load() = perform {
        val entry = repo.entry(entryId)
        visited = entry.visitedStops()
        val published = entry.document.array("public_media_ids").map { it.asString }.toSet()
        privatePhotos = entry.document.array("stops").map { it.asJsonObject }
            .filter { stop -> stop.stopMediaIds().any { it !in published || entry.visibility != JourneyDoc.Public } }
            .map { it.str("id") }.toSet()
        val local = try {
            withContext(Dispatchers.IO) { localRepo.read() }
        } catch (error: JsonParseException) {
            failure = app.getString(R.string.share_local_error)
            null
        }
        revision = entry.revision
        draft = local?.restrictTo(visited.keys) ?: ShareDraft(ShareOptions(ids = visited.keys.toList()))
    }

    fun change(next: ShareDraft) {
        if (busy) return
        val old = draft
        draft = next
        if (next.design != old.design || next.blocked(revision) != old.blocked(revision)) redraw()
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            localRepo.save(draft)
        }
    }

    fun generate() = perform {
        generating = true
        val options = draft.options
        check(options.ids.isNotEmpty() && visited.keys.containsAll(options.ids))
        val result = repo.share(entryId, options.copy(revision = revision))
        check(result.revision == revision && result.options.ids.toSet() == options.ids.toSet())
        check(result.cover.stops.map { it.id }.toSet() == options.ids.toSet())
        check(result.options.notes == options.notes && result.options.expenses == options.expenses)
        draft = ShareDraft(result.options, result, result.text, draft.design.reset())
        localRepo.save(draft)
        redraw()
    }

    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = null
        viewModelScope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failure = (error as? ApiException)?.serverMessage ?: app.getString(R.string.share_error)
                if (error is ApiException && error.httpCode == 409) {
                    revision = 0
                    images = emptyList()
                }
            } finally {
                generating = false
                busy = false
            }
        }
    }

    fun redraw(date: String = range) {
        range = date
        drawing?.cancel()
        images = emptyList()
        rendering = false
        renderError = null
        val source = draft.result ?: return
        if (draft.blocked(revision) || date.isEmpty()) return
        val design = draft.design.copy(basemap = mapAllowed && draft.design.basemap)
        rendering = true
        drawing = viewModelScope.launch {
            try {
                delay(250)
                images = withContext(Dispatchers.IO) { renderer.render(source, design, date) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                renderError = (error as? ApiException)?.serverMessage ?: app.getString(
                    if (error is java.io.IOException) R.string.share_photo_error else R.string.share_failed
                )
            } finally {
                if (isActive) rendering = false
            }
        }
    }

    override fun onCleared() {
        if (saveJob != null) localRepo.save(draft)
        drawing?.invokeOnCompletion { renderer.close() } ?: renderer.close()
        super.onCleared()
    }
}
