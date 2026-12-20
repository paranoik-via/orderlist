package ru.zakazy.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.zakazy.app.ui.OrderListApp
import ru.zakazy.app.ui.theme.OrderListTheme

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
