package com.xiaomi.vela.hapticmusic.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.icons.Icons
import androidx.compose.material3.icons.filled.Bluetooth
import androidx.compose.material3.icons.filled.BluetoothConnected
import androidx.compose.material3.icons.filled.BluetoothDisabled
import androidx.compose.material3.icons.filled.MusicNote
import androidx.compose.material3.icons.filled.PlayArrow
import androidx.compose.material3.icons.filled.Refresh
import androidx.compose.material3.icons.filled.Settings
import androidx.compose.material3.icons.filled.Sync
import androidx.compose.material3.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.xiaomi.vela.hapticmusic.R
import com.xiaomi.vela.hapticmusic.model.SyncManager
import com.xiaomi.vela.hapticmusic.model.Track
import com.xiaomi.vela.hapticmusic.service.BluetoothConnectionManager
import com.xiaomi.vela.hapticmusic.service.SyncForegroundService
import com.xiaomi.vela.hapticmusic.service.SyncManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : AppCompatActivity() {

    private val bluetoothManager by lazy { BluetoothConnectionManager(this) }
    private val syncManager by lazy { SyncManager(this, bluetoothManager) }

    // 权限请求
    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            initializeBluetooth()
        } else {
            Toast.makeText(this, "需要蓝牙权限才能连接手表", Toast.LENGTH_LONG).show()
        }
    }

    // 状态
    private var discoveredDevices = mutableStateOf<List<WatchDevice>>(emptyList())
    private var selectedDevice = mutableStateOf<WatchDevice?>(null)
    private var isScanning = mutableStateOf(false)
    private var syncState = mutableStateOf<SyncManager.SyncState>(SyncManager.SyncState.Idle)
    private var syncProgress = mutableStateOf(0)
    private var snackbarHostState = SnackbarHostState()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(
                        topBar = { MainTopAppBar() },
                        snackbarHost = { SnackbarHost(snackbarHostState) }
                    ) { padding ->
                        MainContent(
                            modifier = Modifier.padding(padding),
                            discoveredDevices = discoveredDevices,
                            selectedDevice = selectedDevice,
                            isScanning = isScanning,
                            syncState = syncState,
                            syncProgress = syncProgress,
                            onScanClick = { toggleScan() },
                            onConnectClick = { connectToDevice(it) },
                            onSyncClick = { startSync() },
                            onDeviceClick = { selectedDevice.value = it },
                            snackbarHostState = snackbarHostState
                        )
                    }
                }
            }
        }

        checkPermissionsAndInit()
    }

    private fun checkPermissionsAndInit() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

        val allGranted = permissions.all {
            checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            initializeBluetooth()
        } else {
            requestPermissions.launch(permissions)
        }
    }

    private fun initializeBluetooth() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            startActivityForResult(enableIntent, 1)
        } else {
            startScan()
        }
    }

    private fun startScan() {
        if (isScanning.value) return
        isScanning.value = true
        discoveredDevices.value = emptyList()

        bluetoothManager.startScan { device ->
            discoveredDevices.value = discoveredDevices.value + device
        }

        // 30秒后自动停止扫描
        lifecycleScope.launch {
            kotlinx.coroutines.delay(30000)
            stopScan()
        }
    }

    private fun stopScan() {
        isScanning.value = false
        bluetoothManager.stopScan()
    }

    private fun toggleScan() {
        if (isScanning.value) {
            stopScan()
        } else {
            startScan()
        }
    }

    private fun connectToDevice(device: WatchDevice) {
        selectedDevice.value = device
        val success = bluetoothManager.connect(device.toBluetoothDevice())
        if (!success) {
            showSnackbar("连接失败，请重试")
        }
    }

    private fun startSync() {
        if (!bluetoothManager.isConnected()) {
            showSnackbar("请先连接手表")
            return
        }

        // 启动前台服务进行同步
        val intent = Intent(this, SyncForegroundService::class.java).apply {
            action = SyncForegroundService.ACTION_START_SYNC
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun showSnackbar(message: String) {
        snackbarHostState.showSnackbar(message)
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothManager.shutdown()
        syncManager.shutdown()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_music_picker -> {
                startActivity(Intent(this, MusicPickerActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}

// 设备模型扩展
import com.xiaomi.vela.hapticmusic.model.WatchDevice

private fun WatchDevice.toBluetoothDevice(): android.bluetooth.BluetoothDevice {
    val adapter = BluetoothAdapter.getDefaultAdapter()
    return adapter?.getRemoteDevice(nodeId)!!
}

@Composable
fun MainTopAppBar() {
    TopAppBar(
        title = { Text("触觉音乐同步", fontWeight = FontWeight.Bold) },
        actions = {
            IconButton(onClick = { /* 设置 */ }) {
                Icon(Icons.Default.Settings, contentDescription = "设置")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    )
}

@Composable
fun MainContent(
    modifier: Modifier,
    discoveredDevices: androidx.compose.runtime.MutableState<List<WatchDevice>>,
    selectedDevice: androidx.compose.runtime.MutableState<WatchDevice?>,
    isScanning: androidx.compose.runtime.MutableState<Boolean>,
    syncState: androidx.compose.runtime.MutableState<SyncManager.SyncState>,
    syncProgress: androidx.compose.runtime.MutableState<Int>,
    onScanClick: () -> Unit,
    onConnectClick: (WatchDevice) -> Unit,
    onSyncClick: () -> Unit,
    onDeviceClick: (WatchDevice) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // 连接状态卡片
        ConnectionStatusCard(
            isConnected = bluetoothManager.isConnected(),
            isConnecting = bluetoothManager.isConnecting(),
            connectedDeviceName = selectedDevice.value?.displayName
        )

        // 扫描/连接区域
        if (!bluetoothManager.isConnected()) {
            ScanSection(
                isScanning = isScanning,
                devices = discoveredDevices.value,
                selectedDevice = selectedDevice.value,
                onScanClick = onScanClick,
                onDeviceClick = onDeviceClick
            )
        }

        // 同步控制区域
        SyncControlSection(
            isConnected = bluetoothManager.isConnected(),
            syncState = syncState.value,
            syncProgress = syncProgress.value,
            onSyncClick = onSyncClick
        )

        // 已同步曲目预览
        if (bluetoothManager.isConnected()) {
            SyncedTracksPreview()
        }
    }
}

@Composable
fun ConnectionStatusCard(
    isConnected: Boolean,
    isConnecting: Boolean,
    connectedDeviceName: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surfaceContainerHighest
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isConnected) Icons.Default.BluetoothConnected
                        else if (isConnecting) Icons.Default.Bluetooth
                        else Icons.Default.BluetoothDisabled,
                        contentDescription = "蓝牙状态",
                        tint = if (isConnected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isConnected) "已连接" else if (isConnecting) "连接中..." else "未连接",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isConnected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                        )
                        connectedDeviceName?.let {
                            Text(
                                text = it,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScanSection(
    isScanning: Boolean,
    devices: List<WatchDevice>,
    selectedDevice: WatchDevice?,
    onScanClick: () -> Unit,
    onDeviceClick: (WatchDevice) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("发现的设备", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Button(onClick = onScanClick) {
                    if (isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Row {
                            Icon(Icons.Default.Refresh, contentDescription = "扫描")
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(8.dp))
                            Text("扫描")
                        }
                    }
                }
            )

            if (devices.isEmpty()) {
                Text(
                    text = if (isScanning) "正在搜索手表设备..." else "未发现设备，点击扫描",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                )
            } else {
                Column {
                    devices.forEach { device ->
                        DeviceListItem(
                            device = device,
                            isSelected = selectedDevice?.nodeId == device.nodeId,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceListItem(
    device: WatchDevice,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(device.displayName, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    "电量: ${if (device.batteryLevel >= 0) "${device.batteryLevel}%" else "未知"}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isSelected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "已选中",
                    tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun SyncControlSection(
    isConnected: Boolean,
    syncState: SyncManager.SyncState,
    syncProgress: Int,
    onSyncClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("音乐同步", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))

            when (syncState) {
                is SyncManager.SyncState.Syncing -> {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("正在同步...", fontSize = 14.sp)
                            Text("$syncProgress%", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.material3.LinearProgressIndicator(progress = syncProgress / 100f)
                    }
                }
                is SyncManager.SyncState.Completed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("同步完成", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        Button(onClick = onSyncClick) {
                            Text("再次同步")
                        }
                    }
                }
                is SyncManager.SyncState.Error -> {
                    Text("同步失败: ${syncState.message}", fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.error)
                }
                else -> {
                    Button(
                        onClick = onSyncClick,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = isConnected
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "同步")
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(8.dp))
                            Text("开始同步音乐", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SyncedTracksPreview() {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("已同步曲目", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("5 首", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))

            Column {
                listOf(
                    "Summer Breeze - Chillhop Music",
                    "Neon Dreams - Synthwave Collective",
                    "Rainy Days - Lo-fi Girl",
                    "Electric Pulse - EDM Producer",
                    "Acoustic Morning - Indie Folk"
                ).forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surface,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))
                        Text(track, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}