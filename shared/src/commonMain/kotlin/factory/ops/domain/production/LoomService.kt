package factory.ops.domain.production

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.WorkerLoomAssignment
import factory.ops.domain.catalog.newId

class LoomService(
    private val store: FloorStore,
    private val clock: () -> String = { "2026-12-03T00:00:00Z" },
) {
    fun registerLoom(actor: Actor, code: String, loomType: String): Outcome<LoomRecord> {
        if (!canRegister(actor)) return Outcome.Refused(FloorMessages.CANNOT_ADD_LOOM)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val number = code.trim()
        val type = loomType.trim()
        if (number.isEmpty()) return Outcome.Refused(FloorMessages.LOOM_NUMBER_REQUIRED)
        if (type.isEmpty()) return Outcome.Refused(FloorMessages.LOOM_TYPE_REQUIRED)
        if (store.findLoomByCode(actor.factoryId, number) != null) return Outcome.Refused(FloorMessages.LOOM_EXISTS)
        val now = clock()
        val loom = LoomRecord(newId(), actor.factoryId, number, type, "AVAILABLE")
        store.insertLoom(loom, now, actor.userId)
        store.audit(newId(), "LOOM", "REGISTER", null, "AVAILABLE $number", actor.userId, now)
        return Outcome.Saved(loom)
    }

    fun setLoomStatus(actor: Actor, loomId: String, status: String, now: String = clock()): Outcome<LoomRecord> {
        if (!canRegister(actor)) return Outcome.Refused(FloorMessages.CANNOT_ADD_LOOM)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        if (status !in setOf("AVAILABLE", "DOWN", "RETIRED")) return Outcome.Refused(FloorMessages.LOOM_UNASSIGNABLE)
        val loom = store.findLoom(loomId)
        if (loom == null || loom.factoryId != actor.factoryId) return Outcome.Refused(FloorMessages.LOOM_UNASSIGNABLE)
        if (status == "RETIRED" && store.hasOpenAllocation(loom.id, now)) {
            return Outcome.Refused(FloorMessages.LOOM_OPEN)
        }
        store.updateLoomStatus(loom.id, status)
        val saved = loom.copy(status = status)
        store.audit(newId(), "LOOM", "STATUS", loom.status, status, actor.userId, now)
        return Outcome.Saved(saved)
    }

    fun requireAssignable(actor: Actor, loomId: String): Outcome<LoomRecord> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val loom = store.findLoom(loomId)
        if (loom == null || loom.factoryId != actor.factoryId || loom.status != "AVAILABLE") {
            return Outcome.Refused(FloorMessages.LOOM_UNASSIGNABLE)
        }
        return Outcome.Saved(loom)
    }

    fun assignWorker(
        actor: Actor,
        workerId: String,
        loomId: String,
        startsOn: String,
        endsOn: String,
    ): Outcome<WorkerLoomAssignment> {
        if (!canAssign(actor)) return Outcome.Refused(FloorMessages.CANNOT_ASSIGN)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val start = dateOrNull(startsOn) ?: return Outcome.Refused(if (startsOn.isBlank()) FloorMessages.START_REQUIRED else FloorMessages.DATE_INVALID)
        val end = dateOrNull(endsOn) ?: return Outcome.Refused(if (endsOn.isBlank()) FloorMessages.END_REQUIRED else FloorMessages.DATE_INVALID)
        if (end < start) return Outcome.Refused(FloorMessages.DATE_ORDER)
        val worker = store.findParty(workerId)
        if (worker == null || worker.factoryId != actor.factoryId || worker.kind != "WORKER" || worker.status != "ACTIVE") {
            return Outcome.Refused(FloorMessages.WORKER_UNASSIGNABLE)
        }
        val loom = store.findLoom(loomId)
        if (loom == null || loom.factoryId != actor.factoryId || loom.status != "AVAILABLE") {
            return Outcome.Refused(FloorMessages.LOOM_UNASSIGNABLE)
        }
        if (store.countLoomOverlap(loomId, start, end) > 0) return Outcome.Refused(FloorMessages.LOOM_DATE_OVERLAP)
        val now = clock()
        val saved = WorkerLoomAssignment(newId(), actor.factoryId, worker.id, loom.id, start, end)
        store.insertWorkerLoom(saved)
        store.audit(newId(), "LOOM", "ASSIGN", null, "${worker.name} ${loom.code} $start $end", actor.userId, now)
        return Outcome.Saved(saved)
    }

    fun endAssignment(actor: Actor, assignmentId: String, reason: String): Outcome<WorkerLoomAssignment> {
        if (!canAssign(actor)) return Outcome.Refused(FloorMessages.CANNOT_ASSIGN)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val note = reason.trim()
        if (note.isEmpty()) return Outcome.Refused(FloorMessages.REASON_REQUIRED)
        val assignment = assignments(actor).firstOrNull { it.id == assignmentId } ?: return Outcome.Refused(FloorMessages.CANNOT_ASSIGN)
        val today = clock().take(10)
        if (today < assignment.startsOn) return Outcome.Refused(FloorMessages.DATE_ORDER)
        if (assignment.endsOn < today) return Outcome.Refused(FloorMessages.MAPPING_ENDED)
        store.updateWorkerLoomEnd(assignment.id, today, note)
        store.audit(newId(), "LOOM", "END", assignment.endsOn, "$today $note", actor.userId, clock())
        return Outcome.Saved(assignment.copy(endsOn = today, endReason = note))
    }

    fun assignmentsForWorker(actor: Actor, workerId: String): List<WorkerLoomAssignment> =
        assignments(actor).filter { it.workerId == workerId }

    fun assignmentsForLoom(actor: Actor, loomId: String): List<WorkerLoomAssignment> =
        assignments(actor).filter { it.loomId == loomId }

    fun assignedLoomIds(actor: Actor, today: String = clock().take(10)): Set<String> =
        assignments(actor).filter { it.startsOn <= today && today <= it.endsOn }.map { it.loomId }.toSet()

    fun list(actor: Actor): List<LoomRecord> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return store.listLooms(actor.factoryId)
    }

    fun loomCount(actor: Actor): Int = list(actor).count { it.status != "RETIRED" }

    private fun assignments(actor: Actor): List<WorkerLoomAssignment> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return store.listWorkerLooms(actor.factoryId)
    }

    private fun canRegister(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "FACTORY_ADMIN" }

    private fun canAssign(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "FACTORY_ADMIN" || it == "WEAVING_MASTER" || it == "PRODUCTION_SUPERVISOR" }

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
}
