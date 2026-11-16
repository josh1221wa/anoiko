// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import java.io.File

actual fun readSpecFile(relativePath: String): String {
    val specDir = System.getProperty("anoiko.specDir")
        ?: error("anoiko.specDir isn't set; run the tests through Gradle")
    return File(specDir, relativePath).readText(Charsets.UTF_8)
}
