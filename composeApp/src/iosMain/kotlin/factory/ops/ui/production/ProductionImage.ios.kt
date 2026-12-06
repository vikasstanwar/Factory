package factory.ops.ui.production

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.InkMuted
import org.jetbrains.compose.resources.stringResource

@Composable
actual fun AttachedImage(image: ByteArray) {
    if (image.isNotEmpty()) Text(stringResource(Res.string.yarn_photo), style = FactoryType.meta)
}

@Composable
actual fun ProductionImageField(image: ByteArray?, onImage: (ByteArray?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.action_attach_image),
            style = FactoryType.section.copy(color = Action),
            modifier = Modifier.heightIn(min = 48.dp),
        )
        if (image != null) {
            Text(
                stringResource(Res.string.action_remove_image),
                style = FactoryType.meta.copy(color = InkMuted),
                modifier = Modifier.clickable { onImage(null) }.heightIn(min = 48.dp),
            )
        }
    }
}
