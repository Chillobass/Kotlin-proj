package tenderhub.client

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.ktor.client.engine.okhttp.OkHttp

fun main() {
    val state = ClientState("http://localhost:8080", TenderApi(OkHttp.create { config { retryOnConnectionFailure(false) } }))
    try {
        application {
            val window = rememberWindowState(width = 1060.dp, height = 800.dp)
            Window(
                onCloseRequest = ::exitApplication,
                title = "TenderHub",
                state = window,
            ) {
                TenderHubApp(state, expandedWindow = window.placement != WindowPlacement.Floating)
            }
        }
    } finally {
        state.close()
    }
}
