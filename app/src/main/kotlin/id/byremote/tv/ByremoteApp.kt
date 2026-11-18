package id.byremote.tv

import android.app.Application

class ByremoteApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
