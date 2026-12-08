package factory.ops.domain.yarn

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.newId
import factory.ops.domain.orders.CustomerOrder

class YarnService(
    private val yarn: YarnStore,
    private val floor: FloorStore,
    private val findOrder: (String) -> CustomerOrder?,
    private val clock: () -> String = { "2026-12-03T00:00:00Z" },
) {
    fun receipts(actor: Actor): List<YarnReceipt> {
        if (!canReceive(actor) || !floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return yarn.list(actor.factoryId)
    }

    fun receive(
        actor: Actor,
        partyId: String,
        orderId: String,
        lot: String,
        quantity: String,
        key: String,
        yarnType: String = "",
        quality: String = "",
        color: String = "",
        count: String = "",
        form: String = "",
        image: ByteArray? = null,
        vehicleNumber: String = "",
        driverName: String = "",
        driverPhone: String = "",
        price: String = "",
    ): Outcome<YarnReceipt> {
        if (!canReceive(actor)) return Outcome.Refused(YarnMessages.CANNOT_RECEIVE)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val existing = yarn.findByKey(actor.factoryId, key)
        if (existing != null) return Outcome.Saved(existing)
        val party = floor.findParty(partyId)
        if (party == null || party.factoryId != actor.factoryId || party.kind != "CUSTOMER" || party.status != "ACTIVE") {
            return Outcome.Refused(FloorMessages.PARTY_UNUSABLE)
        }
        val order = findOrder(orderId)
        if (order == null || order.factoryId != actor.factoryId || order.partyId != party.id) {
            return Outcome.Refused(YarnMessages.ORDER_REQUIRED)
        }
        val lotName = lot.trim()
        if (lotName.isEmpty()) return Outcome.Refused(YarnMessages.LOT_REQUIRED)
        val amount = quantity.trim()
        val measured = milli(amount) ?: return Outcome.Refused(YarnMessages.QUANTITY_REQUIRED)
        if (measured == 0L) return Outcome.Refused(YarnMessages.QUANTITY_REQUIRED)
        val priced = yarnRate(price) ?: return Outcome.Refused(
            if (price.trim().isEmpty()) YarnMessages.PRICE_REQUIRED else YarnMessages.PRICE_INVALID,
        )
        val day = clock().take(10)
        val receipt = YarnReceipt(
            newId(), actor.factoryId, party.id, lotName, amount, YARN_UNIT, PARTY_YARN, day, actor.userId, key,
            yarnType.trim().ifEmpty { null }, quality.trim().ifEmpty { null }, color.trim().ifEmpty { null },
            count.trim().ifEmpty { null }, form.trim().ifEmpty { null }, image?.takeIf { it.isNotEmpty() },
            vehicleNumber.trim().ifEmpty { null }, driverName.trim().ifEmpty { null }, driverPhone.trim().ifEmpty { null },
            order.id, priced,
        )
        yarn.insert(receipt, newId())
        floor.audit(newId(), "YARN", "RECEIVE", null, "$amount $YARN_UNIT $lotName", actor.userId, clock())
        return Outcome.Saved(receipt)
    }

    private fun yarnRate(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (!value.matches(Regex("""^\d+(?:\.\d+)?$"""))) return null
        return value
    }

    private fun canReceive(actor: Actor): Boolean =
        actor.roles.any { it == "STOREKEEPER" || it == "PROCUREMENT" || it == "OWNER" || it == "WEAVING_MASTER" || it == "PRODUCTION_SUPERVISOR" }

    private fun milli(raw: String): Long? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d{1,3})?$"""))) return null
        val parts = value.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val fraction = parts.getOrElse(1) { "" }.padEnd(3, '0').toLongOrNull() ?: return null
        return whole * 1000 + fraction
    }
}
