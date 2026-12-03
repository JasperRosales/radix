package com.reqtree.ui.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.reqtree.service.ActionError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where view-model work runs. The app uses the Swing UI thread and the IO pool; headless
 * previews swap both for Unconfined so everything completes synchronously before a frame is drawn.
 */
object AppDispatchers {
    var main: CoroutineDispatcher = Dispatchers.Main
        private set
    var io: CoroutineDispatcher = Dispatchers.IO
        private set
    var preview = false
        private set

    fun usePreview() {
        main = Dispatchers.Unconfined
        io = Dispatchers.Unconfined
        preview = true
    }
}

/** Holds a screen's state and runs its database work off the UI thread. */
abstract class ViewModel(protected val app: AppState) : AutoCloseable {
    protected val scope = CoroutineScope(SupervisorJob() + AppDispatchers.main)

    /** Runs [work] on the IO dispatcher, then [done] on the UI thread. Errors become a toast. */
    protected fun <T> launch(work: () -> T, onError: ((Throwable) -> Unit)? = null, done: (T) -> Unit = {}): Job = scope.launch {
        try {
            val result = withContext(AppDispatchers.io) { work() }
            done(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (e !is ActionError) e.printStackTrace()
            onError?.invoke(e) ?: app.toasts.error(e.userMessage())
        }
    }

    override fun close() = scope.cancel()
}

fun Throwable.userMessage(): String = when (this) {
    is ActionError -> message ?: "That didn't work."
    else -> "Something went wrong: ${message ?: this::class.simpleName}. Try again."
}

/** Creates a view-model for this place in the UI and closes it when the screen leaves. */
@Composable
fun <VM : ViewModel> rememberViewModel(vararg keys: Any?, create: () -> VM): VM {
    val vm = remember(*keys) { create() }
    DisposableEffect(vm) { onDispose { vm.close() } }
    return vm
}
