package com.sofi.book.reader.api

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentFactory
import androidx.fragment.compose.AndroidFragment

/**
 * Inserta un Fragment de Readium (EPUB o PDF) dentro de un árbol Compose.
 *
 * `fragment-compose` se encarga del ciclo de vida y de la restauración; aquí
 * solo instalamos la [FragmentFactory] de Readium, que es la que conoce los
 * constructores con argumentos de sus navigators.
 */
@Composable
fun <T : Fragment> FragmentReaderHost(
    fragmentClass: Class<T>,
    factory: FragmentFactory,
    onFragmentReady: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val fragmentManager = remember(context) {
        context.findFragmentActivity().supportFragmentManager
    }
    val previousFactory = remember(fragmentManager) { fragmentManager.fragmentFactory }

    DisposableEffect(fragmentManager, factory) {
        fragmentManager.fragmentFactory = factory
        onDispose { fragmentManager.fragmentFactory = previousFactory }
    }

    AndroidFragment(
        clazz = fragmentClass,
        modifier = modifier,
        onUpdate = onFragmentReady,
    )
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> error("sofi-book necesita un FragmentActivity para los lectores Readium")
}
