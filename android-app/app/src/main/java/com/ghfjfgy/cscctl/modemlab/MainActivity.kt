package com.ghfjfgy.cscctl.modemlab

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.Build
import android.telephony.TelephonyManager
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
import java.io.File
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

private data class SystemReport(val device: String, val telephony: String, val paths: String)

@Composable
private fun ModemLabScreen(context: Context) {
    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as UsbManager }
    var devices by remember { mutableStateOf(readUsbDevices(usbManager)) }
    var shizukuStatus by remember { mutableStateOf(readShizukuStatus()) }
    var report by remember { mutableStateOf(readSystemReport(context)) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB9C7FF), secondary = Color(0xFF9ADBCB),
        background = Color(0xFF101318), surface = Color(0xFF1A1D23)
    )) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF101318)) {
            LazyColumn(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("MODEM LINK LAB", color = Color(0xFFB9C7FF), fontSize = 13.sp)
                    Text("Connection diagnostics", color = Color.White, fontSize = 27.sp)
                    Text("Read-only prototype • No Root • No AT", color = Color.LightGray, fontSize = 14.sp)
                }
                item {
                    InfoCard("Shizuku / Wireless ADB", shizukuStatus)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { shizukuStatus = readShizukuStatus() }) { Text("Refresh status") }
                        OutlinedButton(onClick = { devices = readUsbDevices(usbManager) }) { Text("Scan USB") }
                        OutlinedButton(onClick = { report = readSystemReport(context) }) { Text("Scan system") }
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
                        Text("This does not prove the internal modem is absent; vendor interfaces may be hidden from ordinary apps.", color = Color.Gray, fontSize = 13.sp)
                    }
                } else {
                    items(devices) { d ->
                        InfoCard(d.name, "VID: %04X   PID: %04X\nClass: %d   Interfaces: %d\nApp USB permission: %s".format(
                            d.vendor, d.product, d.deviceClass, d.interfaces,
                            if (d.permission) "granted" else "not granted"
                        ))
                    }
                }
                item { InfoCard("Android device", report.device) }
                item { InfoCard("Telephony service", report.telephony) }
                item { InfoCard("Visible modem-related nodes", report.paths) }
                item { InfoCard("Interpretation", "This scan checks only information readable by this app. Hidden or permission-restricted vendor/RIL interfaces will not appear. No serial port is opened; no AT commands are sent; no CSC or radio settings are changed.") }
            }
        }
    }
}

private fun readSystemReport(context: Context): SystemReport {
    val device = "Manufacturer: ${Build.MANUFACTURER}\nModel: ${Build.MODEL}\nDevice: ${Build.DEVICE}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nBuild fingerprint: ${Build.FINGERPRINT}"
    val telephony = try {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val type = when (tm.phoneType) {
            TelephonyManager.PHONE_TYPE_GSM -> "GSM"
            TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
            TelephonyManager.PHONE_TYPE_SIP -> "SIP"
            TelephonyManager.PHONE_TYPE_NONE -> "NONE (service reports no phone)"
            else -> "UNKNOWN"
        }
        "TelephonyManager reachable\nPhone type: $type\nThis is service-level metadata, not direct modem access."
    } catch (e: Throwable) {
        "Telephony service query failed: ${e.javaClass.simpleName}"
    }
    val candidates = listOf("/dev/tty", "/dev/ttyUSB", "/dev/ttyACM", "/dev/diag", "/dev/ rmnet", "/dev/wwan")
    val visible = try {
        val dev = File("/dev")
        val names = dev.list()?.filter { n ->
            n.startsWith("ttyUSB") || n.startsWith("ttyACM") || n.contains("diag", true) ||
                n.startsWith("rmnet") || n.startsWith("wwan") || n.startsWith("smd")
        }?.sorted().orEmpty()
        if (names.isEmpty()) "No matching node names visible under /dev to this app.\nCommon candidate families checked: ttyUSB*, ttyACM*, diag*, rmnet*, wwan*, smd*."
        else "Visible names (presence only; not opened):\n" + names.take(40).joinToString("\n") + "\nTotal shown: ${names.size}"
    } catch (e: Throwable) {
        "Unable to list /dev: ${e.javaClass.simpleName}"
    }
    return SystemReport(device, telephony, visible)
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
