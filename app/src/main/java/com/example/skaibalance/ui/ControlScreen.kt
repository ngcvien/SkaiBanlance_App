package com.example.skaibalance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skaibalance.viewmodel.RobotViewModel
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import com.example.skaibalance.ble.ScannedDevice
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlScreen(viewModel: RobotViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val scannedDevices by viewModel.scannedDevices.collectAsState() // Lấy danh sách thiết bị

    if (uiState.isScanning) {
        DeviceListDialog(
            devices = scannedDevices,
            onDeviceSelect = { selectedDevice -> viewModel.connectToDevice(selectedDevice) },
            onDismiss = { viewModel.stopScanning() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SkaiBalance Controller", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- CARD 1: TRẠNG THÁI & KẾT NỐI ---
            StatusCard(
                isConnected = uiState.isConnected,
                rollAngle = uiState.currentRoll,
                message = uiState.connectionMessage,
                onConnectClick = {
                    if (uiState.isConnected) {
                        viewModel.disconnect()
                    } else {
                        viewModel.startScanning()
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            RollChartCard(
                samples = uiState.rollHistory,
                currentRoll = uiState.currentRoll
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- CARD 2: ĐIỀU HƯỚNG (D-PAD) ---
            NavigationCard(
                onCommand = { cmd -> viewModel.sendDirectionCommand(cmd) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- CARD 3: PID TUNING ---
            PidCard(
                kp = uiState.kp, ki = uiState.ki, kd = uiState.kd,
                onPidChange = { p, i, d -> viewModel.updatePID(p, i, d) }
            )
        }
    }
}

@Composable
fun RollChartCard(samples: List<Float>, currentRoll: String) {
    val lineColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.outlineVariant
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val maxAngle = (samples.maxOfOrNull { abs(it) } ?: 0f)
        .coerceAtLeast(10f) * 1.1f

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Đồ thị góc nghiêng", fontWeight = FontWeight.SemiBold)
                Text(
                    text = "$currentRoll°",
                    color = lineColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    val zeroY = size.height / 2f

                    drawLine(
                        color = axisColor,
                        start = androidx.compose.ui.geometry.Offset(0f, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width, 0f)
                    )
                    drawLine(
                        color = zeroLineColor,
                        start = androidx.compose.ui.geometry.Offset(0f, zeroY),
                        end = androidx.compose.ui.geometry.Offset(size.width, zeroY),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = axisColor,
                        start = androidx.compose.ui.geometry.Offset(0f, size.height),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height)
                    )

                    if (samples.size > 1) {
                        val path = Path()
                        samples.forEachIndexed { index, angle ->
                            val x = index.toFloat() / (samples.size - 1) * size.width
                            val y = zeroY - (angle / maxAngle) * zeroY
                            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 4f,
                                cap = StrokeCap.Round
                            )
                        )
                    } else if (samples.size == 1) {
                        val y = zeroY - (samples.first() / maxAngle) * zeroY
                        drawCircle(
                            color = lineColor,
                            radius = 6f,
                            center = androidx.compose.ui.geometry.Offset(size.width, y)
                        )
                    }
                }

                if (samples.isEmpty()) {
                    Text(
                        text = "Đang chờ dữ liệu ROLL...",
                        color = Color.Gray,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Text(
                    text = "+${String.format("%.1f", maxAngle)}°",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Text(
                    text = "0°",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                Text(
                    text = "-${String.format("%.1f", maxAngle)}°",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }

            Text(
                text = "120 mẫu gần nhất →",
                fontSize = 11.sp,
                color = Color.Gray,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}


@Composable
fun StatusCard(isConnected: Boolean, rollAngle: String, message: String, onConnectClick: () -> Unit) { // Thêm tham số message
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Góc nghiêng (Roll)", color = Color.Gray, fontSize = 14.sp)
                    Text(text = "$rollAngle°", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) Color(0xFF4CAF50) else Color(0xFFF44336))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onConnectClick) {
                        Text(if (isConnected) "Ngắt kết nối" else "Kết nối")
                    }
                }
            }

            // Hiển thị thông báo trạng thái hoặc lỗi ở dưới cùng của Card
            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = if (isConnected) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun NavigationCard(onCommand: (String) -> Unit) {
    ElevatedCard(
        modifier = Modifier.wrapContentSize(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Điều hướng", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))

            // Bố cục hình chữ thập (D-Pad)
            FilledIconButton(onClick = { onCommand("F") }, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Tiến", modifier = Modifier.size(32.dp))
            }
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FilledIconButton(onClick = { onCommand("L") }, modifier = Modifier.size(64.dp)) {
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Trái", modifier = Modifier.size(32.dp))
                }
                FilledIconButton(
                    onClick = { onCommand("S") },
                    modifier = Modifier.size(64.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "Dừng", modifier = Modifier.size(32.dp))
                }
                FilledIconButton(onClick = { onCommand("R") }, modifier = Modifier.size(64.dp)) {
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Phải", modifier = Modifier.size(32.dp))
                }
            }
            FilledIconButton(onClick = { onCommand("B") }, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Lùi", modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
fun PidCard(kp: Float, ki: Float, kd: Float, onPidChange: (Float, Float, Float) -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Tuning PID", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))

            PidSliderItem("Kp", kp, 3500f..6000f) { newKp -> onPidChange(newKp, ki, kd) }
            PidSliderItem("Ki", ki, 0f..5f) { newKi -> onPidChange(kp, newKi, kd) }
            PidSliderItem("Kd", kd, 0f..20f) { newKd -> onPidChange(kp, ki, newKd) }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            PidKeyboardInput(
                kp = kp,
                ki = ki,
                kd = kd,
                onSend = onPidChange
            )
        }
    }
}

@Composable
private fun PidKeyboardInput(
    kp: Float,
    ki: Float,
    kd: Float,
    onSend: (Float, Float, Float) -> Unit
) {
    var kpText by rememberSaveable(kp) { mutableStateOf(formatPidValue(kp)) }
    var kiText by rememberSaveable(ki) { mutableStateOf(formatPidValue(ki)) }
    var kdText by rememberSaveable(kd) { mutableStateOf(formatPidValue(kd)) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    Text(
        text = "Nhập PID bằng bàn phím",
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PidNumberField(
            label = "Kp",
            value = kpText,
            onValueChange = {
                kpText = it
                errorMessage = null
            },
            modifier = Modifier.weight(1f)
        )
        PidNumberField(
            label = "Ki",
            value = kiText,
            onValueChange = {
                kiText = it
                errorMessage = null
            },
            modifier = Modifier.weight(1f)
        )
        PidNumberField(
            label = "Kd",
            value = kdText,
            onValueChange = {
                kdText = it
                errorMessage = null
            },
            modifier = Modifier.weight(1f)
        )
    }

    errorMessage?.let {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.error,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }

    Button(
        onClick = {
            val newKp = parsePidValue(kpText)
            val newKi = parsePidValue(kiText)
            val newKd = parsePidValue(kdText)

            if (newKp == null || newKi == null || newKd == null) {
                errorMessage = "Vui lòng nhập đủ 3 giá trị số hợp lệ."
            } else {
                focusManager.clearFocus()
                errorMessage = null
                onSend(newKp, newKi, newKd)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    ) {
        Icon(Icons.Filled.Send, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Gửi PID")
    }
}

@Composable
private fun PidNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

private fun parsePidValue(value: String): Float? {
    return value.trim()
        .replace(',', '.')
        .toFloatOrNull()
        ?.takeIf { it.isFinite() }
}

private fun formatPidValue(value: Float): String {
    return if (value % 1f == 0f) value.toInt().toString() else value.toString()
}

@Composable
fun PidSliderItem(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, modifier = Modifier.width(32.dp), fontWeight = FontWeight.Bold)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        Text(text = String.format("%.2f", value), modifier = Modifier.width(48.dp))
    }
}

@Composable
fun DeviceListDialog(
    devices: List<ScannedDevice>,
    onDeviceSelect: (ScannedDevice) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn Robot SkaiBalance") },
        text = {
            if (devices.isEmpty()) {
                Text("Đang tìm kiếm thiết bị xung quanh...", color = Color.Gray)
            } else {
                // Hiển thị danh sách thiết bị bằng LazyColumn (có thể cuộn được)
                LazyColumn(modifier = Modifier.fillMaxHeight(0.5f)) {
                    items(devices) { device ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onDeviceSelect(device) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(text = device.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(text = device.address, fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
