package com.krossovochkin.chesskt

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    return ComposeUIViewController(
        configure = { enforceStrictPlistSanityCheck = false }
    ) {
        App()
    }
}
