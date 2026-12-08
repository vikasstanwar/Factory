package factory.ops.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

@Composable
fun ContactFields(
    contacts: List<Pair<String, String>>,
    onChange: (List<Pair<String, String>>) -> Unit,
) {
    var pendingRemove by remember { mutableStateOf<Int?>(null) }
    PageText(stringResource(Res.string.section_contacts), style = FactoryType.section)
    if (contacts.isEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End) {
            PillButton(stringResource(Res.string.action_add_contact), Action) {
                onChange(listOf("" to ""))
            }
        }
    }
    contacts.forEachIndexed { index, (contactName, contactPhone) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                LabeledField(
                    stringResource(Res.string.field_contact),
                    contactName,
                    onValueChange = { next ->
                        onChange(contacts.mapIndexed { item, pair -> if (item == index) next to contactPhone else pair })
                    },
                )
            }
            Column(Modifier.weight(1f)) {
                LabeledField(
                    stringResource(Res.string.field_phone),
                    contactPhone,
                    { next ->
                        onChange(contacts.mapIndexed { item, pair -> if (item == index) contactName to next else pair })
                    },
                    keyboard = KeyboardType.Phone,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(stringResource(Res.string.action_remove_contact), Bad) { pendingRemove = index }
            if (index == contacts.lastIndex) {
                PillButton(stringResource(Res.string.action_add_contact), Action) {
                    onChange(contacts + ("" to ""))
                }
            }
        }
    }
    pendingRemove?.let { index ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = SurfaceWhite,
            title = { PageText(stringResource(Res.string.confirm_remove_contact), style = FactoryType.section) },
            confirmButton = {
                PillButton(stringResource(Res.string.action_remove_contact), Bad) {
                    onChange(contacts.filterIndexed { item, _ -> item != index })
                    pendingRemove = null
                }
            },
            dismissButton = {
                PillButton(stringResource(Res.string.action_no), InkMuted) { pendingRemove = null }
            },
        )
    }
}
