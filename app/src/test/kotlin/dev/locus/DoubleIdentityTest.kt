package dev.locus

import android.app.Application
import android.content.res.Resources
import dev.locus.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DoubleIdentityTest {
    private val resources: Resources get() = RuntimeEnvironment.getApplication().resources

    @Test
    fun `launcher and Android entry points use Double identity`() {
        assertEquals("Double", resources.getString(R.string.app_name))
        assertEquals("Ask Double", resources.getString(R.string.tile_ask))
        assertEquals("Double", resources.getString(R.string.assist_label))
        assertEquals("Double", resources.getString(R.string.process_text_label))
        assertEquals("Double automation", resources.getString(R.string.automation_label))
    }

    @Test
    @Config(qualifiers = "th")
    fun `Thai is listed as a supported app locale`() {
        assertEquals("ไทย", resources.getString(R.string.locale_name))
        // Brand names stay the same across locales.
        assertEquals("Double", resources.getString(R.string.app_name))
    }
}
