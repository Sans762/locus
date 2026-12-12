package ai.doubleassistant

import android.app.Application

class DoubleApplication : Application() {
    val modelRuntime: LocalModelRuntime by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LocalModelRuntime(applicationContext)
    }
}
