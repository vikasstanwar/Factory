package factory.ops

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import factory.ops.data.AppGraph
import factory.ops.data.DriverFactory
import factory.ops.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = AppGraph(DriverFactory(applicationContext).createDriver())
        graph.bootstrap()
        setContent { App(graph) }
    }
}
