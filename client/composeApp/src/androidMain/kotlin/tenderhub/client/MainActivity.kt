package tenderhub.client

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.ktor.client.engine.okhttp.OkHttp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val model = ViewModelProvider(this)[TenderHubViewModel::class.java]
        setContent {
            BackHandler(enabled = model.state.canGoBack || model.state.pending) {
                model.state.back()
            }
            TenderHubApp(model.state)
        }
    }
}

class TenderHubViewModel : ViewModel() {
    internal val state = ClientState("http://10.0.2.2:8080", TenderApi(OkHttp.create { config { retryOnConnectionFailure(false) } }))

    override fun onCleared() {
        state.close()
    }
}
