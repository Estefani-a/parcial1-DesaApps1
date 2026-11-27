package ar.edu.anden

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PanelState(
    val rows: List<Robot> = emptyList(),
    val selectedId: String? = null,
    val lowOnly: Boolean = false,
    val reviewedIds: Set<String> = emptySet(),
    val busy: Boolean = false,
    val status: String = ""
) {
    val detail: Robot? get() = rows.find { it.id == selectedId }
    val visibleRows: List<Robot> get() = if (lowOnly) rows.filter { it.battery < 30 } else rows
}

class PanelModel(app: Application) : AndroidViewModel(app) {
    private val repo = FleetRepository(app)
    private val current = MutableStateFlow(PanelState())
    val state = current.asStateFlow()

    init { load(false) }

    fun inspect(robot: Robot) = current.update { it.copy(selectedId = robot.id) }

    fun filterLow(enabled: Boolean) = current.update { it.copy(lowOnly = enabled) }

    fun markReviewed(id: String) {
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    repo.markReviewed(id)
                    repo.reviewed()
                }
                current.update { it.copy(reviewedIds = it.reviewedIds + saved) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                current.update { it.copy(status = "No se pudo guardar la revisión.") }
            }
        }
    }

    fun load(remote: Boolean) {
        if (current.value.busy) return
        current.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val (rows, reviewed) = withContext(Dispatchers.IO) {
                    val rows = if (remote) repo.refresh() else repo.local()
                    rows to repo.reviewed()
                }
                current.update { state ->
                    state.copy(
                        rows = rows,
                        reviewedIds = state.reviewedIds + reviewed,
                        selectedId = state.selectedId?.takeIf { id -> rows.any { it.id == id } },
                        status = if (remote) "Actualización recibida" else "Copia local"
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (invalid: InvalidRoundException) {
                current.update { it.copy(status = "Ronda rechazada: ${invalid.message}. Se conserva la última copia válida.") }
            } catch (error: Exception) {
                current.update { it.copy(status = "Lectura fallida. Podés reintentar.") }
            } finally {
                current.update { it.copy(busy = false) }
            }
        }
    }
    override fun onCleared() { repo.close() }
}
