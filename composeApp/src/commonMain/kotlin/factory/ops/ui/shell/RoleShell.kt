package factory.ops.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import factory.ops.ui.components.pageScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import factory.ops.data.auth.AuthenticatedUser
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.PayService
import factory.ops.domain.orders.PayWeek
import factory.ops.domain.production.LoomService
import factory.ops.ui.admin.LoomsScreen
import factory.ops.ui.admin.WorkersScreen
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.BlueBand
import factory.ops.ui.components.EmptyState
import factory.ops.ui.components.FactoryMark
import factory.ops.ui.components.MetricTile
import factory.ops.ui.components.FactoryScaffold
import factory.ops.ui.components.raisedCard
import factory.ops.ui.components.FilterChips
import factory.ops.ui.components.MenuTile
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.SectionCard
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.master.LoomBoardScreen
import factory.ops.ui.orders.OrderMode
import factory.ops.ui.dispatch.DispatchScreen
import factory.ops.ui.orders.OrdersScreen
import factory.ops.ui.orders.PayScreen
import factory.ops.ui.orders.PartiesScreen
import factory.ops.ui.production.CollectionHome
import factory.ops.ui.production.InspectorHold
import factory.ops.ui.production.InspectorHome
import factory.ops.ui.production.InspectorProduction
import factory.ops.ui.production.ProductionToday
import factory.ops.ui.yarn.YarnScreen
import factory.ops.domain.yarn.YarnService
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Blue
import factory.ops.ui.theme.contrastColor
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.OnAction
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

private enum class PageKind { OwnerHome, MasterToday, InspectorHome, CollectionHome, InspectorHold, List, More, Setup, Parties, LoomRegister, Workers, MasterLooms, Orders, Production, Yarn, Pay, Dispatch, Reports }

private data class ShellTab(
    val label: String,
    val icon: ImageVector,
    val kind: PageKind,
    val emptyMessage: String = "",
    val emptyAction: String = "",
    val stickyLabel: String? = null,
    val orderMode: OrderMode = OrderMode.Operate,
)

