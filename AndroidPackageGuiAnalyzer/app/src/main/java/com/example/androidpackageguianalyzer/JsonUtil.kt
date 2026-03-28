package com.example.androidpackageguianalyzer

import android.graphics.Rect

object JsonUtil {
    fun escape(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 32) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    fun quote(value: String?): String {
        return if (value == null) {
            "null"
        } else {
            "\"${escape(value)}\""
        }
    }

    fun rectToJson(rect: Rect): String {
        return "{\"left\":${rect.left},\"top\":${rect.top},\"right\":${rect.right},\"bottom\":${rect.bottom}}"
    }
}
