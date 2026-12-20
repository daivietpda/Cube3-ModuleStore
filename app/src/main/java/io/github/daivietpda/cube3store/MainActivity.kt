package io.github.daivietpda.cube3store

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.topjohnwu.superuser.Shell
import io.github.daivietpda.cube3store.ui.Cube3Theme
import io.github.daivietpda.cube3store.ui.StoreApp
import io.github.daivietpda.cube3store.ui.StoreViewModel

class Cube3App : Application() {
    override fun onCreate() {
        super.onCreate()
        Shell.enableVerboseLogging = BuildConfig.DEBUG
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setTimeout(20)
        )
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: StoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Cube3Theme {
                StoreApp(viewModel)
            }
        }
    }
}
