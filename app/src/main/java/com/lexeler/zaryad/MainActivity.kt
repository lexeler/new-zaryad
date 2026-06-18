package com.lexeler.zaryad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lexeler.zaryad.ui.ZaryadRoot
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.theme.ZaryadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZaryadTheme {
                val vm: ZaryadViewModel = viewModel()
                ZaryadRoot(vm)
            }
        }
    }
}
