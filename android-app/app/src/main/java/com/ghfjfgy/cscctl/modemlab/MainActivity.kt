package com.ghfjfgy.cscctl.modemlab

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ModemLabScreen(this) }
    }
}

private data class UsbRow(
    val name: String, val vendor: Int, val product: Int,
    val deviceClass: Int, val interfaces: Int, val permission: Boolean
)

@Composable
private fun ModemLabScreen(context: Context) {
    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as UsbManager }
    var devices by remember { mutableStateOf(readUsbDevices(usbManager)) }
    var shizukuStatus by remember { mutableStateOf(readShizukuStatus()) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB9C7FF), secondary = Color(0xFF9ADBCB),
        background = Color(0xFF101318), surface = Color(0xFF1A1D23)
    )) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF101318)) {
            LazyColumn(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("MODEM LINK LAB", color = Color(0xFFB9C7FF), fontSize = 13.sp)
                    Text("Connection diagnostics", color = Color.White, fontSize = 27.sp)
                    Text("Read-only prototype • No Root", color = Color.LightGray, fontSize = 14.sp)
                }
                item {
                    InfoCard("Shizuku / Wireless ADB", shizukuStatus)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { shizukuStatus = readShizukuStatus() }) { Text("Refresh status") }
                        OutlinedButton(onClick = { devices = readUsbDevices(usbManager) }) { Text("Scan USB") }
                    }
                }
                item {
                    InfoCard("USB Host scan", if (devices.isEmpty())
                        "No external USB devices currently enumerated. Internal modem interfaces may not be exposed to Android USB Host API."
                    else "Found ${devices.size} USB device(s). This scan only enumerates devices Android exposes to this app.")
                }
                if (devices.isEmpty()) {
                    item {
                        Text("No USB peripherals listed", color = Color.Gray)
                        Text("This is not proof that the phone's internal modem is absent; it may be routed through a vendor interface inaccessible to normal apps.", color = Color.Gray, fontSize = 13.sp)
                    }
                } else {
                    items(devices) { d ->
                        InfoCard(d.name, "VID: %04X   PID: %04X\nClass: %d   Interfaces: %d\nApp USB permission: %s".format(
                            d.vendor, d.product, d.deviceClass, d.interfaces,
                            if (d.permission) "granted" else "not granted"
                        ))
                    }
                }
                item { InfoCard("Next milestone", "Identify whether a modem serial endpoint is exposed on this firmware. This prototype does not transmit AT commands or modify CSC.") }
            }
        }
    }
}

private fun readUsbDevices(manager: UsbManager): List<UsbRow> =
    manager.deviceList.values.map { device: UsbDevice ->
        UsbRow(device.productName ?: device.deviceName, device.vendorId, device.productId,
            device.deviceClass, device.interfaceCount, manager.hasPermission(device))
    }

private fun readShizukuStatus(): String = try {
    when {
        !Shizuku.pingBinder() -> "Shizuku service not running. Start Shizuku using Wireless Debugging, then refresh."
        Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED ->
            "Service available • API permission granted • UID ${Shizuku.getUid()}"
        else -> "Service available • API permission not granted • UID ${Shizuku.getUid()}"
    }
} catch (e: Throwable) {
    "Shizuku API unavailable: ${e.javaClass.simpleName}"
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D23))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Color.White, fontSize = 17.sp)
            Text(body, color = Color(0xFFCDD1DA), fontSize = 13.sp)
        }
    }
}
