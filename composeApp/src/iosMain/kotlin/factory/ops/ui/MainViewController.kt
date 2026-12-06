package factory.ops.ui

import androidx.compose.ui.window.ComposeUIViewController
import factory.ops.data.AppGraph
import factory.ops.data.DriverFactory

fun MainViewController(): platform.UIKit.UIViewController {
    val graph = AppGraph(DriverFactory().createDriver())
    graph.bootstrap()
    return ComposeUIViewController { App(graph) }
}
