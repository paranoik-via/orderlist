package com.cherenkov.orderlist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cherenkov.orderlist.ui.OrderListApp
import com.cherenkov.orderlist.ui.theme.OrderListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            OrderListTheme {
                OrderListApp()
            }
        }
    }
}
