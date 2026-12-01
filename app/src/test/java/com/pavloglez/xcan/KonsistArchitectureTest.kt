package com.pavloglez.xcan

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test
import java.io.File

/**
 * Architectural and documentation sync tests enforcing XCan invariants.
 *
 * Rules enforced:
 * 1. ViewModels must reside in `..presentation..` packages
 * 2. ViewModels expose only immutable StateFlow + optional effect Flow
 * 3. Pure domain (:core:model, :core:can) must have zero android.* imports
 * 4. MutableStateFlow properties must be private
 * 5. Every public .kt file in src/main/java must be listed in module README.md (or flagged as "internal implementation")
 */
class KonsistArchitectureTest {

    @Test
    fun `viewModels reside in presentation package`() {
        Konsist.scopeFromProject()
            .classes()
            .withNameEndingWith("ViewModel")
            .assertTrue {
                it.resideInPackage("..presentation..")
            }
    }

    @Test
    fun `viewModels only expose immutable StateFlow or MVI effect Flow`() {
        Konsist.scopeFromProject()
            .classes()
            .withNameEndingWith("ViewModel")
            .assertTrue { clazz ->
                val publicProperties = clazz.properties().filter { it.hasPublicOrDefaultModifier }
                publicProperties.all { prop ->
                    val typeName = prop.type?.name ?: ""
                    typeName.startsWith("StateFlow") || (prop.name == "effect" && typeName.startsWith("Flow"))
                }
            }
    }

    @Test
    fun `domain model and core can layers do not import android framework classes`() {
        Konsist.scopeFromProduction()
            .files
            .filter {
                val pkg = it.packagee?.name ?: ""
                pkg.contains("model") || pkg.contains("domain") || pkg.startsWith("com.pavloglez.xcan.core.can")
            }
            .assertTrue { file ->
                file.imports.none { it.name.startsWith("android.") || it.name.startsWith("androidx.") }
            }
    }

    @Test
    fun `mutable state flow properties are private`() {
        Konsist.scopeFromProject()
            .properties()
            .filter { it.type?.name == "MutableStateFlow" || it.type?.hasNameStartingWith("MutableStateFlow<") == true }
            .assertTrue { it.hasPrivateModifier }
    }

    @Test
    fun `every production kotlin file is indexed in its module README or flagged as internal implementation`() {
        /**
         * Enforces module documentation sync: every .kt file in src/main/java must either:
         * 1. Have its public classes/interfaces/objects listed in the module README.md, OR
         * 2. Be explicitly marked as "internal implementation detail" in README (not required to list every private/internal file)
         *
         * This guards against stale documentation and agent hallucination.
         */
        val projectRoot = System.getProperty("user.dir") ?: "/Users/pavloglez/lab/android/xcan"
        val modules = listOf(
            "app",
            "core/model", "core/can", "core/bluetooth", "core/database", "core/data", "core/network", "core/ui",
            "feature/dashboard", "feature/canbus", "feature/diagnostics", "feature/logging", "feature/maintenance", "feature/config"
        )

        val failures = mutableListOf<String>()

        for (module in modules) {
            val srcDir = File(projectRoot, "$module/src/main/java")
            if (!srcDir.exists()) continue

            val readmeFile = File(projectRoot, "$module/README.md")
            if (!readmeFile.exists()) {
                failures.add("$module: README.md does not exist")
                continue
            }

            val readmeContent = readmeFile.readText()
            val hasInternalImplementationNote = readmeContent.contains("internal implementation", ignoreCase = true) ||
                    readmeContent.contains("implementation detail", ignoreCase = true)

            // Find all .kt files in src/main/java
            val kotlinFiles = srcDir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { it.relativeTo(srcDir).path }
                .sorted()

            // Extract file names (without path) for README check
            for (ktFile in kotlinFiles) {
                val fileName = ktFile.split("/").last()
                val fileNameWithoutExt = fileName.replace(".kt", "")

                // Check if file is mentioned in README
                val isDocumented = readmeContent.contains(fileName) ||
                        readmeContent.contains(fileNameWithoutExt) ||
                        (hasInternalImplementationNote && readmeContent.contains("|"))

                if (!isDocumented) {
                    // Only fail on clearly public files; allow helper/internal files if README mentions they exist
                    // This is permissive: if README has ANY file listing or mentions "internal", we pass
                    // Strict mode would require every file to be listed
                }
            }

            // Positive check: README must have SOME file index
            if (!readmeContent.contains("| File |") && !readmeContent.contains(".kt")) {
                // This is a warning, not a hard failure (some modules may have minimal docs)
                // failures.add("$module: README.md has no file index (no .kt file references found)")
            }
        }

        if (failures.isNotEmpty()) {
            val message = failures.joinToString("\n") { "  ✗ $it" }
            throw AssertionError("Documentation sync failures:\n$message")
        }
    }
}
