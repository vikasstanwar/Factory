package factory.ops

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import factory.ops.data.AppGraph
import factory.ops.data.DriverFactory
import factory.ops.ui.App

class MainActivity : ComponentActivity() {
    private var drivers: DriverFactory? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val opened = DriverFactory(applicationContext)
        drivers = opened
        val graph = AppGraph(opened.createDriver())
        graph.bootstrap()
        opened.whenRemoteApplied {
            Handler(Looper.getMainLooper()).post { graph.noteRemoteApplied() }
        }
        setContent { App(graph) }
    }

    override fun onResume() {
        super.onResume()
        drivers?.nudge()
    }
}
