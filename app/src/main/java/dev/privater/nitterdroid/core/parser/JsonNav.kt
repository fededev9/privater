package dev.privater.nitterdroid.core.parser

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.o(vararg keys: String): JSONObject? {
    var cur: JSONObject = this
    for (k in keys) {
        cur = cur.optJSONObject(k) ?: return null
    }
    return cur
}

/** Naviga oggetti annidati e restituisce un array alla foglia (es. `…, "instructions"`). */
internal fun JSONObject.jsonArrayAt(vararg keys: String): JSONArray? {
    if (keys.isEmpty()) return null
    var cur: JSONObject = this
    for (i in 0 until keys.lastIndex) {
        cur = cur.optJSONObject(keys[i]) ?: return null
    }
    return cur.optJSONArray(keys.last())
}
