package com.oddoneout.brainpuzzle.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.oddoneout.brainpuzzle.OddOneOutApp

/**
 * Gets (or creates) a screen's ViewModel, built from the *current* application.
 *
 * The framework's default factory caches the first Application it ever sees in
 * a static field. That's harmless on a phone (one Application per process) but
 * wires ViewModels to a stale app wherever several Applications are created in
 * one process, such as Robolectric UI tests. An explicit factory avoids it.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String, crossinline create: (OddOneOutApp) -> VM): VM {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    return viewModel(key = key, factory = viewModelFactory { initializer { create(app) } })
}
