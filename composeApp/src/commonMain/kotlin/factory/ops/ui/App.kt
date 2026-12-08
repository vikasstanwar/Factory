package factory.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import factory.ops.data.AppGraph
import factory.ops.data.auth.LocalAuth
import factory.ops.data.auth.SignInResult
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.FactoryMark
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.shell.RoleShell
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Blue
import factory.ops.ui.theme.Canvas
import factory.ops.ui.theme.FactoryTheme
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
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
    val pinFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        pinFocus.requestFocus()
        keyboard?.show()
    }
    AppBackHandler { }
    Column(
        Modifier
            .fillMaxSize()
            .background(Canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        FactoryMark(stringResource(Res.string.sign_in_title), size = 72.dp)
        Spacer(Modifier.height(16.dp))
        PageText(stringResource(Res.string.sign_in_title), style = FactoryType.screenTitle.copy(color = Blue))
        Spacer(Modifier.height(8.dp))
        PageText(
            stringResource(Res.string.sign_in_subtitle),
            style = FactoryType.meta,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        PageText(stringResource(Res.string.pin), style = FactoryType.meta)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = pin,
            onValueChange = { typed ->
                val next = typed.filter { it.isDigit() }.take(4)
                if (next == pin) return@BasicTextField
                pin = next
                failed = false
                if (next.length == 4) {
                    failed = onSignIn(next) is SignInResult.InvalidCredentials
                    if (failed) pin = ""
                }
            },
            singleLine = true,
            textStyle = FactoryType.body.copy(color = Color.Transparent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.focusRequester(pinFocus),
            decorationBox = { inner ->
                Box {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) { index ->
                            val filled = index < pin.length
                            val current = index == pin.length
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceWhite)
                                    .border(
                                        width = if (current) 2.dp else 1.dp,
                                        color = if (current) Action else Line,
                                        shape = RoundedCornerShape(8.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (filled) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Ink))
                                }
                            }
                        }
                    }
                    Box(Modifier.matchParentSize().alpha(0f)) { inner() }
                }
            },
        )
        if (failed) {
            Spacer(Modifier.height(8.dp))
            PageText(stringResource(Res.string.sign_in_failed), style = FactoryType.meta.copy(color = Bad))
        }
    }
}
