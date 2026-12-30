package id.eparkir.rayns.data.template

import org.json.JSONObject

class EntryTemplateRepository(private val api: EntryTemplateApiClient) {

    suspend fun loadTemplates(scopeKey: String = "GLOBAL", includeHidden: Boolean = false) =
        runCatching { api.listTemplates(scopeKey, includeHidden) }

    suspend fun loadActive(scopeKey: String = "GLOBAL") =
        runCatching { api.getActiveTemplate(scopeKey) }

    suspend fun loadAuditLogs(scopeKey: String = "GLOBAL", limit: Int = 25) =
        runCatching { api.listAuditLogs(scopeKey, limit) }

    suspend fun createCustom(template: EntryTemplate) =
        runCatching {
            val copy = template.copy(id = "", isSystem = false, isActive = false)
            api.postTemplateAction(copy.toJsonPayload(action = "CREATE"))
        }

    suspend fun updateTemplate(template: EntryTemplate, expectedVersion: Int? = template.version) =
        runCatching {
            api.postTemplateAction(template.toJsonPayload(action = "UPDATE", expectedVersion = expectedVersion))
        }

    suspend fun activateTemplate(id: String, scopeKey: String = "GLOBAL") =
        runCatching {
            val body = JSONObject().apply {
                put("action", "ACTIVATE")
                put("scope_key", scopeKey)
                put("id", id)
            }.toString()
            api.postTemplateAction(body)
        }

    suspend fun resetSystemTemplate(id: String, scopeKey: String = "GLOBAL") =
        runCatching {
            val body = JSONObject().apply {
                put("action", "RESET")
                put("scope_key", scopeKey)
                put("id", id)
            }.toString()
            api.postTemplateAction(body)
        }

    suspend fun deleteOrHide(id: String, scopeKey: String = "GLOBAL") =
        runCatching {
            val body = JSONObject().apply {
                put("action", "DELETE")
                put("scope_key", scopeKey)
                put("id", id)
            }.toString()
            api.postTemplateAction(body)
        }
}
