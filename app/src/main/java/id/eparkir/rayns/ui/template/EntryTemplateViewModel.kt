package id.eparkir.rayns.ui.template

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.eparkir.rayns.data.template.EntryTemplate
import id.eparkir.rayns.data.template.EntryTemplateKeys
import id.eparkir.rayns.data.template.EntryTemplateRepository
import id.eparkir.rayns.data.template.TemplateVersionConflictException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface EntryTemplateEvent {
    data object Saved : EntryTemplateEvent
    data class Conflict(val current: EntryTemplate?) : EntryTemplateEvent
    data class Error(val message: String) : EntryTemplateEvent
}

data class EntryTemplateUiState(
    val loading: Boolean = false,
    val items: List<EntryTemplate> = emptyList(),
    val activeId: String? = null,
    val version: Int = 0
)

class EntryTemplateViewModel(
    private val repo: EntryTemplateRepository,
    private val scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL
) : ViewModel() {

    private val _state = MutableStateFlow(EntryTemplateUiState())
    val state: StateFlow<EntryTemplateUiState> = _state

    private val _events = MutableStateFlow<EntryTemplateEvent?>(null)
    val events: StateFlow<EntryTemplateEvent?> = _events

    fun clearEvent() {
        _events.value = null
    }

    fun load(includeHidden: Boolean = false) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            repo.loadTemplates(scopeKey, includeHidden)
                .onSuccess { res ->
                    _state.value = EntryTemplateUiState(
                        loading = false,
                        items = res.items,
                        activeId = res.activeId,
                        version = res.version
                    )
                }
                .onFailure { err ->
                    _state.value = _state.value.copy(loading = false)
                    _events.value = EntryTemplateEvent.Error(err.message.orEmpty())
                }
        }
    }

    fun activate(id: String) = runMutation { repo.activateTemplate(id, scopeKey) }

    fun reset(id: String) = runMutation { repo.resetSystemTemplate(id, scopeKey) }

    fun delete(id: String) = runMutation { repo.deleteOrHide(id, scopeKey) }

    fun save(item: EntryTemplate, isCreate: Boolean) = runMutation {
        if (isCreate) repo.createCustom(item) else repo.updateTemplate(item, item.version)
    }

    private fun runMutation(block: suspend () -> Result<EntryTemplate?>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            block()
                .onSuccess {
                    _events.value = EntryTemplateEvent.Saved
                    load()
                }
                .onFailure { err ->
                    _state.value = _state.value.copy(loading = false)
                    val cause = (err as? TemplateVersionConflictException)
                        ?: (err.cause as? TemplateVersionConflictException)
                    if (cause != null) {
                        _events.value = EntryTemplateEvent.Conflict(cause.current)
                    } else {
                        _events.value = EntryTemplateEvent.Error(err.message.orEmpty())
                    }
                }
        }
    }
}
