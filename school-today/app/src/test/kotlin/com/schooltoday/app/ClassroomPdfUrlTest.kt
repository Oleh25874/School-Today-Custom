package com.schooltoday.app

import com.schooltoday.app.ui.screens.ClassroomUrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassroomPdfUrlTest {

    @Test
    fun `resolves Google Drive file URL to direct download`() {
        val url = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/view?usp=drive_web"
        assertEquals(
            "https://drive.google.com/uc?export=download&id=1AbCdEfGhIjKlMnOpQrStUvWxYz",
            ClassroomUrlUtils.resolvePdfDownloadUrl(url),
        )
    }

    @Test
    fun `resolves Google Slides URL to PDF export`() {
        val url = "https://docs.google.com/presentation/d/1SlidesId12345/edit?usp=sharing"
        assertEquals(
            "https://docs.google.com/presentation/d/1SlidesId12345/export/pdf",
            ClassroomUrlUtils.resolvePdfDownloadUrl(url),
        )
    }

    @Test
    fun `resolves Google Docs URL to PDF export`() {
        val url = "https://docs.google.com/document/d/1DocsId98765/edit"
        assertEquals(
            "https://docs.google.com/document/d/1DocsId98765/export?format=pdf",
            ClassroomUrlUtils.resolvePdfDownloadUrl(url),
        )
    }

    @Test
    fun `passes direct PDF URL through and ignores regular Classroom pages`() {
        val pdfUrl = "https://example.org/files/lecture_01.pdf"
        assertEquals(pdfUrl, ClassroomUrlUtils.resolvePdfDownloadUrl(pdfUrl))
        assertNull(ClassroomUrlUtils.resolvePdfDownloadUrl("https://classroom.google.com/u/0/c/12345"))
        assertNull(ClassroomUrlUtils.resolvePdfDownloadUrl("https://meet.google.com/abc-defg-hij"))
    }
}
