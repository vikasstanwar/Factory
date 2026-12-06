package factory.ops.ui.production

import androidx.compose.runtime.Composable

@Composable
expect fun ProductionImageField(image: ByteArray?, onImage: (ByteArray?) -> Unit)

@Composable
expect fun AttachedImage(image: ByteArray)
