package factory.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import factory.ops.data.AppGraph
import factory.ops.data.auth.LocalAuth
import factory.ops.data.auth.SignInResult
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.FactoryMark
import factory.ops.ui.components.PinPad
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.shell.RoleShell
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Blue
import factory.ops.ui.theme.Canvas
import factory.ops.ui.theme.FactoryTheme
import factory.ops.ui.theme.FactoryType
import org.jetbrains.compose.resources.stringResource

@Composable
fun App(graph: AppGraph) {
    val localAuth = graph.localAuth
    var user by remember { mutableStateOf<factory.ops.data.auth.AuthenticatedUser?>(null) }
    var refresh by remember { mutableStateOf(0) }
    DisposableEffect(graph) {
        graph.setDatabaseListener { refresh += 1 }
        onDispose { graph.setDatabaseListener(null) }
    }
    FactoryTheme {
        val signedIn = user
        if (refresh < 0) return@FactoryTheme
        if (signedIn == null) {
            SignInScreen { pin ->
                val result = localAuth.signIn(pin)
                when (result) {
                    is SignInResult.Success -> user = result.user
                    SignInResult.InvalidCredentials -> Unit
                }
                result
            }
        } else {
            RoleShell(signedIn, graph.parties, graph.looms, graph.orders, graph.yarn, graph.pay) { user = null }
        }
    }
}

@Composable
private fun SignInScreen(onSignIn: (String) -> SignInResult) {
    var pin by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    AppBackHandler { }
    Column(
        Modifier.fillMaxSize().background(Canvas).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FactoryMark(stringResource(Res.string.sign_in_title), size = 72.dp)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(Res.string.sign_in_title), style = FactoryType.screenTitle.copy(color = Blue))
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(Res.string.sign_in_subtitle),
                style = FactoryType.meta,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(32.dp))
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(Res.string.pin), style = FactoryType.meta)
            PinPad(
                entered = pin.length,
                onDigit = { digit ->
                    if (pin.length >= 4) return@PinPad
                    val next = pin + digit
                    pin = next
                    failed = false
                    if (next.length == 4) {
                        failed = onSignIn(next) is SignInResult.InvalidCredentials
                        if (failed) pin = ""
                    }
                },
                onDelete = {
                    pin = pin.dropLast(1)
                    failed = false
                },
                deleteLabel = stringResource(Res.string.pin_delete),
            )
            if (failed) {
                Text(stringResource(Res.string.sign_in_failed), style = FactoryType.meta.copy(color = Bad))
            }
        }
    }
}
