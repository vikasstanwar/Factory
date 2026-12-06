package factory.ops.ui.orders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIPrintInteractionController
import platform.UIKit.UISimpleTextPrintFormatter

@Composable
actual fun rememberInvoicePrinter(): (title: String, html: String, plain: String) -> Unit {
    return remember {
        { _, _, plain ->
            val controller = UIPrintInteractionController.sharedPrintController()
            controller.printFormatter = UISimpleTextPrintFormatter(plain)
            controller.presentAnimated(true, completionHandler = null)
        }
    }
}
