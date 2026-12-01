package com.intentpay.ui.reflection

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.intentpay.domain.models.CategoryCatalog
import com.intentpay.ui.components.LocalCategoryCatalog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.intentpay.IntentPayApplication
import com.intentpay.data.repository.SyncWorker
import com.intentpay.ui.theme.IntentPayTheme
import java.util.concurrent.TimeUnit

class ReflectionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val transactionId = intent.getLongExtra("TRANSACTION_ID", -1L)
        val amount = intent.getDoubleExtra("AMOUNT", 0.0)
        
        val app = application as IntentPayApplication
        val factory = ReflectionViewModelFactory(app.transactionRepository, app.merchantMemory, transactionId)

        setContent {
            val catalog by app.categoryRepository.catalog.collectAsState(initial = CategoryCatalog.BuiltInOnly)
            IntentPayTheme {
              CompositionLocalProvider(LocalCategoryCatalog provides catalog) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: ReflectionViewModel = viewModel(factory = factory)
                    ReflectionScreen(
                        viewModel = viewModel,
                        amount = amount,
                        onFinish = { 
                            val constraints = Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .build()
                            val workRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                                .setConstraints(constraints)
                                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                                .build()
                            WorkManager.getInstance(this@ReflectionActivity).enqueue(workRequest)
                            finish() 
                        }
                    )
                }
              }
            }
        }
    }
}