@Composable
fun RoleShell(
    user: AuthenticatedUser,
    parties: PartyService,
    looms: LoomService,
    orders: OrderService,
    yarn: YarnService,
    pay: PayService,
    onSignOut: () -> Unit,
) {
    val roles = user.roles.sorted()
    if (roles.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageText(user.displayName, style = FactoryType.screenTitle)
            PageText(stringResource(Res.string.empty_reason), style = FactoryType.body)
            PageText(
                stringResource(Res.string.sign_out),
                style = FactoryType.section.copy(color = Action),
                modifier = Modifier.clickable(onClick = onSignOut),
            )
        }
        return
    }
    var role by remember(user.id) { mutableStateOf(roles.first()) }
    val tabs = tabsFor(role)
    var history by remember(role) { mutableStateOf(listOf(0)) }
    val selected = history.last()
    val tab = tabs[selected.coerceIn(0, tabs.lastIndex)]
    var query by remember(role, selected) { mutableStateOf("") }
    val openChip = stringResource(Res.string.chip_open)
    var chip by remember(role, selected) { mutableStateOf(openChip) }
    val reason = stringResource(Res.string.empty_reason)
    val actor = Actor(user.id, user.factoryId, user.roles)
    var setup by remember(role) { mutableStateOf<PageKind?>(null) }
    AppBackHandler {
        when {
            setup != null -> setup = null
            history.size > 1 -> history = history.dropLast(1)
        }
    }
    val fills = tab.kind == PageKind.Parties || tab.kind == PageKind.LoomRegister ||
        tab.kind == PageKind.Workers || tab.kind == PageKind.MasterLooms || tab.kind == PageKind.Orders ||
        tab.kind == PageKind.Production || tab.kind == PageKind.InspectorHome || tab.kind == PageKind.CollectionHome ||
        tab.kind == PageKind.InspectorHold || tab.kind == PageKind.Yarn || tab.kind == PageKind.Pay ||
        tab.kind == PageKind.Dispatch || tab.kind == PageKind.Reports || setup != null

    val page = setup ?: tab.kind
    val menuPage = page == PageKind.Parties || page == PageKind.LoomRegister ||
        page == PageKind.Workers || page == PageKind.Pay || page == PageKind.Reports
    var formOpen by remember(role, selected, setup) { mutableStateOf(false) }
    val headerTitle = when (setup) {
        PageKind.Pay -> stringResource(Res.string.tab_payments)
        PageKind.Parties -> stringResource(Res.string.tile_add_party)
        PageKind.LoomRegister -> stringResource(Res.string.tile_add_looms)
        PageKind.Workers -> stringResource(Res.string.tile_add_worker)
        PageKind.Reports -> stringResource(Res.string.reports)
        else -> tab.label
    }
    FactoryScaffold(
        tabs = tabs.map { it.label to it.icon },
        selectedIndex = selected,
        onSelect = { index ->
            setup = null
            if (index != history.last()) history = history + index
        },
        stickyLabel = tab.stickyLabel,
        stickyEnabled = false,
        stickyReason = if (tab.stickyLabel == null) null else reason,
        band = if (menuPage || formOpen) BlueBand.ThroughMenu else BlueBand.Split,
        scrollKey = page to formOpen,
        header = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShellHeader(headerTitle, user.displayName, roleLabel(role))
                if (role == "OWNER" || role == "FACTORY_ADMIN") {
                    SetupTabs(
                        selected = setup ?: tab.kind,
                        showEarnings = role == "OWNER",
                        showReports = role == "OWNER",
                        onOpen = { setup = it },
                    )
                }
            }
        },
    ) {
        Column(
            if (fills) Modifier.fillMaxSize() else Modifier.fillMaxSize().pageScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (setup ?: tab.kind) {
                PageKind.OwnerHome -> OwnerHome(orders, parties, looms, actor)
                PageKind.MasterToday -> MasterToday(orders, parties, looms, actor)
                PageKind.InspectorHome -> InspectorHome(
                    orders, parties, looms, actor, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                )
                PageKind.CollectionHome -> CollectionHome(
                    orders, parties, looms, actor, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                )
                PageKind.InspectorHold -> InspectorHold(orders, parties, actor, Modifier.weight(1f))
                PageKind.Production -> InspectorProduction(
                    orders, parties, looms, actor, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                )
                PageKind.Yarn -> YarnScreen(
                    yarn, parties, orders, looms, actor, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                )
                PageKind.Setup -> SetupTiles(parties, looms, orders, pay, actor, onOpen = { setup = it })
                PageKind.Parties -> PartiesScreen(parties, actor, canEdit = role == "OWNER" || role == "FACTORY_ADMIN", modifier = Modifier.weight(1f))
                PageKind.LoomRegister -> LoomsScreen(looms, parties, orders, actor, canEdit = role == "OWNER" || role == "FACTORY_ADMIN", modifier = Modifier.weight(1f))
                PageKind.Workers -> WorkersScreen(parties, looms, orders, actor, canEdit = role == "OWNER" || role == "FACTORY_ADMIN", modifier = Modifier.weight(1f))
                PageKind.MasterLooms -> LoomBoardScreen(looms, parties, orders, actor, modifier = Modifier.weight(1f))
                PageKind.Orders -> OrdersScreen(
                    orders, parties, looms, yarn, actor, tab.orderMode, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                    showRates = role != "WEAVING_MASTER" && role != "PRODUCTION_SUPERVISOR",
                    showWorkerPay = role == "PRODUCTION_SUPERVISOR",
                )
                PageKind.Pay -> PayScreen(
                    orders, parties, pay, actor, Modifier.weight(1f),
                    canRecord = role != "PRODUCTION_SUPERVISOR",
                )
                PageKind.Dispatch -> DispatchScreen(
                    orders, parties, actor, Modifier.weight(1f),
                    onForm = { open -> if (open != formOpen) formOpen = open },
                )
                PageKind.Reports -> ReportsPage()
                PageKind.More -> MorePage(
                    displayName = user.displayName,
                    roles = roles,
                    active = role,
                    parties = parties,
                    looms = looms,
                    orders = orders,
                    pay = pay,
                    actor = actor,
                    onRole = { role = it },
                    onSignOut = onSignOut,
                    onOpen = { setup = it },
                )
                PageKind.List -> {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    FilterChips(
                        labels = listOf(
                            stringResource(Res.string.chip_open),
                            stringResource(Res.string.chip_overdue),
                            stringResource(Res.string.chip_held),
                        ),
                        selected = chip,
                        onSelect = { chip = it },
                    )
                    EmptyState(tab.emptyMessage, tab.emptyAction, reason)
                }
            }
        }
    }
}

