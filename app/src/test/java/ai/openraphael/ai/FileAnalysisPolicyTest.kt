package ai.openraphael.ai

import org.junit.Assert.*
import org.junit.Test

class FileAnalysisPolicyTest {
    @Test fun acceptsSupportedTextAndCodeMimeTypes() {
        FileAnalysisPolicy.validateMimeType("text/plain")
        FileAnalysisPolicy.validateMimeType("text/x-kotlin")
        FileAnalysisPolicy.validateMimeType("application/json")
        FileAnalysisPolicy.validateMimeType("application/xml")
    }

    @Test fun rejectsBinaryAndUnsupportedOfficeMimeTypes() {
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateMimeType("application/pdf") }
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateMimeType("application/vnd.openxmlformats-officedocument.wordprocessingml.document") }
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateMimeType("application/octet-stream") }
    }

    @Test fun acceptsSafeTextAndAddsExplicitReviewBoundary() {
        val result = FileAnalysisPolicy.validateContent(12, "fun main() = Unit", "Please review this file")
        assertTrue(result.contains("[User-selected file content — review before sending]"))
        assertTrue(result.endsWith("fun main() = Unit"))
    }

    @Test fun rejectsOversizedEmptyOrSensitiveFiles() {
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateContent(80_001, "hello", "") }
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateContent(0, " ", "") }
        assertThrows(IllegalArgumentException::class.java) { FileAnalysisPolicy.validateContent(40, "api_key: sk-example-secret-value", "") }
    }

    @Test fun rejectsComposerOverflow() {
        assertThrows(IllegalArgumentException::class.java) {
            FileAnalysisPolicy.validateContent(1, "x", "a".repeat(FileAnalysisPolicy.MAX_COMPOSER_CHARS))
        }
    }
}
