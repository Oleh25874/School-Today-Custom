package com.schooltoday.app

import com.schooltoday.app.ui.viewmodel.ClassroomViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ClassroomDescriptionCleanTest {

    @Test
    fun `strips Google Classroom skip link and Google Account header block`() {
        val raw = """
            Перейти до основного контенту
            Обліковий запис Google
            Олег Головчук
            student24_8b2@lpml.com.ua
        """.trimIndent()

        assertEquals("", ClassroomViewModel.cleanAssignmentDescription(raw))
    }

    @Test
    fun `preserves real assignment instructions after stripping account header`() {
        val raw = """
            Перейти до основного контенту
            Обліковий запис Google
            Олег Головчук
            student24_8b2@lpml.com.ua
            Опрацювати параграф 14 і дати відповіді на питання 1-3.
        """.trimIndent()

        assertEquals(
            "Опрацювати параграф 14 і дати відповіді на питання 1-3.",
            ClassroomViewModel.cleanAssignmentDescription(raw),
        )
    }
}
