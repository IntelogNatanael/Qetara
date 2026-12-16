package com.example.wifidrop.pc

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopFileSelectionTest {
    @Test
    fun windowsPathCasingDoesNotSelectTheSameFileTwice() {
        assumeTrue(File("report.pdf") == File("REPORT.PDF"))
        val original = File("report.pdf")
        val accumulated = mergeDesktopFileSelections(
            existing = listOf(original),
            added = listOf(File("REPORT.PDF"), File("notes.txt"))
        )
        assertEquals(listOf(original, File("notes.txt")), accumulated)
    }

    @Test
    fun sequentialSelectionsAccumulateInTheirOriginalOrder() {
        val first = listOf(File("photo.jpg"), File("report.pdf"))
        val accumulated = mergeDesktopFileSelections(
            existing = first,
            added = listOf(File("notes.txt"), File("diagram.png"))
        )

        assertEquals(
            listOf("photo.jpg", "report.pdf", "notes.txt", "diagram.png"),
            accumulated.map(File::getName)
        )
    }

    @Test
    fun selectingTheSameFileAgainDoesNotDuplicateIt() {
        val accumulated = mergeDesktopFileSelections(
            existing = listOf(File("photo.jpg"), File("report.pdf")),
            added = listOf(File("report.pdf"), File("photo.jpg"), File("notes.txt"), File("notes.txt"))
        )

        assertEquals(listOf("photo.jpg", "report.pdf", "notes.txt"), accumulated.map(File::getName))
    }

    @Test
    fun removingOneAttachmentKeepsOtherFilesWithTheSameNameAndTheirOrder() {
        val first = File("first/report.pdf")
        val second = File("second/report.pdf")
        val last = File("notes.txt")
        val remaining = removeDesktopSelectedFile(listOf(first, second, last), File("first/../first/report.pdf"))

        assertEquals(listOf(second, last), remaining)
        assertEquals(listOf(second, last, first), mergeDesktopFileSelections(remaining, listOf(first)))
    }

    @Test
    fun removingTheLastAttachmentDoesNotDeleteItsSource() {
        val original = java.nio.file.Files.createTempFile("qetara-selection-", ".txt").toFile()
        try {
            original.writeText("Original que debe conservarse")
            assertEquals(emptyList<File>(), removeDesktopSelectedFile(listOf(original), original.absoluteFile))
            assertEquals("Original que debe conservarse", original.readText())
        } finally {
            original.delete()
        }
    }

    @Test
    fun windowsCaseDifferencesDoNotLeaveAnAttachmentBehind() {
        assumeTrue(File("report.pdf") == File("REPORT.PDF"))
        assertEquals(emptyList<File>(), removeDesktopSelectedFile(listOf(File("report.pdf")), File("REPORT.PDF")))
    }
}
