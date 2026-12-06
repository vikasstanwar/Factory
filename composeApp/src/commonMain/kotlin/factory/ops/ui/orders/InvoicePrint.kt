package factory.ops.ui.orders

import androidx.compose.runtime.Composable

@Composable
expect fun rememberInvoicePrinter(): (title: String, html: String, plain: String) -> Unit
