package com.example.tools.json

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import org.xml.sax.InputSource
import org.xml.sax.SAXParseException
import java.io.StringReader
import java.io.StringWriter
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

enum class ViewerFormat(val label: String) {
    JSON("JSON"),
    HTML("HTML"),
    XML("XML")
}

data class ViewerValidationResult(
    val isValid: Boolean,
    val formattedText: String,
    val statusMessage: String
)

object StructuredViewerEngine {

    fun formatJson(input: String, indentSpaces: Int = 2): ViewerValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ViewerValidationResult(false, "", "Enter JSON content to format or validate.")
        }
        return try {
            val parsed = JSONTokener(trimmed).nextValue()
            val formatted = when (parsed) {
                is JSONObject -> parsed.toString(indentSpaces)
                is JSONArray -> parsed.toString(indentSpaces)
                else -> return ViewerValidationResult(
                    false,
                    input,
                    "Top-level JSON value must be an object {...} or array [...]."
                )
            }
            ViewerValidationResult(true, formatted, "Valid JSON")
        } catch (e: JSONException) {
            ViewerValidationResult(false, input, "JSON syntax error: ${e.message ?: "Invalid JSON"}")
        }
    }

    fun minifyJson(input: String): ViewerValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ViewerValidationResult(false, "", "Enter JSON content to minify.")
        }
        return try {
            val parsed = JSONTokener(trimmed).nextValue()
            val minified = when (parsed) {
                is JSONObject -> parsed.toString()
                is JSONArray -> parsed.toString()
                else -> return ViewerValidationResult(
                    false,
                    input,
                    "Top-level JSON value must be an object {...} or array [...]."
                )
            }
            ViewerValidationResult(true, minified, "Valid JSON (Minified)")
        } catch (e: JSONException) {
            ViewerValidationResult(false, input, "JSON syntax error: ${e.message ?: "Invalid JSON"}")
        }
    }

    fun formatAndValidateXml(input: String): ViewerValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ViewerValidationResult(false, "", "Enter XML content to validate or format.")
        }
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                isExpandEntityReferences = false
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(trimmed)))
            doc.documentElement.normalize()

            val tf = TransformerFactory.newInstance().apply {
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            }
            val transformer = tf.newTransformer().apply {
                setOutputProperty(OutputKeys.INDENT, "yes")
                setOutputProperty(OutputKeys.ENCODING, "UTF-8")
                setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2")
            }
            val writer = StringWriter()
            transformer.transform(DOMSource(doc), StreamResult(writer))
            ViewerValidationResult(true, writer.toString().trim(), "Well-formed XML")
        } catch (e: SAXParseException) {
            ViewerValidationResult(
                false,
                input,
                "XML parse error at line ${e.lineNumber}, column ${e.columnNumber}: ${e.message}"
            )
        } catch (e: Exception) {
            ViewerValidationResult(false, input, "XML error: ${e.message ?: "Malformed XML"}")
        }
    }

    fun formatHtml(input: String): ViewerValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ViewerValidationResult(false, "", "Enter HTML content to format or preview.")
        }
        val voidTags = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr", "!doctype"
        )
        val tokenRegex = Regex("(<[^>]+>|[^<]+)")
        val tokens = tokenRegex.findAll(trimmed).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        val sb = StringBuilder()
        var indent = 0
        for (token in tokens) {
            if (token.startsWith("</")) {
                indent = (indent - 1).coerceAtLeast(0)
                sb.append("  ".repeat(indent)).append(token).append("\n")
            } else if (token.startsWith("<")) {
                val tagName = token.removePrefix("<")
                    .takeWhile { !it.isWhitespace() && it != '>' && it != '/' }
                    .lowercase()
                sb.append("  ".repeat(indent)).append(token).append("\n")
                val selfClosing = token.endsWith("/>") || token.startsWith("<!--") || tagName in voidTags
                if (!selfClosing) {
                    indent++
                }
            } else {
                sb.append("  ".repeat(indent)).append(token).append("\n")
            }
        }
        return ViewerValidationResult(true, sb.toString().trimEnd(), "HTML formatted (${tokens.size} tokens)")
    }
}
