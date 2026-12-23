package cc.dinnerparty.compose.ui.view.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.JourneyJob
import cc.dinnerparty.compose.data.repo.JourneyRepo
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.CancellationException

@Composable
internal fun JourneyGenerationPage(
    jobId: String,
    onBack: () -> Unit,
    onReady: suspend (String) -> Unit,
) {
    val owner = LocalLifecycleOwner.current
    val repo = remember { JourneyRepo() }
    var job by remember(jobId) { mutableStateOf<JourneyJob?>(null) }
    var failure by remember(jobId) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val errorLabel = stringResource(R.string.journey_job_failed)
    val currentReady by rememberUpdatedState(onReady)
    LaunchedEffect(owner, jobId, retry) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            failure = null
            try {
                val result = repo.awaitJob(jobId) { job = it }
                val draft = result.draftId
                if (result.status == "ready" && !draft.isNullOrBlank()) {
                    currentReady(draft)
                } else {
                    failure = result.error?.takeIf { it.isNotBlank() } ?: errorLabel
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failure = (error as? ApiException)?.serverMessage ?: errorLabel
            }
        }
    }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(SaltTheme.colors.background).systemBarsPadding()) {
        JourneyHeader(stringResource(R.string.journey_compose_submit), onBack)
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            if (failure == null) {
                CircularProgressIndicator(color = SaltTheme.colors.highlight)
                val status = if (job?.status == "queued") R.string.journey_queued else R.string.journey_generating
                Text(stringResource(status), color = SaltTheme.colors.text)
                Text(stringResource(R.string.journey_job_hint), color = SaltTheme.colors.subText, textAlign = TextAlign.Center)
            } else {
                Text(failure.orEmpty(), color = SaltTheme.colors.error)
                if (job?.status != "failed") JourneyButton(stringResource(R.string.journey_reload)) { retry++ }
            }
            JourneyButton(stringResource(R.string.journey_view_drafts), filled = false, onClick = onBack)
        }
    }
}
