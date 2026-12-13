package com.jiugjk.iq33.konsisttest

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.jupiter.api.Test

// Check architecture coding rules.
class ModuleKonsistTest {
    @Test
    fun `every file in module reside in module specific package`() {
        Konsist
            .scopeFromProject()
            .files
            .assertTrue {
                val modulePackageName =
                    it.moduleName
                        .lowercase()
                        .replace("\\", ".")
                        .replace("/", ".")
                        .replace("-", "")

                val fullyQualifiedPackageName = "com.jiugjk.iq33.$modulePackageName"

                val actual = it.packagee?.name
                actual == fullyQualifiedPackageName || actual?.startsWith("$fullyQualifiedPackageName.") == true
            }
    }
}
