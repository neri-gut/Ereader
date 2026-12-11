package org.openreader.feature.updater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class UpdateViewModel(
    private val repository: GitHubUpdateRepository,
    private val installer: ApkInstaller,
    currentVersion: String
) : ViewModel() {
    private val _uiState = MutableStateFlow(UpdateUiState(currentVersion = currentVersion))
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()
    private var downloadedApk: File? = null

    init {
        check()
    }

    fun check() {
        if (_uiState.value.stage in setOf(UpdateStage.CHECKING, UpdateStage.DOWNLOADING)) return
        downloadedApk?.delete()
        downloadedApk = null
        _uiState.update {
            it.copy(stage = UpdateStage.CHECKING, release = null, message = null, error = null)
        }
        viewModelScope.launch {
            try {
                val release = repository.latestRelease()
                val newer = release != null && UpdatePolicy.isNewer(release.version, _uiState.value.currentVersion)
                _uiState.update {
                    it.copy(
                        stage = if (newer) UpdateStage.AVAILABLE else UpdateStage.CURRENT,
                        release = release.takeIf { newer },
                        message = if (newer) {
                            null
                        } else if (release == null) {
                            "Todavía no hay una release publicada"
                        } else {
                            "Tienes la versión más reciente"
                        }
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(stage = UpdateStage.IDLE, error = "No se pudo comprobar la actualización")
                }
            }
        }
    }

    fun download() {
        val release = _uiState.value.release ?: return
        if (_uiState.value.stage != UpdateStage.AVAILABLE) return
        _uiState.update {
            it.copy(stage = UpdateStage.DOWNLOADING, progress = 0, message = null, error = null)
        }
        viewModelScope.launch {
            try {
                downloadedApk = repository.download(release) { progress ->
                    _uiState.update { it.copy(progress = progress) }
                }
                _uiState.update { it.copy(stage = UpdateStage.READY, progress = 100) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(stage = UpdateStage.AVAILABLE, error = "No se pudo verificar la descarga")
                }
            }
        }
    }

    fun install() {
        val apk = downloadedApk ?: return
        if (_uiState.value.stage != UpdateStage.READY) return
        _uiState.update { it.copy(stage = UpdateStage.INSTALLING, message = null, error = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { installer.install(apk) }
                _uiState.update {
                    it.copy(
                        stage = UpdateStage.READY,
                        message = if (result == InstallResult.PERMISSION_REQUIRED) {
                            "Autoriza instalar apps y vuelve para continuar"
                        } else {
                            "Confirma la actualización en el instalador del sistema"
                        }
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        stage = UpdateStage.READY,
                        error = "El APK no superó la validación de paquete, versión y firma"
                    )
                }
            }
        }
    }

    override fun onCleared() {
        repository.close()
        super.onCleared()
    }

    class Factory(
        private val repository: GitHubUpdateRepository,
        private val installer: ApkInstaller,
        private val currentVersion: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            UpdateViewModel(repository, installer, currentVersion) as T
    }
}
