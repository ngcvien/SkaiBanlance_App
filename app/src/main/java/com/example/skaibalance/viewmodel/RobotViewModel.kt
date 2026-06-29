package com.example.skaibalance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skaibalance.ble.BleManager
import com.example.skaibalance.ble.ScannedDevice
import com.example.skaibalance.model.RobotState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RobotViewModel : ViewModel() {
    private val bleManager = BleManager()

    private val _uiState = MutableStateFlow(RobotState())
    val uiState: StateFlow<RobotState> = _uiState.asStateFlow()

    // Cung cấp danh sách thiết bị quét được trực tiếp ra giao diện
    val scannedDevices = bleManager.scannedDevices

    init {
        viewModelScope.launch {
            bleManager.telemetryData.collect { data ->
                if (data.startsWith("ROLL:")) {
                    val rollValue = data
                        .substringAfter("ROLL:")
                        .lineSequence()
                        .first()
                        .trim()
                    val rollAngle = rollValue.replace(',', '.').toFloatOrNull()

                    if (rollAngle != null && rollAngle.isFinite()) {
                        _uiState.update {
                            it.copy(
                                currentRoll = rollValue,
                                rollHistory = (it.rollHistory + rollAngle).takeLast(120)
                            )
                        }
                    }
                }
            }
        }
    }

    fun startScanning() {
        _uiState.update { it.copy(isScanning = true, connectionMessage = "Đang tìm thiết bị...") }
        bleManager.startScan()
    }

    fun stopScanning() {
        bleManager.stopScan()
        _uiState.update { it.copy(isScanning = false, connectionMessage = "") }
    }

    fun connectToDevice(device: ScannedDevice) {
        _uiState.update { it.copy(isScanning = false, connectionMessage = "Đang kết nối ${device.name}...") }

        viewModelScope.launch {
            val errorMessage = bleManager.connectToDevice(device)
            if (errorMessage.isEmpty()) {
                _uiState.update { it.copy(isConnected = true, connectionMessage = "Đã kết nối") }
            } else {
                _uiState.update { it.copy(isConnected = false, connectionMessage = errorMessage) }
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            bleManager.disconnect()
            _uiState.update { it.copy(isConnected = false, connectionMessage = "Đã ngắt kết nối") }
        }
    }

    fun sendDirectionCommand(direction: String) {
        viewModelScope.launch { bleManager.sendCommand("CMD:$direction\n") }
    }

    fun updatePID(kp: Float, ki: Float, kd: Float) {
        _uiState.update { it.copy(kp = kp, ki = ki, kd = kd) }
        viewModelScope.launch { bleManager.sendCommand("PID:$kp,$ki,$kd\n") }
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
