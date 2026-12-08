package factory.ops.domain.orders

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.newId
import factory.ops.domain.yarn.YARN_UNIT
import factory.ops.domain.yarn.YarnReceipt

class OrderService(
    private val orders: OrderStore,
    private val floor: FloorStore,
    private val yarnFor: (String, String) -> List<YarnReceipt> = { _, _ -> emptyList() },
    private val clock: () -> String = { "2026-12-03T00:00:00Z" },
) {
    fun create(actor: Actor, partyId: String, draft: OrderDraft): Outcome<CustomerOrder> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CREATE)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val party = floor.findParty(partyId)
        if (party == null || party.factoryId != actor.factoryId || party.kind != "CUSTOMER" || party.status != "ACTIVE") {
            return Outcome.Refused(OrderMessages.PARTY)
        }
        val reference = draft.reference.trim()
        if (reference.isEmpty()) return Outcome.Refused(OrderMessages.REFERENCE_REQUIRED)
        if (orders.findOrderByReference(actor.factoryId, reference) != null) return Outcome.Refused(OrderMessages.REFERENCE_EXISTS)
        val orderedOn = dateOrNull(draft.orderedOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        val dueOn = dateOrNull(draft.dueOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        if (dueOn < orderedOn) return Outcome.Refused(OrderMessages.DATE_ORDER)
        val product = draft.product.trim()
        if (product.isEmpty()) return Outcome.Refused(OrderMessages.PRODUCT_REQUIRED)
        val quantity = draft.quantity.trim()
        if (!quantity.matches(Regex("""^\d+(?:\.\d+)?$""")) || quantity.none { it.isDigit() && it != '0' }) {
            return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        }
        val unit = draft.unit.trim()
        if (unit != OrderUnit.METERS && unit != OrderUnit.FEET && unit != OrderUnit.PIECES) {
            return Outcome.Refused(OrderMessages.UNIT_REQUIRED)
        }
        val rateBasis = OrderRateBasis.canonical(unit, draft.rateBasis) ?: return Outcome.Refused(OrderMessages.RATE_BASIS_REQUIRED)
        val kind = draft.kind.trim()
        if (kind != OrderKind.PURCHASE && kind != OrderKind.JOB_WORK) return Outcome.Refused(OrderMessages.KIND_REQUIRED)
        val variance = if (kind == OrderKind.JOB_WORK) {
            variancePercent(draft.allowedVariance) ?: return Outcome.Refused(
                if (draft.allowedVariance.trim().isEmpty()) OrderMessages.VARIANCE_REQUIRED else OrderMessages.VARIANCE_INVALID,
            )
        } else {
            ""
        }
        val spec = draft.specVersion.trim()
        if (spec.isEmpty()) return Outcome.Refused(OrderMessages.SPEC_REQUIRED)
        val status = if (draft.sampleRequired) "SAMPLE_PENDING" else "OPEN"
        val order = CustomerOrder(newId(), actor.factoryId, party.id, reference, orderedOn, dueOn, status, kind, variance)
        orders.insertOrder(order)
        orders.insertLine(
            OrderLine(
                newId(), order.id, product, quantity, unit, rateBasis, draft.sampleRequired, spec,
                draft.image?.takeIf { it.isNotEmpty() }, orderRate(draft.rateAmount) ?: return Outcome.Refused(OrderMessages.ORDER_RATE),
            ),
        )
        if (draft.sampleRequired) {
            orders.insertSample(SampleRevision(newId(), order.id, 1, "DRAFT", null, null))
        }
        floor.audit(newId(), "ORDER", "CREATE", null, "$status $reference", actor.userId, clock())
        return Outcome.Saved(order)
    }

    fun confirm(actor: Actor, orderId: String): Outcome<CustomerOrder> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status != "DRAFT") return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        val line = orders.lineFor(order.id) ?: return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        val status = if (line.sampleRequired) "SAMPLE_PENDING" else "OPEN"
        if (line.sampleRequired && orders.samplesFor(order.id).isEmpty()) {
            orders.insertSample(SampleRevision(newId(), order.id, 1, "DRAFT", null, null))
        }
        orders.updateOrderStatus(order.id, status)
        floor.audit(newId(), "ORDER", "CONFIRM", "DRAFT", status, actor.userId, clock())
        return Outcome.Saved(order.copy(status = status))
    }

    fun submitSample(actor: Actor, orderId: String): Outcome<SampleRevision> {
        if (!canSample(actor)) return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status != "SAMPLE_PENDING") return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        val latest = orders.samplesFor(order.id).maxByOrNull { it.revision } ?: return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        val next = when (latest.status) {
            "DRAFT" -> latest.copy(status = "SUBMITTED")
            "REVISION_REQUIRED" -> SampleRevision(newId(), order.id, latest.revision + 1, "RESUBMITTED", null, null)
            else -> return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        }
        if (next.id == latest.id) orders.updateSample(next) else orders.insertSample(next)
        floor.audit(newId(), "SAMPLE", "SUBMIT", latest.status, next.status, actor.userId, clock())
        return Outcome.Saved(next)
    }

    fun requestRevision(actor: Actor, orderId: String, feedback: String): Outcome<SampleRevision> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val note = feedback.trim()
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.FEEDBACK_REQUIRED)
        val latest = orders.samplesFor(order.id).maxByOrNull { it.revision } ?: return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        if (latest.status != "SUBMITTED" && latest.status != "RESUBMITTED") return Outcome.Refused(OrderMessages.CANNOT_SAMPLE)
        val saved = latest.copy(status = "REVISION_REQUIRED", feedback = note)
        orders.updateSample(saved)
        floor.audit(newId(), "SAMPLE", "REVISE", latest.status, "REVISION_REQUIRED", actor.userId, clock())
        return Outcome.Saved(saved)
    }

    fun approveSample(actor: Actor, orderId: String, evidence: String): Outcome<CustomerOrder> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        if (actor.roles == setOf("SAMPLE_COORDINATOR")) return Outcome.Refused(OrderMessages.CANNOT_CONFIRM)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status != "SAMPLE_PENDING") return Outcome.Refused(OrderMessages.SAMPLE_REQUIRED)
        val note = evidence.trim()
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.EVIDENCE_REQUIRED)
        val latest = orders.samplesFor(order.id).maxByOrNull { it.revision } ?: return Outcome.Refused(OrderMessages.SAMPLE_REQUIRED)
        if (latest.status != "SUBMITTED" && latest.status != "RESUBMITTED") return Outcome.Refused(OrderMessages.SAMPLE_REQUIRED)
        orders.updateSample(latest.copy(status = "APPROVED", evidence = note))
        orders.updateOrderStatus(order.id, "OPEN")
        floor.audit(newId(), "SAMPLE", "APPROVE", latest.status, "APPROVED", actor.userId, clock())
        return Outcome.Saved(order.copy(status = "OPEN"))
    }

    fun startWeaving(actor: Actor, orderId: String): Outcome<CustomerOrder> {
        if (!canWeave(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status == "DRAFT") return Outcome.Refused(OrderMessages.DRAFT_LOOM)
        if (order.status == "SAMPLE_PENDING") return Outcome.Refused(OrderMessages.SAMPLE_REQUIRED)
        if (order.status != "READY") return Outcome.Refused(OrderMessages.NOT_READY)
        orders.updateOrderStatus(order.id, "IN_PRODUCTION")
        floor.audit(newId(), "ORDER", "WEAVE", "READY", "IN_PRODUCTION", actor.userId, clock())
        return Outcome.Saved(order.copy(status = "IN_PRODUCTION"))
    }

    fun ship(actor: Actor, orderId: String): Outcome<CustomerOrder> {
        requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        return Outcome.Refused(OrderMessages.NOT_RELEASED)
    }

    fun close(actor: Actor, orderId: String): Outcome<CustomerOrder> {
        requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        return Outcome.Refused(OrderMessages.RECONCILIATION)
    }

    fun pay(actor: Actor, orderId: String): Outcome<CustomerOrder> {
        requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        return Outcome.Refused(OrderMessages.RATE)
    }

    fun list(actor: Actor): List<CustomerOrder> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return orders.listOrders(actor.factoryId)
    }

    fun line(actor: Actor, orderId: String): OrderLine? {
        if (requireOrder(actor, orderId) == null) return null
        return orders.lineFor(orderId)
    }

    fun samples(actor: Actor, orderId: String): List<SampleRevision> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return orders.samplesFor(orderId).sortedBy { it.revision }
    }

    fun ready(actor: Actor): List<CustomerOrder> = list(actor).filter { stage(it, orders.jobsFor(it.id)) == "OPEN" }

    fun hold(actor: Actor, orderId: String, reason: String, comment: String): Outcome<CustomerOrder> {
        if (!canHold(actor)) return Outcome.Refused(OrderMessages.CANNOT_HOLD)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status == "ON_HOLD" || order.status == "CANCELLED" || order.status == "COMPLETED" || order.status == "CLOSED") {
            return Outcome.Refused(OrderMessages.CANNOT_HOLD)
        }
        val why = reason.trim()
        val note = comment.trim()
        if (why.isEmpty()) return Outcome.Refused(OrderMessages.HOLD_REASON_REQUIRED)
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.HOLD_COMMENT_REQUIRED)
        orders.insertHold(OrderHold(newId(), order.id, why, note, order.status, actor.userId, clock()))
        orders.updateOrderStatus(order.id, "ON_HOLD")
        floor.audit(newId(), "ORDER", "HOLD", order.status, "$why — $note", actor.userId, clock())
        return Outcome.Saved(order.copy(status = "ON_HOLD"))
    }

    fun resume(actor: Actor, orderId: String, justification: String): Outcome<CustomerOrder> {
        if (!canHold(actor)) return Outcome.Refused(OrderMessages.CANNOT_RESUME)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status != "ON_HOLD") return Outcome.Refused(OrderMessages.CANNOT_RESUME)
        val hold = orders.holdsFor(orderId).firstOrNull() ?: return Outcome.Refused(OrderMessages.CANNOT_RESUME)
        val previous = hold.previousStatus.trim()
        if (previous.isEmpty() || previous == "ON_HOLD" || previous == "CANCELLED" || previous == "COMPLETED" || previous == "CLOSED") {
            return Outcome.Refused(OrderMessages.CANNOT_RESUME)
        }
        val note = justification.trim()
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.RESUME_NOTE_REQUIRED)
        orders.noteResume(hold.id, note)
        orders.updateOrderStatus(order.id, previous)
        floor.audit(newId(), "ORDER", "RESUME", "ON_HOLD", "$previous — $note", actor.userId, clock())
        return Outcome.Saved(order.copy(status = previous))
    }

    fun holdFor(actor: Actor, orderId: String): OrderHold? {
        if (requireOrder(actor, orderId) == null) return null
        return orders.holdsFor(orderId).firstOrNull()
    }

    fun holdReasons(actor: Actor): List<String> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return orders.holdReasons(actor.factoryId)
    }

    fun stage(order: CustomerOrder, jobs: List<WeavingJob>): String = when (order.status) {
        "CANCELLED" -> "CANCELLED"
        "ON_HOLD" -> "ON_HOLD"
        "SAMPLE_PENDING" -> "SAMPLE_PENDING"
        "SCHEDULED" -> "SCHEDULED"
        "YARN_PREPARATION" -> "YARN_PREPARATION"
        "LOOM_SETUP" -> "LOOM_SETUP"
        "PRODUCTION" -> "PRODUCTION"
        "COMPLETED", "CLOSED" -> "COMPLETED"
        "IN_PRODUCTION" -> if (scheduleReady(jobs)) "SCHEDULED" else "OPEN"
        "QUALITY_FINISHING", "PARTIALLY_DISPATCHED", "DISPATCHED", "RECONCILIATION_PENDING" -> "PRODUCTION"
        else -> if (scheduleReady(jobs)) "SCHEDULED" else "OPEN"
    }

    fun nextStep(actor: Actor, orderId: String): OrderStep? {
        val order = requireOrder(actor, orderId) ?: return null
        val jobs = orders.jobsFor(order.id)
        return when (stage(order, jobs)) {
            "SAMPLE_PENDING" -> {
                val latest = orders.samplesFor(order.id).maxByOrNull { it.revision }
                if (latest?.status == "SUBMITTED" || latest?.status == "RESUBMITTED") OrderStep.APPROVE_SAMPLE else OrderStep.SUBMIT_SAMPLE
            }
            "OPEN" -> when {
                canWeave(actor) -> if (jobs.any { it.loomId.isNotBlank() && it.workerId.isNotBlank() }) {
                    OrderStep.START_PREPARATION
                } else {
                    OrderStep.ASSIGN_JOB
                }
                jobs.isEmpty() || jobs.any { it.rateAmount.isBlank() } -> OrderStep.ASSIGN_JOB
                else -> OrderStep.ASSIGN_MASTER
            }
            "SCHEDULED" -> OrderStep.START_PREPARATION
            "YARN_PREPARATION" -> OrderStep.FINISH_PREPARATION
            "LOOM_SETUP" -> OrderStep.FINISH_SETUP
            "PRODUCTION" -> if (canCreate(actor)) OrderStep.COMPLETE else null
            else -> null
        }
    }

    fun advance(actor: Actor, orderId: String, remark: String = ""): Outcome<CustomerOrder> {
        if (!canCreate(actor) && !canWeave(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val jobs = orders.jobsFor(order.id)
        val next = when (stage(order, jobs)) {
            "OPEN" -> {
                if (!canWeave(actor) || jobs.none { it.loomId.isNotBlank() && it.workerId.isNotBlank() }) {
                    return Outcome.Refused(OrderMessages.NOT_READY)
                }
                "YARN_PREPARATION"
            }
            "SCHEDULED" -> "YARN_PREPARATION"
            "YARN_PREPARATION" -> "LOOM_SETUP"
            "LOOM_SETUP" -> "PRODUCTION"
            "PRODUCTION" -> {
                if (!canCreate(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
                "COMPLETED"
            }
            else -> return Outcome.Refused(OrderMessages.NOT_READY)
        }
        val note = remark.trim()
        if (next == "COMPLETED") {
            val check = completion(actor, order.id) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
            if (check.remarkRequired) return Outcome.Refused(OrderMessages.DELIVERY_REMAINING)
        }
        orders.updateOrderStatus(order.id, next)
        floor.audit(newId(), "ORDER", "ADVANCE", order.status, if (note.isEmpty()) next else note, actor.userId, clock())
        return Outcome.Saved(order.copy(status = next))
    }

    fun completion(actor: Actor, orderId: String): OrderCompletion? {
        val order = requireOrder(actor, orderId) ?: return null
        val line = orders.lineFor(order.id) ?: return null
        val produced = amountTotal(
            orders.listProduction(actor.factoryId)
                .filter { it.orderId == order.id && it.disposition == ProductionResult.GOOD && it.unit == line.unit }
                .map { it.quantity },
        )
        val delivered = amountTotal(orders.shipped(order.id))
        return OrderCompletion(
            line.quantity,
            produced,
            delivered,
            line.unit,
            remarkRequired = compareScaled(delivered, line.quantity) < 0,
        )
    }

    fun jobs(actor: Actor, orderId: String): List<WeavingJob> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return orders.jobsFor(orderId)
    }

    fun staff(actor: Actor, role: String): List<StaffMember> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return orders.listStaff(actor.factoryId).filter { it.role == role }
    }

    fun assignJob(
        actor: Actor,
        orderId: String,
        loomId: String,
        workerId: String,
        startsOn: String,
        endsOn: String,
        amount: String,
        basis: String,
    ): Outcome<WeavingJob> {
        if (!canPlan(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status == "SAMPLE_PENDING") return Outcome.Refused(OrderMessages.SAMPLE_REQUIRED)
        val current = stage(order, orders.jobsFor(order.id))
        if (!mappingOpen(current)) return Outcome.Refused(OrderMessages.NOT_READY)
        if (orders.outputFor(order.id) != null) return Outcome.Refused(OrderMessages.NOT_READY)
        val start = dateOrNull(startsOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        val end = dateOrNull(endsOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        if (end < start) return Outcome.Refused(FloorMessages.DATE_ORDER)
        val loom = floor.findLoom(loomId)
        if (loom == null || loom.factoryId != actor.factoryId || loom.status != "AVAILABLE") return Outcome.Refused(FloorMessages.LOOM_UNASSIGNABLE)
        val worker = floor.findParty(workerId)
        if (worker == null || worker.factoryId != actor.factoryId || worker.kind != "WORKER" || worker.status != "ACTIVE") {
            return Outcome.Refused(FloorMessages.WORKER_UNASSIGNABLE)
        }
        if (orders.countJobOverlap(loom.id, start, end) > 0) {
            return Outcome.Refused(FloorMessages.LOOM_DATE_OVERLAP)
        }
        val priced = amount.trim().isNotEmpty()
        val rate = if (!priced && canWeave(actor)) {
            null
        } else {
            when (val rated = acceptedRate(actor, worker.id, amount, basis, start)) {
                is Outcome.Saved -> rated.value
                is Outcome.Refused -> return Outcome.Refused(rated.reason)
            }
        }
        val job = WeavingJob(
            newId(), actor.factoryId, order.id, loom.id, worker.id, null, null, start, end,
            rate?.amount.orEmpty(), rate?.rateBasis.orEmpty(),
        )
        orders.insertJob(job)
        if (rate != null) orders.insertRate(rate)
        if (current == "SCHEDULED") orders.updateOrderStatus(order.id, "OPEN")
        floor.audit(newId(), "ORDER", "ASSIGN", order.status, "${loom.code} ${worker.name}", actor.userId, clock())
        if (rate != null) floor.audit(newId(), "RATE", "SET", null, rate.amount, actor.userId, clock())
        return Outcome.Saved(job)
    }

    fun endMapping(actor: Actor, jobId: String, reason: String): Outcome<WeavingJob> {
        if (!canPlan(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val job = orders.jobById(jobId) ?: return Outcome.Refused(OrderMessages.NOT_READY)
        if (job.factoryId != actor.factoryId) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, job.orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (!mappingOpen(stage(order, orders.jobsFor(order.id)))) return Outcome.Refused(OrderMessages.NOT_READY)
        val note = reason.trim()
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.REASON_REQUIRED)
        val today = clock().take(10)
        if (today < job.startsOn) return Outcome.Refused(FloorMessages.DATE_ORDER)
        if (job.endsOn < today) return Outcome.Refused(FloorMessages.MAPPING_ENDED)
        if (job.endsOn != today || job.endReason != note) {
            orders.endJob(job.id, today, note)
            floor.audit(newId(), "ORDER", "END_MAPPING", job.endsOn, "$today — $note", actor.userId, clock())
        }
        return Outcome.Saved(job.copy(endsOn = today, endReason = note))
    }

    fun setRate(actor: Actor, orderId: String, amount: String, basis: String, effectiveOn: String): Outcome<WorkerRateCard> {
        if (!canPlan(actor) && !actor.roles.contains("FACTORY_ADMIN")) return Outcome.Refused(OrderMessages.RATE)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val job = orders.jobsFor(order.id).firstOrNull { it.rateAmount.isBlank() } ?: return Outcome.Refused(OrderMessages.NOT_READY)
        val rate = when (val rated = acceptedRate(actor, job.workerId, amount, basis, effectiveOn)) {
            is Outcome.Saved -> rated.value
            is Outcome.Refused -> return rated
        }
        orders.updateJob(job.copy(rateAmount = rate.amount, rateBasis = rate.rateBasis))
        orders.insertRate(rate)
        floor.audit(newId(), "RATE", "SET", null, rate.amount, actor.userId, clock())
        return Outcome.Saved(rate)
    }

    private fun acceptedRate(
        actor: Actor,
        workerId: String,
        amount: String,
        basis: String,
        effectiveOn: String,
    ): Outcome<WorkerRateCard> {
        val money = amount.trim()
        if (!money.matches(Regex("""^\d+(?:\.\d+)?$""")) || money.none { it.isDigit() && it != '0' }) {
            return Outcome.Refused(OrderMessages.RATE_AMOUNT)
        }
        val rateBasis = basis.trim().lowercase()
        if (rateBasis != WorkerRateBasis.PER_METER && rateBasis != WorkerRateBasis.PER_PIECE) {
            return Outcome.Refused(OrderMessages.RATE_BASIS_REQUIRED)
        }
        val day = dateOrNull(effectiveOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        return Outcome.Saved(WorkerRateCard(newId(), actor.factoryId, workerId, day, money, "", rateBasis))
    }

    fun assignMaster(actor: Actor, orderId: String, userId: String): Outcome<WeavingJob> =
        assignPerson(actor, orderId, userId, "WEAVING_MASTER") { job, person -> job.copy(masterUserId = person) }

    fun assignInspector(actor: Actor, orderId: String, userId: String): Outcome<WeavingJob> =
        assignPerson(actor, orderId, userId, "QUALITY_INSPECTOR") { job, person -> job.copy(inspectorUserId = person) }

    fun recordOutput(actor: Actor, orderId: String, good: String, rejected: String, rework: String, unit: String): Outcome<OutputEntry> {
        if (!canPlan(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (nextStep(actor, orderId) != OrderStep.RECORD_OUTPUT) return Outcome.Refused(OrderMessages.NOT_READY)
        val goodQty = milli(good) ?: return Outcome.Refused(OrderMessages.OUTPUT_REQUIRED)
        val rejectedQty = milli(rejected.ifBlank { "0" }) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val reworkQty = milli(rework.ifBlank { "0" }) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        if (goodQty == 0L && rejectedQty == 0L && reworkQty == 0L) return Outcome.Refused(OrderMessages.OUTPUT_REQUIRED)
        val measure = unit.trim()
        if (measure.isEmpty()) return Outcome.Refused(OrderMessages.UNIT_REQUIRED)
        val entry = OutputEntry(newId(), order.id, good.trim().ifBlank { "0" }, rejected.trim().ifBlank { "0" }, rework.trim().ifBlank { "0" }, measure)
        orders.insertOutput(entry)
        floor.audit(newId(), "OUTPUT", "CONFIRM", null, entry.good, actor.userId, clock())
        return Outcome.Saved(entry)
    }

    fun today(actor: Actor): String {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return ""
        return clock().take(10)
    }

    fun assignments(actor: Actor): List<WeavingJob> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return list(actor)
            .filter { it.status != "DRAFT" && it.status != "CANCELLED" && it.status != "CLOSED" }
            .flatMap { order ->
                val jobs = orders.jobsFor(order.id)
                val inProduction = stage(order, jobs) == "PRODUCTION"
                jobs.filter { it.rateAmount.isNotBlank() || inProduction }
            }
    }

    fun yarnDays(actor: Actor, received: List<Triple<String, String, String>>): List<YarnDay> {
        val weighed = production(actor).filter { !it.weight.isNullOrBlank() }
        val keys = (received.map { it.first to it.second } + weighed.map { it.orderId to it.workedOn })
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .distinct()
        return keys.map { (orderId, date) ->
            val got = amountTotal(received.filter { it.first == orderId && it.second == date }.map { it.third })
            val used = amountTotal(weighed.filter { it.orderId == orderId && it.workedOn == date }.mapNotNull { it.weight })
            YarnDay(orderId, date, got, used)
        }
    }

    fun yarnByOrder(actor: Actor, received: List<Pair<String, String>>): List<YarnBalance> {
        val weighed = production(actor).filter { !it.weight.isNullOrBlank() }
        val orderIds = (received.map { it.first } + weighed.map { it.orderId }).filter { it.isNotBlank() }.distinct()
        return orderIds.map { orderId ->
            val got = amountTotal(received.filter { it.first == orderId }.map { it.second })
            val used = amountTotal(weighed.filter { it.orderId == orderId }.mapNotNull { it.weight })
            val returned = amountTotal(orders.yarnReturns(orderId).map { it.quantity })
            YarnBalance(orderId, got, used, amountDifference(got, addDecimal(used, returned)))
        }
    }

    fun production(actor: Actor): List<DailyProduction> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return orders.listProduction(actor.factoryId)
    }

    fun productionForOrder(actor: Actor, orderId: String): List<DailyProduction> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return production(actor).filter { it.orderId == orderId && it.disposition == ProductionResult.GOOD }
    }

    fun productionForWorker(actor: Actor, workerId: String): List<DailyProduction> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return production(actor).filter { it.workerId == workerId && it.disposition == ProductionResult.GOOD }
    }

    fun gramsPerUnit(quantity: String, unit: String, weight: String): String? {
        if (unit != ProductionUnit.METERS && unit != ProductionUnit.PIECES) return null
        val piecesOrMeters = milli(quantity) ?: return null
        val grams = milli(weight) ?: return null
        if (piecesOrMeters == 0L || grams == 0L) return null
        return divideExact(grams * 1000, piecesOrMeters)
    }

    fun payable(entry: DailyProduction): String? {
        if (entry.disposition != ProductionResult.GOOD) return null
        val matches = when (entry.unit) {
            ProductionUnit.METERS -> entry.rateBasis == WorkerRateBasis.PER_METER
            ProductionUnit.PIECES -> entry.rateBasis == WorkerRateBasis.PER_PIECE
            else -> false
        }
        if (!matches) return null
        return multiplyDecimal(entry.quantity, entry.rateAmount)
    }

    fun payableTotal(entries: List<DailyProduction>): String =
        amountTotal(entries.mapNotNull { payable(it) })

    fun price(quantity: String, rate: String): String? = multiplyDecimal(quantity, rate)

    fun billTotal(actor: Actor, orderId: String): String? {
        val order = requireOrder(actor, orderId) ?: return null
        val line = orders.lineFor(order.id) ?: return null
        val rate = line.rateAmount.trim()
        if (rate.isEmpty()) return null
        return multiplyDecimal(amountTotal(orders.shipped(order.id)), rate)
    }

    fun yarnCost(actor: Actor, orderId: String): String? {
        val order = requireOrder(actor, orderId) ?: return null
        if (order.kind != OrderKind.PURCHASE) return null
        val receipts = yarnFor(order.factoryId, order.id)
        if (receipts.any { it.priceAmount.isBlank() }) return null
        return amountTotal(receipts.map { price(it.quantity, it.priceAmount) ?: return null })
    }

    fun invoiceTotal(actor: Actor, orderId: String): String? {
        val delivered = billTotal(actor, orderId) ?: return null
        val order = requireOrder(actor, orderId) ?: return null
        if (order.kind == OrderKind.PURCHASE) {
            val yarn = yarnCost(actor, orderId) ?: return null
            return amountTotal(listOf(yarn, delivered))
        }
        val deduction = jobWorkVariance(actor, orderId)?.deduction ?: return delivered
        if (compareScaled(deduction, "0") == 0) return delivered
        return amountDifference(delivered, deduction)
    }

    fun jobWorkVariance(actor: Actor, orderId: String): JobWorkVariance? {
        val order = requireOrder(actor, orderId) ?: return null
        if (order.kind != OrderKind.JOB_WORK) return null
        if (stage(order, orders.jobsFor(order.id)) != "COMPLETED") return null
        val percent = variancePercent(order.allowedVariance) ?: return null
        val receipts = yarnFor(order.factoryId, order.id)
        if (receipts.isEmpty() || receipts.any { scaled(it.quantity) == null }) return null
        val received = amountTotal(receipts.map { it.quantity })
        if (compareScaled(received, "0") == 0) return null
        val returns = orders.yarnReturns(order.id)
        if (returns.any { scaled(it.quantity) == null }) return null
        val returned = amountTotal(returns.map { it.quantity })
        if (compareScaled(returned, received) > 0) return null
        val lines = orders.shipmentLines(order.id)
        if (lines.isEmpty() || lines.any { scaled(it.second) == null }) return null
        val deliveredWeight = amountTotal(lines.map { it.second })
        val held = amountDifference(received, returned)
        val difference = absoluteDifference(held, deliveredWeight)
        val allowed = multiplyDivide(received, percent, "100") ?: return null
        val excess = if (compareScaled(difference, allowed) > 0) absoluteDifference(difference, allowed) else "0"
        val deduction = if (compareScaled(excess, "0") == 0) {
            "0"
        } else if (receipts.any { scaled(it.priceAmount) == null }) {
            null
        } else {
            val value = amountTotal(receipts.map { price(it.quantity, it.priceAmount) ?: return null })
            multiplyDivide(excess, value, received)
        }
        return JobWorkVariance(received, returned, deliveredWeight, difference, percent, excess, deduction)
    }

    fun yarnReturns(actor: Actor, orderId: String): List<YarnReturn> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return orders.yarnReturns(orderId)
    }

    fun recordDelivery(actor: Actor, orderId: String, kind: String, quantity: String, weight: String = "", lot: String = ""): Outcome<String> =
        recordDeliveries(actor, listOf(DeliveryDraft(orderId, kind, quantity, weight, lot)))

    fun recordDeliveries(actor: Actor, lines: List<DeliveryDraft>): Outcome<String> {
        if (!canDeliver(actor)) return Outcome.Refused(OrderMessages.CANNOT_DELIVER)
        if (lines.isEmpty()) return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val yarnTaken = mutableMapOf<String, String>()
        val ready = mutableListOf<DeliveryDraft>()
        var partyId = ""
        var factoryId = ""
        for (line in lines) {
            val order = requireOrder(actor, line.orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
            if (partyId.isEmpty()) {
                partyId = order.partyId
                factoryId = order.factoryId
            } else if (order.partyId != partyId) {
                return Outcome.Refused(OrderMessages.NOT_READY)
            }
            if (order.status == "CANCELLED") return Outcome.Refused(OrderMessages.NOT_READY)
            val amount = line.quantity.trim()
            if (scaled(amount) == null || compareScaled(amount, "0") == 0) return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
            when (line.kind) {
                DeliveryKind.PRODUCT -> {
                    val kilos = line.weight.trim()
                    if (scaled(kilos) == null || compareScaled(kilos, "0") == 0) return Outcome.Refused(OrderMessages.WEIGHT_INVALID)
                    ready += line.copy(orderId = order.id, quantity = amount, weight = kilos)
                }
                DeliveryKind.YARN -> {
                    val onHand = yarnOnHand(actor, order.id) ?: return Outcome.Refused(OrderMessages.NOTHING_TO_DELIVER)
                    if (compareScaled(onHand, "0") <= 0) return Outcome.Refused(OrderMessages.NOTHING_TO_DELIVER)
                    val asked = addDecimal(yarnTaken[order.id] ?: "0", amount)
                    if (compareScaled(asked, onHand) > 0) return Outcome.Refused(OrderMessages.YARN_RETURN_OVER)
                    yarnTaken[order.id] = asked
                    ready += line.copy(orderId = order.id, quantity = amount, lot = line.lot.trim())
                }
                else -> return Outcome.Refused(OrderMessages.NOT_READY)
            }
        }
        val dispatchId = newId()
        val reference = nextDispatchReference(factoryId)
        orders.insertDispatch(DispatchRecord(dispatchId, factoryId, partyId, reference, DeliveryStatus.IN_PROCESS))
        ready.forEach { line ->
            if (line.kind == DeliveryKind.PRODUCT) {
                orders.insertShipment(newId(), line.orderId, line.quantity, line.weight, dispatchId)
                floor.audit(newId(), "ORDER", "DELIVER", null, "${line.quantity} ${line.weight}", actor.userId, clock())
            } else {
                orders.insertYarnReturn(YarnReturn(newId(), line.orderId, clock().take(10), line.quantity, line.lot, dispatchId))
                floor.audit(newId(), "ORDER", "RETURN YARN", null, line.quantity, actor.userId, clock())
            }
        }
        floor.audit(newId(), "ORDER", "DISPATCH", null, reference, actor.userId, clock())
        ready.filter { it.kind == DeliveryKind.PRODUCT }.map { it.orderId }.distinct().forEach { finishIfDelivered(actor, it) }
        return Outcome.Saved(dispatchId)
    }

    private fun finishIfDelivered(actor: Actor, orderId: String) {
        val order = orders.findOrder(orderId) ?: return
        if (order.status == "CANCELLED" || order.status == "COMPLETED" || order.status == "CLOSED") return
        val line = orders.lineFor(order.id) ?: return
        val delivered = amountTotal(orders.shipped(order.id))
        if (compareScaled(delivered, line.quantity) < 0) return
        orders.updateOrderStatus(order.id, "COMPLETED")
        floor.audit(newId(), "ORDER", "COMPLETE", order.status, "COMPLETED", actor.userId, clock())
    }

    private fun nextDispatchReference(factoryId: String): String {
        val used = orders.listDispatches(factoryId).mapNotNull { it.reference.removePrefix("D-").toIntOrNull() }
        return "D-${(used.maxOrNull() ?: 0) + 1}"
    }

    fun yarnOnHand(actor: Actor, orderId: String): String? {
        val order = requireOrder(actor, orderId) ?: return null
        val receipts = yarnFor(order.factoryId, order.id)
        if (receipts.any { scaled(it.quantity) == null }) return null
        val received = amountTotal(receipts.map { it.quantity })
        val used = amountTotal(
            orders.listProduction(order.factoryId)
                .filter { it.orderId == order.id && !it.weight.isNullOrBlank() }
                .mapNotNull { it.weight },
        )
        val returned = amountTotal(orders.yarnReturns(order.id).map { it.quantity })
        return amountDifference(received, addDecimal(used, returned))
    }

    fun dispatchNotes(actor: Actor): List<DispatchNote> {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        val known = orders.listOrders(actor.factoryId).associateBy { it.id }
        val items = mutableMapOf<String, MutableList<DispatchItem>>()
        known.values.forEach { order ->
            orders.shipmentRecords(order.id).forEach { record ->
                items.getOrPut(record.dispatchId) { mutableListOf() } +=
                    DispatchItem(order.id, order.reference, DeliveryKind.PRODUCT, record.quantity, record.weight)
            }
            orders.yarnReturns(order.id).forEach { entry ->
                items.getOrPut(entry.dispatchId) { mutableListOf() } +=
                    DispatchItem(order.id, order.reference, DeliveryKind.YARN, entry.quantity, "")
            }
        }
        return orders.listDispatches(actor.factoryId).map { record ->
            DispatchNote(
                record.id,
                record.partyId,
                record.reference,
                record.status,
                record.receiverName,
                record.comment,
                record.evidence,
                items[record.id].orEmpty(),
            )
        }
    }

    fun updateDispatch(actor: Actor, dispatchId: String, status: String, receiverName: String, comment: String, evidence: ByteArray? = null): Outcome<String> {
        if (!canDeliver(actor)) return Outcome.Refused(OrderMessages.CANNOT_DELIVER)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val name = receiverName.trim()
        if (name.isEmpty()) return Outcome.Refused(OrderMessages.NAME_REQUIRED)
        if (status != DeliveryStatus.DONE && status != DeliveryStatus.PARTIAL && status != DeliveryStatus.RETURNED) {
            return Outcome.Refused(OrderMessages.NOT_READY)
        }
        val current = orders.listDispatches(actor.factoryId).firstOrNull { it.id == dispatchId } ?: return Outcome.Refused(OrderMessages.NOT_READY)
        val updated = current.copy(status = status, receiverName = name, comment = comment.trim(), evidence = evidence)
        orders.updateDispatch(updated)
        floor.audit(newId(), "ORDER", "DISPATCH STATUS", current.status, status, actor.userId, clock())
        return Outcome.Saved(dispatchId)
    }

    fun setOrderRate(actor: Actor, orderId: String, amount: String): Outcome<OrderLine> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CREATE)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val line = orders.lineFor(order.id) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val rate = orderRate(amount) ?: return Outcome.Refused(OrderMessages.ORDER_RATE)
        orders.updateLineRate(order.id, rate)
        floor.audit(newId(), "ORDER", "RATE", line.rateAmount, rate, actor.userId, clock())
        return Outcome.Saved(line.copy(rateAmount = rate))
    }

    fun amountTotal(amounts: List<String>): String =
        amounts.fold("0") { sum, amount -> addDecimal(sum, amount) }

    fun amountDifference(left: String, right: String): String {
        val (leftValue, leftScale) = scaled(left) ?: return left
        val (rightValue, rightScale) = scaled(right) ?: return right
        val scale = maxOf(leftScale, rightScale)
        val gap = leftValue * pow10(scale - leftScale) - rightValue * pow10(scale - rightScale)
        val text = formatScaled(if (gap < 0) -gap else gap, scale)
        return if (gap < 0) "-$text" else text
    }

    fun recordProduction(
        actor: Actor,
        jobId: String,
        workedOn: String,
        quantity: String,
        unit: String,
        disposition: String,
        image: ByteArray? = null,
        weight: String = "",
        comment: String = "",
    ): Outcome<DailyProduction> {
        if (!canRecord(actor)) return Outcome.Refused(OrderMessages.CANNOT_RECORD)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val job = orders.jobById(jobId) ?: return Outcome.Refused(OrderMessages.NOT_READY)
        if (job.factoryId != actor.factoryId) return Outcome.Refused(OrderMessages.RATE)
        val order = requireOrder(actor, job.orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (stage(order, orders.jobsFor(order.id)) != "PRODUCTION") return Outcome.Refused(OrderMessages.NOT_READY)
        val day = dateOrNull(workedOn) ?: return Outcome.Refused(OrderMessages.DATE_INVALID)
        if (day < job.startsOn || day > job.endsOn) return Outcome.Refused(OrderMessages.PRODUCTION_DATE)
        val amount = quantity.trim()
        val measured = milli(amount) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        if (measured == 0L) return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val measure = unit.trim()
        if (measure != ProductionUnit.METERS && measure != ProductionUnit.PIECES) return Outcome.Refused(OrderMessages.UNIT_REQUIRED)
        val result = disposition.trim()
        if (result != ProductionResult.GOOD && result != ProductionResult.REJECTED && result != ProductionResult.REWORK) {
            return Outcome.Refused(OrderMessages.DISPOSITION_REQUIRED)
        }
        val kilos = weight.trim()
        val storedWeight = if (kilos.isEmpty()) {
            null
        } else {
            val parsed = milli(kilos) ?: return Outcome.Refused(OrderMessages.WEIGHT_INVALID)
            if (parsed == 0L) return Outcome.Refused(OrderMessages.WEIGHT_INVALID)
            kilos
        }
        val grams = if (storedWeight == null) null else gramsPerUnit(amount, measure, storedWeight)
        val note = comment.trim()
        val storedComment = if (result == ProductionResult.GOOD) {
            null
        } else if (note.isEmpty()) {
            return Outcome.Refused(OrderMessages.COMMENT_REQUIRED)
        } else {
            note
        }
        val entry = DailyProduction(
            newId(), actor.factoryId, order.id, job.id, job.workerId, job.loomId, day,
            amount, measure, result, job.rateAmount, job.rateBasis, actor.userId,
            image?.takeIf { it.isNotEmpty() }, storedWeight, grams, storedComment,
        )
        orders.insertProduction(entry)
        floor.audit(newId(), "OUTPUT", "RECORD", null, "${entry.quantity} ${entry.unit}", actor.userId, clock())
        return Outcome.Saved(entry)
    }

    fun inspect(
        actor: Actor,
        orderId: String,
        inspected: String,
        accepted: String,
        held: String,
        rejected: String,
        rework: String,
        released: String,
        unit: String,
    ): Outcome<InspectionEntry> {
        if (!canPlan(actor) && !canInspect(actor)) return Outcome.Refused(OrderMessages.NOT_READY)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (nextStep(actor, orderId) != OrderStep.INSPECT) return Outcome.Refused(OrderMessages.NOT_READY)
        val numbers = listOf(inspected, accepted, held, rejected, rework, released).map { milli(it.ifBlank { "0" }) }
        if (numbers.any { it == null }) return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val values = numbers.filterNotNull()
        if (values[1] + values[2] + values[3] + values[4] > values[0] || values[5] > values[1]) {
            return Outcome.Refused(OrderMessages.NOT_RELEASED)
        }
        val measure = unit.trim()
        if (measure.isEmpty()) return Outcome.Refused(OrderMessages.UNIT_REQUIRED)
        val entry = InspectionEntry(
            newId(), order.id, inspected.ifBlank { "0" }, accepted.ifBlank { "0" }, held.ifBlank { "0" },
            rejected.ifBlank { "0" }, rework.ifBlank { "0" }, released.ifBlank { "0" }, measure,
        )
        orders.insertInspection(entry)
        orders.updateOrderStatus(order.id, "QUALITY_FINISHING")
        floor.audit(newId(), "INSPECTION", "RECORD", null, entry.released, actor.userId, clock())
        return Outcome.Saved(entry)
    }

    fun shipQuantity(actor: Actor, orderId: String, quantity: String): Outcome<CustomerOrder> {
        if (!canPlan(actor) && !actor.roles.contains("DISPATCH_CLERK")) return Outcome.Refused(OrderMessages.NOT_RELEASED)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val inspection = orders.inspectionFor(order.id) ?: return Outcome.Refused(OrderMessages.NOT_RELEASED)
        val amount = milli(quantity) ?: return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        if (amount == 0L) return Outcome.Refused(OrderMessages.QUANTITY_REQUIRED)
        val released = milli(inspection.released) ?: 0L
        val held = milli(inspection.held) ?: 0L
        if (released == 0L && held > 0L) return Outcome.Refused(OrderMessages.HELD)
        val sent = orders.shipped(order.id).sumOf { milli(it) ?: 0L }
        if (sent + amount > released) return Outcome.Refused(OrderMessages.NOT_RELEASED)
        orders.insertShipment(newId(), order.id, quantity.trim())
        val status = if (sent + amount == released) "RECONCILIATION_PENDING" else "PARTIALLY_DISPATCHED"
        orders.updateOrderStatus(order.id, status)
        floor.audit(newId(), "DISPATCH", "SHIP", order.status, status, actor.userId, clock())
        return Outcome.Saved(order.copy(status = status))
    }

    fun shipments(actor: Actor, orderId: String): List<String> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return orders.shipped(orderId)
    }

    fun deliveryLines(actor: Actor, orderId: String): List<Pair<String, String>> {
        if (requireOrder(actor, orderId) == null) return emptyList()
        return orders.shipmentLines(orderId)
    }

    fun invoice(actor: Actor, orderId: String): OrderInvoice? {
        if (requireOrder(actor, orderId) == null) return null
        return orders.findInvoice(orderId)
    }

    fun invoiceTotals(actor: Actor, orderId: String): InvoiceTotals? {
        val order = requireOrder(actor, orderId) ?: return null
        return totals(actor.factoryId, order.id)
    }

    fun issueInvoice(actor: Actor, orderId: String, allowance: String): Outcome<OrderInvoice> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.CANNOT_CREATE)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (order.status != "RECONCILIATION_PENDING" && order.status != "CLOSED") {
            return Outcome.Refused(OrderMessages.ORDER_NOT_COMPLETE)
        }
        orders.findInvoice(order.id)?.let { return Outcome.Saved(it) }
        val defined = allowancePercent(allowance) ?: return Outcome.Refused(
            if (allowance.isBlank()) OrderMessages.ALLOWANCE_REQUIRED else OrderMessages.ALLOWANCE_RANGE,
        )
        val totals = totals(actor.factoryId, order.id)
        val variance = when {
            totals.deliveredUnit != YARN_UNIT || milli(totals.yarnTotal) == 0L -> "UNCOMPARED"
            else -> {
                val yarn = milli(totals.yarnTotal) ?: 0L
                val sent = milli(totals.deliveredTotal) ?: 0L
                val gap = if (yarn > sent) yarn - sent else sent - yarn
                val percent = gap * 1000 / yarn
                if (percent <= allowanceMilli(defined)) "WITHIN" else "OUTSIDE"
            }
        }
        val saved = OrderInvoice(
            newId(), actor.factoryId, order.id, totals.yarnTotal, totals.yarnUnit, totals.deliveredTotal, totals.deliveredUnit,
            defined, variance, clock().take(10), actor.userId,
        )
        orders.insertInvoice(saved)
        floor.audit(newId(), "INVOICE", "ISSUE", null, "${totals.yarnTotal} ${totals.yarnUnit} ${totals.deliveredTotal} ${totals.deliveredUnit} $defined", actor.userId, clock())
        return Outcome.Saved(saved)
    }

    fun closeOrder(actor: Actor, orderId: String, reason: String): Outcome<CustomerOrder> {
        if (!canCreate(actor)) return Outcome.Refused(OrderMessages.RECONCILIATION)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (nextStep(actor, orderId) != OrderStep.CLOSE) return Outcome.Refused(OrderMessages.RECONCILIATION)
        val note = reason.trim()
        if (note.isEmpty()) return Outcome.Refused(OrderMessages.REASON_REQUIRED)
        orders.updateOrderStatus(order.id, "CLOSED")
        floor.audit(newId(), "ORDER", "CLOSE", order.status, note, actor.userId, clock())
        return Outcome.Saved(order.copy(status = "CLOSED"))
    }

    private fun requireOrder(actor: Actor, orderId: String): CustomerOrder? {
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return null
        val order = orders.findOrder(orderId) ?: return null
        if (order.factoryId != actor.factoryId) return null
        return order
    }

    private fun scheduleReady(jobs: List<WeavingJob>): Boolean =
        jobs.isNotEmpty() && jobs.all {
            it.loomId.isNotBlank() && it.workerId.isNotBlank() && it.rateAmount.isNotBlank() && it.masterUserId != null
        }

    private fun canCreate(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "ORDER_COORDINATOR" }

    private fun canHold(actor: Actor): Boolean = canCreate(actor) || canWeave(actor)

    private fun canDeliver(actor: Actor): Boolean =
        canCreate(actor) || actor.roles.contains("DISPATCH_CLERK")

    private fun canSample(actor: Actor): Boolean =
        actor.roles.any { it == "SAMPLE_COORDINATOR" || it == "OWNER" }

    private fun canWeave(actor: Actor): Boolean =
        actor.roles.any { it == "WEAVING_MASTER" || it == "PRODUCTION_SUPERVISOR" }

    private fun mappingOpen(stage: String): Boolean =
        stage == "OPEN" || stage == "SCHEDULED" || stage == "YARN_PREPARATION" || stage == "LOOM_SETUP" || stage == "PRODUCTION"

    private fun canPlan(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "ORDER_COORDINATOR" || it == "WEAVING_MASTER" || it == "PRODUCTION_SUPERVISOR" }

    private fun canInspect(actor: Actor): Boolean =
        actor.roles.any { it == "QUALITY_INSPECTOR" || it == "PRODUCTION_SUPERVISOR" }

    private fun canRecord(actor: Actor): Boolean =
        actor.roles.any { it == "WEAVING_MASTER" || it == "QUALITY_INSPECTOR" || it == "PRODUCTION_SUPERVISOR" }

    private fun assignPerson(
        actor: Actor,
        orderId: String,
        userId: String,
        role: String,
        copy: (WeavingJob, String) -> WeavingJob,
    ): Outcome<WeavingJob> {
        if (!canPlan(actor)) return Outcome.Refused(if (role == "WEAVING_MASTER") OrderMessages.MASTER_REQUIRED else OrderMessages.INSPECTOR_REQUIRED)
        val order = requireOrder(actor, orderId) ?: return Outcome.Refused(FloorMessages.NO_FACTORY)
        val pending = orders.jobsFor(order.id).filter { job ->
            if (role == "WEAVING_MASTER") job.masterUserId == null else job.inspectorUserId == null
        }
        if (pending.isEmpty()) return Outcome.Refused(OrderMessages.NOT_READY)
        val person = orders.listStaff(actor.factoryId).firstOrNull { it.id == userId && it.role == role }
            ?: return Outcome.Refused(if (role == "WEAVING_MASTER") OrderMessages.MASTER_REQUIRED else OrderMessages.INSPECTOR_REQUIRED)
        var saved = pending.last()
        pending.forEach { job ->
            saved = copy(job, person.id)
            orders.updateJob(saved)
        }
        floor.audit(newId(), "ORDER", "ASSIGN", null, "${person.role} ${person.name}", actor.userId, clock())
        if (role == "WEAVING_MASTER" && scheduleReady(orders.jobsFor(order.id))) {
            orders.updateOrderStatus(order.id, "SCHEDULED")
        }
        return Outcome.Saved(saved)
    }

    private fun totals(factoryId: String, orderId: String): InvoiceTotals {
        val yarnTotal = yarnFor(factoryId, orderId).fold("0") { sum, receipt -> addDecimal(sum, receipt.quantity) }
        val deliveredTotal = orders.shipped(orderId).fold("0") { sum, quantity -> addDecimal(sum, quantity) }
        return InvoiceTotals(yarnTotal, YARN_UNIT, deliveredTotal, orders.lineFor(orderId)?.unit.orEmpty())
    }

    private fun variancePercent(raw: String): String? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d+)?$"""))) return null
        return value
    }

    private fun allowancePercent(raw: String): String? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d)?$"""))) return null
        val parts = value.split('.')
        val whole = parts[0].toIntOrNull() ?: return null
        val tenth = parts.getOrElse(1) { "0" }.toIntOrNull() ?: return null
        val scaled = whole * 10 + tenth
        if (scaled !in 50..100) return null
        return if (tenth == 0) whole.toString() else "$whole.$tenth"
    }

    private fun allowanceMilli(defined: String): Long {
        val parts = defined.split('.')
        val whole = parts[0].toLong()
        val tenth = parts.getOrElse(1) { "0" }.toLong()
        return whole * 10 + tenth
    }

    private fun milli(raw: String): Long? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d{1,3})?$"""))) return null
        val parts = value.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val fraction = parts.getOrElse(1) { "" }.padEnd(3, '0').toLongOrNull() ?: return null
        return whole * 1000 + fraction
    }

    private fun dateOrNull(raw: String): String? {
        val value = raw.trim()
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(value) ?: return null
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt()
        val day = match.groupValues[3].toInt()
        if (month !in 1..12) return null
        val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
        val days = when (month) {
            2 -> if (leap) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (day !in 1..days) return null
        return value
    }

    private fun multiplyDecimal(left: String, right: String): String? {
        val (leftValue, leftScale) = scaled(left) ?: return null
        val (rightValue, rightScale) = scaled(right) ?: return null
        return formatScaled(leftValue * rightValue, leftScale + rightScale)
    }

    private fun orderRate(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        return if (scaled(value) == null) null else value
    }

    private fun sameAmount(left: String, right: String): Boolean {
        val (leftValue, leftScale) = scaled(left) ?: return false
        val (rightValue, rightScale) = scaled(right) ?: return false
        val scale = maxOf(leftScale, rightScale)
        return leftValue * pow10(scale - leftScale) == rightValue * pow10(scale - rightScale)
    }

    private fun absoluteDifference(left: String, right: String): String =
        amountDifference(left, right).removePrefix("-")

    private fun compareScaled(left: String, right: String): Int {
        val (leftValue, leftScale) = scaled(left) ?: return 0
        val (rightValue, rightScale) = scaled(right) ?: return 0
        val scale = maxOf(leftScale, rightScale)
        val gap = leftValue * pow10(scale - leftScale) - rightValue * pow10(scale - rightScale)
        return gap.compareTo(0)
    }

    private fun multiplyDivide(left: String, right: String, divisor: String): String? {
        val (leftValue, leftScale) = scaled(left) ?: return null
        val (rightValue, rightScale) = scaled(right) ?: return null
        val (divisorValue, divisorScale) = scaled(divisor) ?: return null
        if (divisorValue == 0L) return null
        val numerator = leftValue * rightValue * pow10(divisorScale)
        val denominator = divisorValue * pow10(leftScale + rightScale)
        return divideScaled(numerator, denominator)
    }

    private fun divideScaled(numerator: Long, denominator: Long): String {
        val whole = numerator / denominator
        var remainder = numerator % denominator
        if (remainder == 0L) return whole.toString()
        val fraction = StringBuilder()
        var guard = 0
        while (remainder != 0L && guard < 6) {
            remainder *= 10
            fraction.append(remainder / denominator)
            remainder %= denominator
            guard++
        }
        val trimmed = fraction.toString().trimEnd('0')
        return if (trimmed.isEmpty()) whole.toString() else "$whole.$trimmed"
    }

    private fun addDecimal(left: String, right: String): String {
        val (leftValue, leftScale) = scaled(left) ?: return left
        val (rightValue, rightScale) = scaled(right) ?: return right
        val scale = maxOf(leftScale, rightScale)
        return formatScaled(leftValue * pow10(scale - leftScale) + rightValue * pow10(scale - rightScale), scale)
    }

    private fun scaled(raw: String): Pair<Long, Int>? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d+)?$"""))) return null
        val parts = value.split('.')
        val fraction = parts.getOrElse(1) { "" }
        val number = (parts[0] + fraction).toLongOrNull() ?: return null
        return number to fraction.length
    }

    private fun formatScaled(value: Long, scale: Int): String {
        if (scale == 0) return value.toString()
        val digits = value.toString().padStart(scale + 1, '0')
        val cut = digits.length - scale
        val fraction = digits.substring(cut).trimEnd('0')
        return if (fraction.isEmpty()) digits.substring(0, cut) else "${digits.substring(0, cut)}.$fraction"
    }

    private fun divideExact(numerator: Long, denominator: Long): String {
        val whole = numerator / denominator
        var remainder = numerator % denominator
        if (remainder == 0L) return whole.toString()
        val fraction = StringBuilder()
        var guard = 0
        while (remainder != 0L && guard < 6) {
            remainder *= 10
            fraction.append(remainder / denominator)
            remainder %= denominator
            guard++
        }
        return "$whole.$fraction".trimEnd('0')
    }

    private fun pow10(exponent: Int): Long {
        var result = 1L
        repeat(exponent) { result *= 10 }
        return result
    }
}
