package org.larpconnect.merkhet.buildlogic

import java.io.File

internal object GeneratedClassExclusions {
    fun isGeneratedClass(classRelativePath: String, generatedDir: File): Boolean {
        if (!classRelativePath.endsWith(".class") || !generatedDir.exists()) {
            return false
        }
        val withoutExt = classRelativePath.removeSuffix(".class")
        val dollarIndex = withoutExt.indexOf('$')
        val topLevelPath = if (dollarIndex >= 0) withoutExt.substring(0, dollarIndex) else withoutExt
        val expectedSuffix = "/$topLevelPath.java"
        return generatedDir.walkTopDown()
            .any { it.isFile && it.invariantSeparatorsPath.endsWith(expectedSuffix) }
    }
}
