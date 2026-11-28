package de.tiktak.cookbook.testing

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.robolectric.Shadows.shadowOf

/**
 * Registers the activity that hosts Compose tests. The test manifest that declares it
 * is only merged into debug builds, but CI runs the release unit tests.
 */
class RegisterComposeHostActivityRule : TestWatcher() {

    override fun starting(description: Description) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context.packageManager)
            .addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
    }
}
