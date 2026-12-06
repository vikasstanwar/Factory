package factory.ops.data.auth

import factory.ops.db.FactoryDatabase

data class AuthenticatedUser(
    val id: String,
    val loginName: String,
    val displayName: String,
    val roles: Set<String>,
    val factoryId: String,
)

data class PilotUser(
    val id: String,
    val loginName: String,
    val displayName: String,
    val roleCode: String,
    val pin: String,
)

sealed interface SignInResult {
    data class Success(val user: AuthenticatedUser) : SignInResult
    data object InvalidCredentials : SignInResult
}

class LocalAuth(private val database: FactoryDatabase) {
    fun seedPilotData() {
        database.transaction {
            database.identityQueries.insertFactoryIgnore(
                id = PILOT_FACTORY_ID,
                code = "PILOT",
                name = "Pilot Weaving Factory",
                status = "ACTIVE",
                created_at = CREATED_AT,
            )
            ROLE_NAMES.forEach { (code, name) ->
                database.identityQueries.insertRoleIgnore(code, name)
            }
            PILOT_USERS.forEach { pilot ->
                val pinHash = hashPassword(pilot.pin)
                if (database.identityQueries.findUserByLogin(pilot.loginName).executeAsOneOrNull() == null) {
                    database.identityQueries.insertUser(
                        id = pilot.id,
                        login_name = pilot.loginName,
                        display_name = pilot.displayName,
                        password_hash = pinHash,
                        status = "ACTIVE",
                        created_at = CREATED_AT,
                    )
                    database.identityQueries.grantFactoryAccessIgnore(
                        user_id = pilot.id,
                        factory_id = PILOT_FACTORY_ID,
                        role_code = pilot.roleCode,
                        created_at = CREATED_AT,
                    )
                } else {
                    database.identityQueries.updatePasswordHash(
                        password_hash = pinHash,
                        login_name = pilot.loginName,
                    )
                }
            }
        }
    }

    fun signIn(pin: String): SignInResult {
        if (pin.length != PIN_LENGTH || pin.any { !it.isDigit() }) {
            return SignInResult.InvalidCredentials
        }
        val matches = database.identityQueries.findUsersByPasswordHash(hashPassword(pin)).executeAsList()
            .filter { it.status == "ACTIVE" }
        val user = matches.singleOrNull() ?: return SignInResult.InvalidCredentials
        val roles = database.identityQueries.findRolesForUser(user.id).executeAsList().toSet()
        val factoryId = database.identityQueries.findFactoriesForUser(user.id).executeAsList().firstOrNull()
            ?: return SignInResult.InvalidCredentials
        return SignInResult.Success(
            AuthenticatedUser(user.id, user.login_name, user.display_name, roles, factoryId),
        )
    }

    private companion object {
        const val PILOT_FACTORY_ID = "factory-pilot"
        const val CREATED_AT = "2026-12-02T00:00:00Z"
        const val PIN_LENGTH = 4
        val PILOT_USERS = listOf(
            PilotUser("user-owner", "owner", "Factory Owner", "OWNER", "1001"),
            PilotUser("user-coordinator", "coordinator", "Order Coordinator", "ORDER_COORDINATOR", "1002"),
            PilotUser("user-sample", "sample", "Sample Coordinator", "SAMPLE_COORDINATOR", "1003"),
            PilotUser("user-procurement", "procurement", "Procurement", "PROCUREMENT", "1004"),
            PilotUser("user-store", "store", "Storekeeper", "STOREKEEPER", "1005"),
            PilotUser("user-processing", "processing", "Processing Coordinator", "PROCESSING_COORDINATOR", "1006"),
            PilotUser("user-preparation", "preparation", "Preparation Supervisor", "PREPARATION_SUPERVISOR", "1007"),
            PilotUser("user-master", "master", "Weaving Master", "WEAVING_MASTER", "1008"),
            PilotUser("user-worker", "worker", "Artisan", "WORKER", "1009"),
            PilotUser("user-inspector", "inspector", "Quality Inspector", "QUALITY_INSPECTOR", "1010"),
            PilotUser("user-finishing", "finishing", "Finishing Operator", "FINISHING_OPERATOR", "1011"),
            PilotUser("user-dispatch", "dispatch", "Dispatch Clerk", "DISPATCH_CLERK", "1012"),
            PilotUser("user-accounts", "accounts", "Accounts", "ACCOUNTS_PAYROLL", "1013"),
            PilotUser("user-admin", "admin", "Factory Admin", "FACTORY_ADMIN", "1014"),
            PilotUser("user-sysadmin", "sysadmin", "System Admin", "SYSTEM_ADMIN", "1015"),
        )
        val ROLE_NAMES = listOf(
            "OWNER" to "Owner / management",
            "ORDER_COORDINATOR" to "Customer/order coordinator",
            "SAMPLE_COORDINATOR" to "Sample/design coordinator",
            "PROCUREMENT" to "Procurement",
            "STOREKEEPER" to "Storekeeper",
            "PROCESSING_COORDINATOR" to "External processing coordinator",
            "PREPARATION_SUPERVISOR" to "Warping/preparation supervisor",
            "WEAVING_MASTER" to "Weaving master/supervisor",
            "WORKER" to "Artisan/worker",
            "QUALITY_INSPECTOR" to "Quality inspector",
            "FINISHING_OPERATOR" to "Finishing/packing operator",
            "DISPATCH_CLERK" to "Dispatch clerk",
            "ACCOUNTS_PAYROLL" to "Accounts/payroll",
            "FACTORY_ADMIN" to "Factory admin",
            "SYSTEM_ADMIN" to "System admin",
        )
    }
}

expect fun hashPassword(value: String): String