@Composable
private fun OwnerHome(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
) {
    val today = orders.today(actor)
    val listed = orders.list(actor)
    val open = listed.count { orders.stage(it, orders.jobs(actor, it.id)) != "COMPLETED" && it.status != "CANCELLED" }
    val inProduction = listed.count { orders.stage(it, orders.jobs(actor, it.id)) == "PRODUCTION" }
    val overdue = listed.count { order ->
        order.dueOn < today && orders.stage(order, orders.jobs(actor, order.id)) != "COMPLETED" && order.status != "CANCELLED"
    }
    val ordersUnit = stringResource(Res.string.unit_orders)
    val openTitle = stringResource(Res.string.open_orders)
    val tiles = listOf(
        Triple(stringResource(Res.string.open_orders), open.toString(), ordersUnit),
        Triple(stringResource(Res.string.status_production), inProduction.toString(), ordersUnit),
        Triple(stringResource(Res.string.overdue_orders), overdue.toString(), ordersUnit),
        Triple(stringResource(Res.string.shortages), "0", stringResource(Res.string.unit_lots)),
        Triple(
            stringResource(Res.string.hold_orders),
            listed.count { orders.stage(it, orders.jobs(actor, it.id)) == "ON_HOLD" }.toString(),
            ordersUnit,
        ),
        Triple(stringResource(Res.string.holds), "0", stringResource(Res.string.unit_lots)),
        Triple(stringResource(Res.string.pay_exceptions), "0", stringResource(Res.string.unit_periods)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (title, quantity, unit) ->
                    MetricTile(
                        title,
                        quantity,
                        unit,
                        Modifier.weight(1f),
                        titleColor = if (title == openTitle) Action else InkMuted,
                    )
                }
            }
        }
    }
    ScheduledDeliveries(orders, parties, actor)
    SectionCard(stringResource(Res.string.today_looms)) {
        val workers = parties.list(actor, "WORKER")
        val assigned = looms.list(actor).map { loom ->
            loom to looms.assignmentsForLoom(actor, loom.id).filter { it.startsOn <= today && today <= it.endsOn }
        }.filter { it.second.isNotEmpty() }
        if (assigned.isEmpty()) {
            PageText(stringResource(Res.string.empty_looms), style = FactoryType.body)
        }
        assigned.forEach { (loom, covering) ->
            PageText(loom.code, style = FactoryType.section)
            PageText(loom.loomType, style = FactoryType.meta)
            covering.forEach { assignment ->
                val worker = workers.firstOrNull { it.id == assignment.workerId }
                PageText("${worker?.name.orEmpty()} · ${assignment.startsOn} – ${assignment.endsOn}", style = FactoryType.body)
            }
        }
    }
    ProductionToday(orders, parties, looms, actor)
}

@Composable
private fun ScheduledDeliveries(orders: OrderService, parties: PartyService, actor: Actor) {
    val today = orders.today(actor)
    val scheduled = orders.list(actor)
        .filter { orders.stage(it, orders.jobs(actor, it.id)) != "COMPLETED" && it.status != "CANCELLED" }
        .sortedBy { it.dueOn }
    val customers = parties.list(actor, "CUSTOMER")
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard(),
    ) {
        PageText(
            stringResource(Res.string.section_scheduled_deliveries),
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            style = FactoryType.section,
        )
        if (scheduled.isEmpty()) {
            PageText(
                stringResource(Res.string.empty_scheduled_deliveries),
                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                style = FactoryType.body,
            )
        } else {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        DeliveryRow(
            stringResource(Res.string.field_order),
            "",
            stringResource(Res.string.field_product),
            stringResource(Res.string.column_due),
            stringResource(Res.string.column_qty),
            header = true,
        )
        scheduled.sortedWith(compareBy({ it.dueOn }, { customers.firstOrNull { party -> party.id == it.partyId }?.name.orEmpty() }, { it.reference }))
            .forEach { order ->
                val line = orders.line(actor, order.id)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                DeliveryRow(
                    order.reference,
                    customers.firstOrNull { it.id == order.partyId }?.name.orEmpty(),
                    line?.product.orEmpty(),
                    shortDue(order.dueOn),
                    listOf(line?.quantity, line?.unit).filter { !it.isNullOrBlank() }.joinToString(" "),
                    overdue = order.dueOn < today && order.status != "DRAFT",
                )
            }
        }
    }
    }
}

