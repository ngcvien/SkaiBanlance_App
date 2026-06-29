package com.example.skaibalance.ble

import android.util.Log
import com.juul.kable.Advertisement
import com.juul.kable.Characteristic
import com.juul.kable.Peripheral
import com.juul.kable.Scanner
import com.juul.kable.WriteType
import com.juul.kable.characteristicOf
import com.juul.kable.peripheral
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

// Lớp dữ liệu lưu trữ thông tin thiết bị quét được
data class ScannedDevice(
    val name: String,
    val address: String,
    val advertisement: Advertisement // Lưu gói quảng cáo để Kable dùng kết nối
)

class BleManager {
    private val TAG = "BleManager"

    private val SERVICE_UUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
    private val CHAR_TX_UUID = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
    private val CHAR_RX_UUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"

    private val txCharacteristic: Characteristic = characteristicOf(SERVICE_UUID, CHAR_TX_UUID)
    private val rxCharacteristic: Characteristic = characteristicOf(SERVICE_UUID, CHAR_RX_UUID)

    private var peripheral: Peripheral? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private var scanJob: Job? = null

    private val _telemetryData = MutableStateFlow<String>("")
    val telemetryData: StateFlow<String> = _telemetryData

    // Flow chứa danh sách các thiết bị quét được
    private val _scannedDevices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedDevice>> = _scannedDevices

    /**
     * Bắt đầu quét thiết bị liên tục và cập nhật vào danh sách
     */
    /**
     * Bắt đầu quét thiết bị liên tục và cập nhật vào danh sách
     */
    fun startScan() {
        Log.d(TAG, "Bắt đầu quét thiết bị...")
        _scannedDevices.value = emptyList() // Làm sạch danh sách cũ
        scanJob?.cancel()

        scanJob = scope.launch {
            try {
                val scanner = Scanner()

                scanner.advertisements
                    .catch { e -> Log.e(TAG, "Lỗi luồng quét: ${e.message}") }
                    .collect { adv ->
                        val deviceName = adv.name
                        // Chỉ lấy những thiết bị có tên để giao diện bớt "rác"
                        if (deviceName != null) {
                            _scannedDevices.update { currentList ->
                                if (currentList.none { it.address == adv.address }) {
                                    currentList + ScannedDevice(deviceName, adv.address, adv)
                                } else {
                                    currentList
                                }
                            }
                        }
                    }
            } catch (e: CancellationException) {
                // ĐÂY LÀ ĐIỂM MỚI: Bắt tín hiệu hủy luồng và in ra màu xanh (Log.d)
                // Nó chứng tỏ việc gọi stopScan() đã hoạt động tốt.
                Log.d(TAG, "Đã đóng luồng quét thiết bị an toàn.")
            } catch (e: Exception) {
                // Các lỗi thực sự khác sẽ vẫn bị bắt ở đây
                Log.e(TAG, "Lỗi khởi tạo quét: ${e.message}")
            }
        }
    }

    /**
     * Dừng quét để tiết kiệm pin
     */
    fun stopScan() {
        scanJob?.cancel()
        Log.d(TAG, "Đã dừng quét.")
    }

    /**
     * Kết nối tới một thiết bị cụ thể được truyền vào
     */
    suspend fun connectToDevice(device: ScannedDevice): String {
        stopScan() // Bắt buộc dừng quét trước khi cố gắng kết nối

        try {
            peripheral = scope.peripheral(device.advertisement)
            peripheral?.connect()
            Log.d(TAG, "Kết nối thành công với ${device.name}")
            observeTelemetry()
            return ""
        } catch (e: SecurityException) {
            return "Chưa được cấp quyền Bluetooth!"
        } catch (e: IllegalStateException) {
            return "Bluetooth đang tắt!"
        } catch (e: Exception) {
            return "Lỗi kết nối: ${e.message}"
        }
    }

    suspend fun sendCommand(command: String) {
        peripheral?.let {
            try {
                it.write(txCharacteristic, command.encodeToByteArray(), WriteType.WithoutResponse)
            } catch (e: Exception) {
                Log.e(TAG, "Lỗi gửi lệnh: ${e.message}")
            }
        }
    }

    private fun observeTelemetry() {
        scope.launch {
            peripheral?.observe(rxCharacteristic)
                ?.catch { e -> Log.e(TAG, "Lỗi đọc dữ liệu: ${e.message}") }
                ?.collect { data -> _telemetryData.value = data.decodeToString() }
        }
    }

    suspend fun disconnect() {
        peripheral?.disconnect()
        peripheral = null
    }
}