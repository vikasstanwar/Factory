package factory.ops.ui.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import factory.ops.ui.components.DetailLine
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import org.jetbrains.compose.resources.stringResource

@Composable
fun PartiesScreen(parties: PartyService, actor: Actor, canEdit: Boolean, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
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
    }
    val all = parties.list(actor, "CUSTOMER")
    val rows = all.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val selected = all.firstOrNull { it.id == selectedId }
    val active = stringResource(Res.string.status_active)
    val inactive = stringResource(Res.string.status_inactive)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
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
                }
                selected != null -> {
                    Text(selected.name, style = FactoryType.screenTitle)
                    Text(if (selected.status == "ACTIVE") active else inactive, style = FactoryType.meta)
                    DetailLine(stringResource(Res.string.field_contact), selected.contactName)
                    DetailLine(stringResource(Res.string.field_phone), selected.phone)
                    DetailLine(stringResource(Res.string.field_email), selected.email)
                    DetailLine(stringResource(Res.string.field_address), selected.address)
                    DetailLine(stringResource(Res.string.field_city), selected.city)
                    DetailLine(stringResource(Res.string.field_region), selected.region)
                    DetailLine(stringResource(Res.string.field_postal), selected.postalCode)
                    DetailLine(stringResource(Res.string.field_gst), selected.gstin)
                }
                else -> {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    if (rows.isEmpty()) {
                        Text(stringResource(Res.string.empty_parties), style = FactoryType.body)
                    }
                    rows.forEach { party ->
                        PartyCard(party, active, inactive) { selectedId = party.id; error = null }
                    }
                }
            }
            if (error != null) {
                Text(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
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
                editing -> when (val result = parties.registerRequestingParty(actor, name, partyDetails())) {
                    is Outcome.Saved -> {
                        editing = false
                        clearForm()
                        selectedId = result.value.id
                    }
                    is Outcome.Refused -> error = result.reason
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
