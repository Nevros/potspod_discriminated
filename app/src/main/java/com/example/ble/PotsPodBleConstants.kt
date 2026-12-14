package com.example.ble

import java.util.UUID

/**
 * Exact Bluetooth Low Energy identifiers matching potspod.html and the laurs_pots_pod firmware.
 */
object PotsPodBleConstants {
    const val DEVICE_NAME = "laurs_pots_pod"
    const val SERVICE_UUID_STRING = "4fafc201-1fb5-459e-8fcc-c5c9c331914b"
    const val CHAR_UUID_STRING = "beb5483e-36e1-4688-b7f5-ea07361b26a8"
    const val CCCD_UUID_STRING = "00002902-0000-1000-8000-00805f9b34fb"

    val SERVICE_UUID: UUID = UUID.fromString(SERVICE_UUID_STRING)
    val CHAR_UUID: UUID = UUID.fromString(CHAR_UUID_STRING)
    val CCCD_UUID: UUID = UUID.fromString(CCCD_UUID_STRING)
}
