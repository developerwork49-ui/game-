package com.oddoneout.brainpuzzle

import android.app.Application
import com.oddoneout.brainpuzzle.audio.SoundPlayer
import com.oddoneout.brainpuzzle.content.ContentCatalog
import com.oddoneout.brainpuzzle.content.ContentRepository
import com.oddoneout.brainpuzzle.data.ProgressStore
import com.oddoneout.brainpuzzle.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application-wide singletons. The app is small enough that a hand-written
 * container is clearer (and lighter) than a DI framework.
 */
class OddOneOutApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val contentRepository by lazy { ContentRepository(this) }

    /** Loaded once per process; content updates apply on the next launch. */
    val catalog: ContentCatalog by lazy { contentRepository.load() }

    val progressStore by lazy { ProgressStore(this) }
    val settingsStore by lazy { SettingsStore(this) }
    val sounds by lazy { SoundPlayer(this, settingsStore) }

    override fun onCreate() {
        super.onCreate()
        val manifestUrl = BuildConfig.CONTENT_MANIFEST_URL
        if (manifestUrl.isNotBlank()) {
            appScope.launch(Dispatchers.IO) { contentRepository.refreshRemote(manifestUrl, catalog) }
        }
    }
}
