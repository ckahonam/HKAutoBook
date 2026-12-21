package com.example.hkautobook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.example.hkautobook.ui.MainViewModel
import com.example.hkautobook.ui.navigation.AppNavigation
import com.example.hkautobook.ui.theme.HKAutoBookTheme
import com.example.hkautobook.util.CsvExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val createCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val transactions = viewModel.getAllTransactionsForExport()
            val result = withContext(Dispatchers.IO) {
                CsvExporter.exportToUri(applicationContext, uri, transactions)
            }
            result.onSuccess { count ->
                viewModel.postMessage("✅ 已成功匯出 $count 筆紀錄至 CSV")
            }.onFailure { err ->
                viewModel.postMessage("匯出失敗：${err.localizedMessage ?: "未知錯誤"}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HKAutoBookTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(
                        viewModel = viewModel,
                        onExportCsvClick = {
                            createCsvLauncher.launch(CsvExporter.suggestFileName())
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}
