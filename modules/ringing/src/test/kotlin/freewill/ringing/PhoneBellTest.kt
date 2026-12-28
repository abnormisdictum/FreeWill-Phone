package freewill.ringing

import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class PhoneBellTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test @Config(sdk = [29, 33, 36]) fun `hears no ringing on a quiet phone, and can be stopped at any time`() {
        val bell = PhoneBell(context)
        assertFalse(bell.sounds)
        bell.stop()
        bell.ringOn()
        bell.stop()
    }
}