@Composable
private fun DeliveryRow(
    order: String,
    party: String,
    product: String,
    due: String,
    quantity: String,
    header: Boolean = false,
    overdue: Boolean = false,
) {
    val label = if (header) FactoryType.caption else FactoryType.body
    val detail = if (header) FactoryType.caption else FactoryType.meta
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1.15f)) {
            PageText(order, style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            if (!header && party.isNotBlank()) {
                PageText(party, style = FactoryType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        }
        PageText(product, Modifier.weight(1f), style = detail, maxLines = 2, overflow = TextOverflow.Ellipsis)
        PageText(
            due,
            Modifier.width(72.dp),
            style = detail.copy(color = if (overdue) Hold else detail.color),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
        PageText(quantity, Modifier.width(64.dp), style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
    }
}

private fun shortDue(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val year = parts[0].toIntOrNull() ?: return iso
    val month = parts[1].toIntOrNull() ?: return iso
    val day = parts[2].toIntOrNull() ?: return iso
    return "$day/$month/${year % 100}"
}

@Composable
private fun MasterToday(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
) {
    var error by remember { mutableStateOf<String?>(null) }
    var started by remember { mutableStateOf(0) }
    val shown = orders.ready(actor).let { if (started >= 0) it else emptyList() }
    SectionCard(stringResource(Res.string.ready_orders)) {
        if (shown.isEmpty()) {
            PageText(stringResource(Res.string.no_ready_order), style = FactoryType.body)
        }
        shown.forEach { order ->
            val line = orders.line(actor, order.id)
            PageText(order.reference, style = FactoryType.section)
            PageText("${line?.product.orEmpty()} ${line?.quantity.orEmpty()} ${line?.unit.orEmpty()}".trim(), style = FactoryType.meta)
            PageText(
                stringResource(Res.string.action_start_weaving),
                style = FactoryType.section.copy(color = Action),
                modifier = Modifier.clickable {
                    when (val result = orders.startWeaving(actor, order.id)) {
                        is Outcome.Saved -> started += 1
                        is Outcome.Refused -> error = result.reason
                    }
                },
            )
        }
        if (error != null) {
            PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
        }
    }
    SectionCard(stringResource(Res.string.tab_looms)) {
        PageText(stringResource(Res.string.empty_looms), style = FactoryType.body)
    }
    ProductionToday(orders, parties, looms, actor, started)
}

@Composable
private fun SetupTabs(selected: PageKind, showEarnings: Boolean, showReports: Boolean, onOpen: (PageKind) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetupTab(stringResource(Res.string.tile_add_party), Icons.Outlined.Person, selected == PageKind.Parties) {
            onOpen(PageKind.Parties)
        }
        SetupTab(stringResource(Res.string.tile_add_looms), Icons.Outlined.Build, selected == PageKind.LoomRegister) {
            onOpen(PageKind.LoomRegister)
        }
        SetupTab(stringResource(Res.string.tile_add_worker), Icons.Outlined.AccountCircle, selected == PageKind.Workers) {
            onOpen(PageKind.Workers)
        }
        if (showEarnings) {
            SetupTab(stringResource(Res.string.report_earnings), Icons.Outlined.DateRange, selected == PageKind.Pay) {
                onOpen(PageKind.Pay)
            }
        }
        if (showReports) {
            SetupTab(stringResource(Res.string.reports), Icons.Outlined.BarChart, selected == PageKind.Reports) {
                onOpen(PageKind.Reports)
            }
        }
    }
}

@Composable
private fun ReportsPage() {
    listOf(
        Res.string.report_orders,
        Res.string.report_yarn,
        Res.string.report_output,
    ).forEach { report ->
        SectionCard(stringResource(report)) {
            PageText(stringResource(Res.string.empty_reports), style = FactoryType.meta)
        }
    }
}

@Composable
private fun SetupTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .clip(shape)
            .then(if (selected) Modifier.border(1.dp, Blue.contrastColor(), shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Blue.contrastColor(), modifier = Modifier.size(18.dp))
        PageText(label, style = FactoryType.meta.copy(color = Blue.contrastColor()), maxLines = 1)
    }
}

@Composable
private fun SetupTiles(
    parties: PartyService,
    looms: LoomService,
    orders: OrderService,
    pay: PayService,
    actor: Actor,
    onOpen: (PageKind) -> Unit,
    showEarnings: Boolean = false,
) {
    val partiesCaption = "${parties.list(actor, "CUSTOMER").size} ${stringResource(Res.string.unit_parties)}"
    val loomsCaption = "${looms.list(actor).size} ${stringResource(Res.string.unit_looms)}"
    val workersCaption = "${parties.list(actor, "WORKER").size} ${stringResource(Res.string.unit_workers)}"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile(stringResource(Res.string.tile_add_party), Modifier.weight(1f), partiesCaption) { onOpen(PageKind.Parties) }
            MenuTile(stringResource(Res.string.tile_add_looms), Modifier.weight(1f), loomsCaption) { onOpen(PageKind.LoomRegister) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile(
                stringResource(Res.string.tile_add_worker),
                if (showEarnings) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                workersCaption,
            ) { onOpen(PageKind.Workers) }
            if (showEarnings) {
                val weekStart = PayWeek.startOf(orders.today(actor)).orEmpty()
                val rows = pay.week(actor, weekStart)
                val payable = orders.amountTotal(rows.map { it.payable })
                val paid = orders.amountTotal(rows.map { it.paid })
                MenuTile(
                    stringResource(Res.string.report_earnings),
                    Modifier.weight(1f),
                    "${stringResource(Res.string.field_payable)} $payable\n${stringResource(Res.string.field_paid)} $paid",
                ) { onOpen(PageKind.Pay) }
            }
        }
    }
}

