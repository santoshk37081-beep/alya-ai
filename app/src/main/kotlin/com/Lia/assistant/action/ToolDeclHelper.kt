package com.Lia.assistant.action

import org.json.JSONArray
import org.json.JSONObject

object ToolDeclHelper {
    fun functionDecl(
        name: String,
        description: String,
        params: Map<String, String>,
        required: List<String> = emptyList()
    ): JSONObject {
        val props = JSONObject()
        for ((k, desc) in params) {
            props.put(k, JSONObject().put("type", "STRING").put("description", desc))
        }
        val reqArr = JSONArray()
        required.forEach { reqArr.put(it) }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", JSONObject().apply {
                put("type", "OBJECT")
                put("properties", props)
                if (reqArr.length() > 0) put("required", reqArr)
            })
        }
    }
}
