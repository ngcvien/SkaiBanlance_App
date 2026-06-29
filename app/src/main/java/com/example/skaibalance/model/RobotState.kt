package com.example.skaibalance.model

data class RobotState(
    val isConnected: Boolean = false,
    val currentRoll: String = "0.0",
    val isScanning: Boolean = false,
    val connectionMessage: String = "",
    val rollHistory: List<Float> = emptyList(),
    val kp: Float = 0f,
    val ki: Float = 0f,
    val kd: Float = 0f
)
