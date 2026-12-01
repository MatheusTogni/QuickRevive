package com.quickrevive.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.quickrevive.app.AppContainer
import com.quickrevive.app.QuickReviveApp

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as QuickReviveApp).container

/** Cria (ou recupera) um ViewModel com acesso ao [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}