@Composable
private fun ShellHeader(title: String, name: String, role: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageText(
            title,
            style = FactoryType.screenTitle.copy(color = Blue.contrastColor()),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        FactoryMark(
            stringResource(Res.string.sign_in_title),
            size = 32.dp,
            plate = OnAction,
            ink = Blue,
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            PageText(
                name,
                style = FactoryType.section.copy(color = Blue.contrastColor()),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PageText(
                role,
                style = FactoryType.caption.copy(color = Blue.contrastColor()),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MorePage(
    displayName: String,
    roles: List<String>,
    active: String,
    parties: PartyService,
    looms: LoomService,
    orders: OrderService,
    pay: PayService,
    actor: Actor,
    onRole: (String) -> Unit,
    onSignOut: () -> Unit,
    onOpen: (PageKind) -> Unit,
) {
    SectionCard(stringResource(Res.string.profile)) {
        PageText(displayName, style = FactoryType.section)
        PageText(roleLabel(active), style = FactoryType.meta)
        PageText(
            stringResource(Res.string.sign_out),
            style = FactoryType.section.copy(color = Action),
            modifier = Modifier.clickable(onClick = onSignOut).padding(top = 4.dp),
        )
    }
    if (roles.size > 1) {
        val names = roleNames()
        val unknown = stringResource(Res.string.role_unknown)
        val labels = roles.map { names[it] ?: unknown }
        PageText(stringResource(Res.string.switch_role), style = FactoryType.section)
        FilterChips(labels, names[active] ?: unknown, onSelect = { label ->
            val index = labels.indexOf(label)
            if (index >= 0) onRole(roles[index])
        })
    }
    if (active == "PRODUCTION_SUPERVISOR") {
        val weekStart = PayWeek.startOf(orders.today(actor)).orEmpty()
        val rows = pay.week(actor, weekStart)
        val payable = orders.amountTotal(rows.map { it.payable })
        val paid = orders.amountTotal(rows.map { it.paid })
        MenuTile(
            stringResource(Res.string.report_earnings),
            Modifier.fillMaxWidth(),
            "${stringResource(Res.string.field_payable)} $payable\n${stringResource(Res.string.field_paid)} $paid",
        ) { onOpen(PageKind.Pay) }
    }
    if (active == "OWNER") {
        SetupTiles(parties, looms, orders, pay, actor, onOpen, showEarnings = true)
    }
}

@Composable
private fun roleNames(): Map<String, String> = mapOf(
    "OWNER" to stringResource(Res.string.role_owner),
    "ORDER_COORDINATOR" to stringResource(Res.string.role_order_coordinator),
    "SAMPLE_COORDINATOR" to stringResource(Res.string.role_sample_coordinator),
    "PROCUREMENT" to stringResource(Res.string.role_procurement),
    "STOREKEEPER" to stringResource(Res.string.role_storekeeper),
    "PROCESSING_COORDINATOR" to stringResource(Res.string.role_processing),
    "PRODUCTION_SUPERVISOR" to stringResource(Res.string.role_preparation),
    "WEAVING_MASTER" to stringResource(Res.string.role_master),
    "WORKER" to stringResource(Res.string.role_worker),
    "QUALITY_INSPECTOR" to stringResource(Res.string.role_inspector),
    "FINISHING_OPERATOR" to stringResource(Res.string.role_finishing),
    "DISPATCH_CLERK" to stringResource(Res.string.role_dispatch),
    "ACCOUNTS_PAYROLL" to stringResource(Res.string.role_accounts),
    "FACTORY_ADMIN" to stringResource(Res.string.role_factory_admin),
    "SYSTEM_ADMIN" to stringResource(Res.string.role_system_admin),
)

@Composable
private fun roleLabel(code: String): String = roleNames()[code] ?: stringResource(Res.string.role_unknown)

@Composable
private fun tabsFor(role: String): List<ShellTab> {
    val more = ShellTab(stringResource(Res.string.tab_more), Icons.Outlined.Menu, PageKind.More)
    val home = ShellTab(stringResource(Res.string.tab_home), Icons.Outlined.Home, PageKind.OwnerHome)
    fun list(label: String, icon: ImageVector, empty: String, action: String, sticky: String? = null) =
        ShellTab(label, icon, PageKind.List, empty, action, sticky)
    return when (role) {
        "OWNER" -> listOf(
            home,
            ShellTab(stringResource(Res.string.tab_orders), Icons.Outlined.List, PageKind.Orders),
            ShellTab(stringResource(Res.string.tab_yarn), Icons.Outlined.ShoppingCart, PageKind.Yarn),
            ShellTab(stringResource(Res.string.tab_dispatch), Icons.Outlined.LocalShipping, PageKind.Dispatch),
            more,
        )
        "WEAVING_MASTER" -> listOf(
            ShellTab(stringResource(Res.string.tab_orders), Icons.Outlined.List, PageKind.Orders),
            ShellTab(stringResource(Res.string.tab_looms), Icons.Outlined.List, PageKind.MasterLooms),
            ShellTab(stringResource(Res.string.tab_yarn), Icons.Outlined.ShoppingCart, PageKind.Yarn),
            more,
        )
        "ORDER_COORDINATOR" -> listOf(
            ShellTab(stringResource(Res.string.tab_orders), Icons.Outlined.List, PageKind.Orders),
            ShellTab(stringResource(Res.string.tab_samples), Icons.Outlined.Edit, PageKind.Orders, orderMode = OrderMode.Sample),
            more,
        )
        "SAMPLE_COORDINATOR" -> listOf(
            ShellTab(stringResource(Res.string.tab_samples), Icons.Outlined.Edit, PageKind.Orders, orderMode = OrderMode.Sample),
            more,
        )
        "PROCUREMENT" -> listOf(
            list(stringResource(Res.string.tab_purchases), Icons.Outlined.ShoppingCart, stringResource(Res.string.empty_yarn), stringResource(Res.string.action_raise), stringResource(Res.string.action_raise)),
            ShellTab(stringResource(Res.string.tab_receipts), Icons.Outlined.List, PageKind.Yarn),
            list(stringResource(Res.string.tab_suppliers), Icons.Outlined.Person, stringResource(Res.string.empty_suppliers), stringResource(Res.string.action_open_order)),
            more,
        )
        "STOREKEEPER" -> listOf(
            ShellTab(stringResource(Res.string.tab_to_receive), Icons.Outlined.ShoppingCart, PageKind.Yarn),
            list(stringResource(Res.string.tab_lots), Icons.Outlined.List, stringResource(Res.string.empty_lots), stringResource(Res.string.action_open_order)),
            list(stringResource(Res.string.tab_adjustments), Icons.Outlined.Edit, stringResource(Res.string.empty_adjustments), stringResource(Res.string.action_confirm)),
            more,
        )
        "PROCESSING_COORDINATOR" -> listOf(
            list(stringResource(Res.string.tab_vendor_jobs), Icons.Outlined.List, stringResource(Res.string.empty_vendor), stringResource(Res.string.action_open_order)),
            list(stringResource(Res.string.tab_outstanding), Icons.Outlined.Info, stringResource(Res.string.empty_outstanding), stringResource(Res.string.action_open_order)),
            more,
        )
        "PRODUCTION_SUPERVISOR" -> listOf(
            ShellTab(stringResource(Res.string.tab_home), Icons.Outlined.Home, PageKind.CollectionHome),
            ShellTab(stringResource(Res.string.tab_orders), Icons.Outlined.List, PageKind.Orders),
            ShellTab(stringResource(Res.string.tab_looms), Icons.Outlined.List, PageKind.MasterLooms),
            ShellTab(stringResource(Res.string.tab_yarn), Icons.Outlined.ShoppingCart, PageKind.Yarn),
            more,
        )
        "QUALITY_INSPECTOR" -> listOf(
            ShellTab(stringResource(Res.string.tab_home), Icons.Outlined.Home, PageKind.InspectorHome),
            ShellTab(stringResource(Res.string.tab_production), Icons.Outlined.Edit, PageKind.Production),
            ShellTab(stringResource(Res.string.tab_hold), Icons.Outlined.Pause, PageKind.InspectorHold),
            more,
        )
        "FINISHING_OPERATOR" -> listOf(
            list(stringResource(Res.string.tab_to_finish), Icons.Outlined.Edit, stringResource(Res.string.empty_finish), stringResource(Res.string.action_confirm)),
            list(stringResource(Res.string.tab_packed), Icons.Outlined.List, stringResource(Res.string.empty_packed), stringResource(Res.string.action_open_order)),
            more,
        )
        "DISPATCH_CLERK" -> listOf(
            ShellTab(stringResource(Res.string.tab_to_ship), Icons.Outlined.LocalShipping, PageKind.Dispatch),
            ShellTab(stringResource(Res.string.tab_shipments), Icons.Outlined.List, PageKind.Dispatch),
            more,
        )
        "ACCOUNTS_PAYROLL" -> listOf(
            ShellTab(stringResource(Res.string.tab_payments), Icons.Outlined.DateRange, PageKind.Pay),
            list(stringResource(Res.string.tab_advances), Icons.Outlined.List, stringResource(Res.string.empty_advances), stringResource(Res.string.action_open_order)),
            list(stringResource(Res.string.tab_approvals), Icons.Outlined.Edit, stringResource(Res.string.empty_approvals), stringResource(Res.string.action_confirm)),
            more,
        )
        "WORKER" -> listOf(
            list(stringResource(Res.string.tab_my_jobs), Icons.Outlined.List, stringResource(Res.string.empty_my_jobs), stringResource(Res.string.action_open_order)),
            list(stringResource(Res.string.tab_my_output), Icons.Outlined.Edit, stringResource(Res.string.empty_output), stringResource(Res.string.action_confirm)),
            more,
        )
        "FACTORY_ADMIN" -> listOf(
            ShellTab(stringResource(Res.string.tab_setup), Icons.Outlined.Menu, PageKind.Setup),
            list(stringResource(Res.string.tab_rates), Icons.Outlined.Edit, stringResource(Res.string.empty_rates), stringResource(Res.string.action_open_order)),
            more,
        )
        else -> listOf(
            list(stringResource(Res.string.tab_audit), Icons.Outlined.Info, stringResource(Res.string.empty_audit), stringResource(Res.string.action_open_order)),
            more,
        )
    }
}
