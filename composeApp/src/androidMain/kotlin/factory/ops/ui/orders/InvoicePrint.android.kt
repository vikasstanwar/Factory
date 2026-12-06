package factory.ops.ui.orders

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private val heldViews = mutableListOf<WebView>()

@Composable
actual fun rememberInvoicePrinter(): (title: String, html: String, plain: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { title, html, _ -> printHtml(context, title, html) }
    }
}

private fun printHtml(context: Context, title: String, html: String) {
    val activity = context.findActivity() ?: return
    val webView = WebView(activity)
    heldViews += webView
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
            val manager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(title, webView.createPrintDocumentAdapter(title), PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
