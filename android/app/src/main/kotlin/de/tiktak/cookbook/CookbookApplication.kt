package de.tiktak.cookbook

import android.app.Application

class CookbookApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }
}
