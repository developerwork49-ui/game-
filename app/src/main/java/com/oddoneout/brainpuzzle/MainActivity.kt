package com.oddoneout.brainpuzzle

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.oddoneout.brainpuzzle.ads.Ads
import com.oddoneout.brainpuzzle.ui.AppRoot
import com.oddoneout.brainpuzzle.ui.theme.OddOneOutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            OddOneOutTheme {
                AppRoot()
            }
        }
        // Consent check + SDK start happen asynchronously; the game never waits for ads.
        Ads.provider.initialize(this)
    }
}
