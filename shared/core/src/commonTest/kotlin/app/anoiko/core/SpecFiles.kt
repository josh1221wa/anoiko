// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

/** Reads a file from the repo's spec/ folder, e.g. "test-vectors/streak.json". */
expect fun readSpecFile(relativePath: String): String
