package id.eparkir.rayns.data.template

import org.json.JSONObject

class EntryTemplateRepository(private val api: EntryTemplateApiClient) {

    suspend fun loadTemplates(
        scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
        includeHidden: Boolean = false
    ) = runCatching { api.listTemplates(scopeKey, includeHidden) }

    suspend fun loadActive(scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL) =
        runCatching { api.getActiveTemplate(scopeKey) }

    suspend fun loadAuditLogs(scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL, limit: Int = 25) =
        runCatching { api.listAuditLogs(scopeKey, limit) }

    suspend fun createCustom(template: EntryTemplate) = runCatching {
        val copy = template.copy(id = "", isSystem = false, isActive = false)
        api.postTemplateAction(copy.toJsonPayload(action = EntryTemplateKeys.ACTION_CREATE))
    }

    suspend fun updateTemplate(template: EntryTemplate, expectedVersion: Int? = template.version) =
        runCatching {
            api.postTemplateAction(
                template.toJsonPayload(
                    action = EntryTemplateKeys.ACTION_UPDATE,
                    expectedVersion = expectedVersion
                )
            )
        }

    private fun actionBody(action: String, id: String, scopeKey: String): String =
        JSONObject().apply {
            put(EntryTemplateKeys.K_ACTION, action)
            put(EntryTemplateKeys.K_SCOPE, scopeKey)
            put(EntryTemplateKeys.K_ID, id)
        }.toString()

    suspend fun activateTemplate(id: String, scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL) =
        runCatching { api.postTemplateAction(actionBody(EntryTemplateKeys.ACTION_ACTIVATE, id, scopeKey)) }

    suspend fun resetSystemTemplate(id: String, scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL) =
        runCatching { api.postTemplateAction(actionBody(EntryTemplateKeys.ACTION_RESET, id, scopeKey)) }

    suspend fun deleteOrHide(id: String, scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL) =
        runCatching { api.postTemplateAction(actionBody(EntryTemplateKeys.ACTION_DELETE, id, scopeKey)) }
}
