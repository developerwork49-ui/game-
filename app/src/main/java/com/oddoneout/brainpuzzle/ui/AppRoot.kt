package com.oddoneout.brainpuzzle.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.ads.Ads
import com.oddoneout.brainpuzzle.ui.components.GameBackground
import com.oddoneout.brainpuzzle.ui.play.PlayScreen
import com.oddoneout.brainpuzzle.ui.play.TimeAttackScreen

/** Screen routes, encoded as strings so the back stack survives process death. */
object Routes {
    const val HOME = "home"
    const val CHAPTERS = "chapters"
    const val TIME_ATTACK = "timeattack"
    const val SETTINGS = "settings"
    fun chapter(packId: String) = "chapter/$packId"
    fun play(levelId: String) = "play/$levelId"
}

private val stackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
)

/**
 * Root of the UI: the current screen on top, and the fixed advertising slot
 * at the bottom (one ad view for the whole app, so switching screens does not
 * trigger new ad requests or move content around).
 */
@Composable
fun AppRoot(showAds: Boolean = true) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    val stack = rememberSaveable(saver = stackSaver) { mutableListOf(Routes.HOME).toMutableStateList() }
    var showHelp by remember { mutableStateOf(false) }
    val route = stack.last()

    fun push(r: String) { stack.add(r) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replaceTop(r: String) { stack[stack.lastIndex] = r }
    fun reset(vararg routes: String) {
        stack.clear()
        stack.addAll(routes)
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    GameBackground {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                AnimatedContent(
                    targetState = route,
                    contentKey = { it.substringBefore('/') + if (it.startsWith("play/")) "" else it },
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screens",
                ) { r ->
                    when {
                        r == Routes.HOME -> HomeScreen(
                            onPlay = { push(Routes.play(it)) },
                            onChapters = { push(Routes.CHAPTERS) },
                            onTimeAttack = { push(Routes.TIME_ATTACK) },
                            onSettings = { push(Routes.SETTINGS) },
                            onHelp = { showHelp = true },
                        )
                        r == Routes.CHAPTERS -> ChaptersScreen(
                            onBack = ::pop,
                            onChapter = { push(Routes.chapter(it)) },
                        )
                        r.startsWith("chapter/") -> ChapterLevelsScreen(
                            packId = r.removePrefix("chapter/"),
                            onBack = ::pop,
                            onLevel = { push(Routes.play(it)) },
                        )
                        r.startsWith("play/") -> {
                            val levelId = r.removePrefix("play/")
                            PlayScreen(
                                levelId = levelId,
                                onBack = ::pop,
                                onOpenLevel = { replaceTop(Routes.play(it)) },
                                onLevels = {
                                    val packId = app.catalog.level(levelId)?.packId
                                    if (packId != null) reset(Routes.HOME, Routes.CHAPTERS, Routes.chapter(packId))
                                    else reset(Routes.HOME, Routes.CHAPTERS)
                                },
                                onHome = { reset(Routes.HOME) },
                            )
                        }
                        r == Routes.TIME_ATTACK -> TimeAttackScreen(onBack = ::pop)
                        r == Routes.SETTINGS -> SettingsScreen(onBack = ::pop, onHelp = { showHelp = true })
                        else -> HomeScreen(
                            onPlay = { push(Routes.play(it)) },
                            onChapters = { push(Routes.CHAPTERS) },
                            onTimeAttack = { push(Routes.TIME_ATTACK) },
                            onSettings = { push(Routes.SETTINGS) },
                            onHelp = { showHelp = true },
                        )
                    }
                }
            }
            if (showAds) Ads.provider.Banner(Modifier.fillMaxWidth())
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }

    if (showHelp) HowToPlayDialog(onDismiss = { showHelp = false })
}
