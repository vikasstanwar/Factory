package factory.ops.ui.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import factory.ops.ui.components.pageScroll
import factory.ops.ui.components.PageText
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyDetails
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.catalog.PartyService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.ContactFields
import factory.ops.ui.components.DetailLine
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.PillButton
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import org.jetbrains.compose.resources.stringResource

@Composable
fun PartiesScreen(parties: PartyService, actor: Actor, canEdit: Boolean, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var contacts by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var postal by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AppBackHandler(enabled = editing || selectedId != null) {
        error = null
        if (editing) editing = false else selectedId = null
    }
    fun partyDetails() = PartyDetails(
        phone = phone,
        address = address,
        city = city,
        region = region,
        postalCode = postal,
        gstin = gstin,
        contactName = contact,
        email = email,
    )
    fun clearForm() {
        name = ""
        contact = ""
        phone = ""
        email = ""
        address = ""
        city = ""
        region = ""
        postal = ""
        gstin = ""
        contacts = emptyList()
        editingId = null
    }
    fun openEdit(party: PartyRecord) {
        editing = true
        editingId = party.id
        name = party.name
        contact = party.contactName.orEmpty()
        phone = party.phone.orEmpty()
        email = party.email.orEmpty()
        address = party.address.orEmpty()
        city = party.city.orEmpty()
        region = party.region.orEmpty()
        postal = party.postalCode.orEmpty()
        gstin = party.gstin.orEmpty()
        contacts = parties.contacts(actor, party.id).map { it.name to it.phone }
        error = null
    }
    val all = parties.list(actor, "CUSTOMER")
    val rows = all.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val selected = all.firstOrNull { it.id == selectedId }
    val active = stringResource(Res.string.status_active)
    val inactive = stringResource(Res.string.status_inactive)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).pageScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                editing -> {
                    LabeledField(stringResource(Res.string.field_name), name, { name = it; error = null })
                    LabeledField(stringResource(Res.string.field_contact), contact, { contact = it; error = null })
                    LabeledField(stringResource(Res.string.field_phone), phone, { phone = it; error = null }, keyboard = KeyboardType.Phone)
                    LabeledField(stringResource(Res.string.field_email), email, { email = it; error = null }, keyboard = KeyboardType.Email)
                    LabeledField(stringResource(Res.string.field_address), address, { address = it; error = null })
                    LabeledField(stringResource(Res.string.field_city), city, { city = it; error = null })
                    LabeledField(stringResource(Res.string.field_region), region, { region = it; error = null })
                    LabeledField(stringResource(Res.string.field_postal), postal, { postal = it; error = null }, keyboard = KeyboardType.Number)
                    LabeledField(stringResource(Res.string.field_gst), gstin, { gstin = it; error = null })
                    ContactFields(contacts) { contacts = it; error = null }
                }
                selected != null -> {
                    PageText(selected.name, style = FactoryType.screenTitle)
                    PageText(if (selected.status == "ACTIVE") active else inactive, style = FactoryType.meta)
                    if (canEdit) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PillButton(stringResource(Res.string.action_edit), Action) { openEdit(selected) }
                        }
                    }
                    DetailLine(stringResource(Res.string.field_contact), selected.contactName)
                    DetailLine(stringResource(Res.string.field_phone), selected.phone)
                    DetailLine(stringResource(Res.string.field_email), selected.email)
                    DetailLine(stringResource(Res.string.field_address), selected.address)
                    DetailLine(stringResource(Res.string.field_city), selected.city)
                    DetailLine(stringResource(Res.string.field_region), selected.region)
                    DetailLine(stringResource(Res.string.field_postal), selected.postalCode)
                    DetailLine(stringResource(Res.string.field_gst), selected.gstin)
                    val phoneLabel = stringResource(Res.string.field_phone)
                    parties.contacts(actor, selected.id).forEach { extra ->
                        DetailLine(extra.name.ifBlank { phoneLabel }, extra.phone)
                    }
                }
                else -> {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    if (rows.isEmpty()) {
                        PageText(stringResource(Res.string.empty_parties), style = FactoryType.body)
                    }
                    rows.forEach { party ->
                        PartyCard(party, active, inactive) { selectedId = party.id; error = null }
                    }
                }
            }
            if (error != null) {
                PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        if (canEdit) {
        val label = when {
            editing -> stringResource(Res.string.action_save)
            selected?.status == "ACTIVE" -> stringResource(Res.string.action_deactivate)
            selected != null -> stringResource(Res.string.action_back)
            else -> stringResource(Res.string.action_add)
        }
        RegisterAction(label, enabled = !editing || name.isNotBlank()) {
            error = null
            when {
                editing -> {
                    val currentId = editingId
                    val result = if (currentId == null) {
                        parties.registerRequestingParty(actor, name, partyDetails(), contacts)
                    } else {
                        parties.updateRequestingParty(actor, currentId, name, partyDetails(), contacts)
                    }
                    when (result) {
                        is Outcome.Saved -> {
                            editing = false
                            clearForm()
                            selectedId = result.value.id
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                }
                selected?.status == "ACTIVE" -> when (val result = parties.deactivateRequestingParty(actor, selected.id)) {
                    is Outcome.Saved -> selectedId = result.value.id
                    is Outcome.Refused -> error = result.reason
                }
                selected != null -> selectedId = null
                else -> {
                    editing = true
                    clearForm()
                }
            }
        }
        }
    }
}

@Composable
private fun PartyCard(party: PartyRecord, active: String, inactive: String, onClick: () -> Unit) {
    RecordCard(
        reference = party.name,
        status = if (party.status == "ACTIVE") active else inactive,
        tone = if (party.status == "ACTIVE") StatusTone.Good else StatusTone.Muted,
        party = party.phone.orEmpty(),
        quantity = "",
        unit = "",
        onClick = onClick,
    )
}
