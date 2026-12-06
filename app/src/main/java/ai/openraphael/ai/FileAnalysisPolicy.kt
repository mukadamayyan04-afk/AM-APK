package ai.openraphael.ai

object FileAnalysisPolicy {
    const val MAX_FILE_BYTES = 80_000
    const val MAX_COMPOSER_CHARS = 90_000

    fun validateMimeType(mimeType: String) {
        val mime = mimeType.substringBefore(';').trim().lowercase()
        require(mime.startsWith("text/") || mime == "application/json" || mime == "application/xml") {
            "Only plain-text, source-code, Markdown and JSON files are supported. PDF/Office parsing is not enabled."
        }
    }

    fun validateContent(byteCount: Int, content: String, currentDraft: String): String {
        require(byteCount in 0..MAX_FILE_BYTES) { "File is larger than the 80 KB analysis limit." }
        require(content.isNotBlank()) { "The selected file is empty." }
        require(!SensitiveContentGuard.containsLikelySensitiveData(content)) {
            "This file appears to contain credentials or sensitive identifiers; it was not added."
        }
        val combined = currentDraft + "\n\n[User-selected file content — review before sending]\n" + content
        require(combined.length <= MAX_COMPOSER_CHARS) { "Remove some draft text before attaching this file." }
        return combined
    }
}
