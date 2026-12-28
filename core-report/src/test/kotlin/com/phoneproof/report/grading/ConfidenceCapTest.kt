package com.phoneproof.report.grading

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfidenceCapTest {

    @Test
    fun `each coverage boundary picks the documented ceiling`() {
        val expected = mapOf(
            0.34 to Grade.D,
            0.35 to Grade.C,
            0.53 to Grade.C,
            0.54 to Grade.B,
            0.69 to Grade.B,
            0.84 to Grade.B,
            0.85 to null,
        )

        assertEquals(expected, expected.keys.associateWith { GradingConfig.DEFAULT.capFor(it)?.maxGrade })
    }
}
