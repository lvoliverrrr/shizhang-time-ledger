package com.shizhang.ledger.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.shizhang.ledger.data.AndroidStorageFile
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.ui.App
import com.shizhang.ledger.ui.AppViewModel

class MainActivity : ComponentActivity() {

    private var vm: AppViewModel? = null

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val host = AndroidHost(applicationContext) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                try {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (t: Throwable) {
                }
            }
        }
        val repo = LedgerRepo(AndroidStorageFile(applicationContext))
        val vault = AndroidKeystoreVault(applicationContext)
        val model = AppViewModel(repo, host, vault = vault)
        vm = model

        setContent {
            App(model)
        }
    }

    override fun onResume() {
        super.onResume()
        vm?.onForeground()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val model = vm
        if (model != null && model.handleBack()) return
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }
}