package lu.fisch.canze.domain.logging

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogTest {

    @After
    fun reset() {
        AppLog.init(NoOpLogger)
    }

    @Test
    fun withoutALogger_loggingDoesNothingAndDoesNotFail() {
        AppLog.init(NoOpLogger)

        AppLog.d("nobody listens")
        AppLog.e(null, IllegalStateException("ignored"))
    }

    @Test
    fun afterInit_everyLevelGoesToTheLogger() {
        val recorder = RecordingLogger()
        AppLog.init(recorder)

        AppLog.v("v")
        AppLog.d("d")
        AppLog.i("i")
        AppLog.w("w")
        AppLog.e("e")

        assertEquals(listOf("V: v", "D: d", "I: i", "W: w", "E: e"), recorder.lines)
    }

    @Test
    fun initAgain_replacesTheLogger() {
        val first = RecordingLogger()
        val second = RecordingLogger()
        AppLog.init(first)
        AppLog.init(second)

        AppLog.d("to the second")

        assertTrue(first.lines.isEmpty())
        assertTrue(second.contains('D', "to the second"))
    }
}
