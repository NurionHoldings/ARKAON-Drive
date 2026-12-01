package kr.nurion.arkaon.drive

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kr.nurion.arkaon.drive.ui.ArkaonTheme
import kr.nurion.arkaon.drive.ui.DriveApp

class MainActivity : ComponentActivity() {
    private var wakeNonce by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wakeNonce = intent.getLongExtra(AppLinks.EXTRA_NONCE, 0L)
        setContent {
            val model: DriveViewModel = viewModel()
            val state by model.ui.collectAsStateWithLifecycle()
            val token = wakeNonce
            val pending = remember { mutableStateOf<(() -> Unit)?>(null) }
            val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                model.refresh()
                pending.value?.invoke()
                pending.value = null
            }
            val owner = LocalLifecycleOwner.current
            DisposableEffect(owner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) model.refresh()
                }
                owner.lifecycle.addObserver(observer)
                onDispose { owner.lifecycle.removeObserver(observer) }
            }
            LaunchedEffect(token) {
                if (token == 0L) return@LaunchedEffect
                val query = intent.getStringExtra(AppLinks.EXTRA_QUERY)
                intent.removeExtra(AppLinks.EXTRA_NONCE)
                intent.removeExtra(AppLinks.EXTRA_QUERY)
                val start = { model.beginFromWake(query) }
                val missing = model.missingPermissions(includeWake = false)
                if (missing.isEmpty()) start() else {
                    pending.value = start
                    launcher.launch(missing)
                }
            }
            ArkaonTheme {
                DriveApp(
                    state = state,
                    model = model,
                    onNeedPermissions = { includeWake, includeLocation, after ->
                        val missing = model.missingPermissions(includeWake, includeLocation)
                        if (missing.isEmpty()) after() else {
                            pending.value = after
                            launcher.launch(missing)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        wakeNonce = intent.getLongExtra(AppLinks.EXTRA_NONCE, wakeNonce + 1)
    }
}
