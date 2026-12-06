package factory.ops.ui.production

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.InkMuted
import org.jetbrains.compose.resources.stringResource
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

@Composable
actual fun ProductionImageField(image: ByteArray?, onImage: (ByteArray?) -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
        onImage(jpeg(raw))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.action_attach_image),
            style = FactoryType.section.copy(color = Action),
            modifier = Modifier.clickable { launcher.launch("image/*") }.heightIn(min = 48.dp),
        )
        if (image != null) {
            val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size)
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(96.dp))
            }
            Text(
                stringResource(Res.string.action_remove_image),
                style = FactoryType.meta.copy(color = InkMuted),
                modifier = Modifier.clickable { onImage(null) }.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
actual fun AttachedImage(image: ByteArray) {
    val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size) ?: return
    Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(96.dp))
}

private fun jpeg(raw: ByteArray): ByteArray {
    val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return raw
    val longest = max(bitmap.width, bitmap.height).toFloat()
    val scale = min(1f, 1280f / longest)
    val sized = if (scale < 1f) {
        Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    } else {
        bitmap
    }
    val out = ByteArrayOutputStream()
    sized.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return out.toByteArray()
}
