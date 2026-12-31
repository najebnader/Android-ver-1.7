package com.example.solver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                App()
            }
        }
    }
}

@Composable
fun App() {
    var page by rememberSaveable { mutableStateOf("Equations") }
    val saved = rememberSaveableStateHolder()
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Menu(page, listOf("Equations", "Two equations", "Three equations", "Matrices", "Complex numbers", "Functions f, g", "Integrals", "Differential equations", "Geometry", "Coordinate geometry")) { page = it }
        saved.SaveableStateProvider(page) {
            when (page) {
                "Equations" -> EquationsPage()
                "Two equations" -> TwoPage()
                "Three equations" -> ThreePage()
                "Matrices" -> MatrixPage()
                "Complex numbers" -> ComplexPage()
                "Functions f, g" -> FunctionsPage()
                "Integrals" -> IntegralPage()
                "Differential equations" -> DifferentialPage()
                "Coordinate geometry" -> CoordinatePage()
                else -> GeometryPage()
            }
        }
    }
}
