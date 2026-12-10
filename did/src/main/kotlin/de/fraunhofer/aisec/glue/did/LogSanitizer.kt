/*
 * Copyright 2026 Fraunhofer AISEC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.fraunhofer.aisec.glue.did

/**
 * Renders a value that an outsider controls (token claims, DID documents, remote responses, URLs) safe for a
 * single log line: control and line separator characters are escaped and the result is cut to [maxLength].
 */
fun Any?.forLog(maxLength: Int = 100): String {
    val text = toString()
    val escaped =
        buildString {
            for (c in text.take(maxLength)) {
                if (Character.isISOControl(c) || c == '\u2028' || c == '\u2029') {
                    append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else {
                    append(c)
                }
            }
        }
    return if (text.length > maxLength) "$escaped...(${text.length - maxLength} more)" else escaped
}
