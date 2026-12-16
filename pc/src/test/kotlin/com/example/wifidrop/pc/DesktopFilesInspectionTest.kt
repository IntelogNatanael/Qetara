package com.example.wifidrop.pc

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopFilesInspectionTest {
    @get:org.junit.Rule val language = desktopTestLanguage("es-PE")

    @Test
    fun movingASelectedFileIdentifiesItsNameAndHowToRecover() {
        val root = Files.createTempDirectory("qetara-inspection-").toFile()
        val source = File(root, "informe.txt")
        val moved = File(root, "movido.txt")
        try {
            source.writeText("Contenido original")
            val selected = listOf(source)
            assertNull(DesktopFilesInspection(selected, selected.map(::inspectDesktopSelectedFile)).sendIssue)
            Files.move(source.toPath(), moved.toPath())
            val inspected = DesktopFilesInspection(selected, selected.map(::inspectDesktopSelectedFile))
            assertEquals(DesktopSelectedFileProblem.MISSING, inspected.detailFor(source)?.problem)
            assertTrue(inspected.sendIssue!!.contains("informe.txt"))
            assertTrue(inspected.sendIssue!!.contains("quítalo"))
            assertEquals("Contenido original", moved.readText())
        } finally {
            source.delete()
            moved.delete()
            root.delete()
        }
    }

    @Test
    fun anUnreadableFileIsNotPresentedAsAnEmptyReadyFile() {
        val file = object : File("privado.txt") {
            override fun exists() = true
            override fun isFile() = true
            override fun canRead() = false
            override fun length(): Long = error("Size should not be read for an unavailable source")
        }
        val info = inspectDesktopSelectedFile(file)
        assertEquals(DesktopSelectedFileProblem.UNREADABLE, info.problem)
        assertNull(info.bytes)
        assertTrue(DesktopFilesInspection(listOf(file), listOf(info)).sendIssue!!.contains("privado.txt: no se puede leer"))
    }

    @Test
    fun filesystemPermissionChecksCanFailWithoutBreakingTheWorkspace() {
        val file = object : File("protegido.txt") {
            override fun exists(): Boolean = throw SecurityException("Access denied")
        }
        assertEquals(DesktopSelectedFileProblem.UNREADABLE, inspectDesktopSelectedFile(file).problem)
    }

    @Test
    fun readingFeedbackAndRowsDoesNotProbeFilesAgain() {
        var probes = 0
        val file = object : File("informe.txt") {
            override fun exists(): Boolean { probes++; return true }
            override fun isFile(): Boolean { probes++; return true }
            override fun canRead(): Boolean { probes++; return true }
            override fun length(): Long { probes++; return 42L }
        }
        val inspected = DesktopFilesInspection(listOf(file), listOf(inspectDesktopSelectedFile(file)))
        val initialProbes = probes
        repeat(100) {
            assertNull(inspected.sendIssue)
            assertEquals(42L, inspected.detailFor(file.absoluteFile)?.bytes)
        }
        assertEquals(initialProbes, probes)
    }

    @Test
    fun aNewSelectionWaitsForInspectionAndDoesNotReuseEarlierSuccess() {
        val original = File("primero.txt")
        val originalInspection = DesktopFilesInspection(listOf(original), listOf(DesktopSelectedFileInfo(original, 0L)))
        assertNull(originalInspection.sendIssue)
        assertEquals("Comprobando los archivos seleccionados…", DesktopFilesInspection(listOf(File("nuevo.txt"))).sendIssue)
        assertEquals("Selecciona al menos un archivo.", DesktopFilesInspection(emptyList()).sendIssue)
    }
}
