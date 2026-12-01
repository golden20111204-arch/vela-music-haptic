package com.xiaomi.vela.hapticmusic.service

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.xiaomi.vela.hapticmusic.model.SyncMessage
import com.xiaomi.vela.hapticmusic.model.WatchDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * 蓝牙连接管理器
 * 负责与小米手表S4的BLE通信
 * 使用 GATT 协议进行数据传输
 */
class BluetoothConnectionManager(private val context: Context) {

    companion object {
        // 自定义 UUID - 必须与手表端一致
        const val SERVICE_UUID = "0000ffe0-0000-1000-8000-00805f9b34fb"
        const val CHARACTERISTIC_WRITE_UUID = "0000ffe1-0000-1000-8000-00805f9b34fb"
        const val CHARACTERISTIC_NOTIFY_UUID = "0000ffe2-0000-1000-8000-00805f9b34fb"
        const val CLIENT_CHARACTERISTIC_CONFIG = "00002902-0000-1000-8000-00805f9b34fb"

        // 扫描过滤：小米手表设备名称前缀
        private const val WATCH_NAME_PREFIXES = arrayOf("Xiaomi Watch", "Redmi Watch", "Mi Watch")
    }

    private val bluetoothAdapter: BluetoothAdapter by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        manager.adapter
    }

    private var bluetoothGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null

    private val messageChannel = Channel<SyncMessage>(Channel.UNLIMITED)
    private val connectionStateListeners = mutableListOf<(Boolean) -> Unit>()
    private val messageListeners = mutableListOf<(SyncMessage) -> Unit>()
    private val deviceListeners = mutableListOf<(WatchDevice) -> Unit>()

    private var currentDevice: BluetoothDevice? = null
    private var isConnected = false
    private var isConnecting = false
    private val scope = CoroutineScope(Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val pendingWriteQueue = ArrayDeque<ByteArray>()
    private var isWriting = false

    // 扫描相关
    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var scanJob: Job? = null

    /**
     * 消息流
     */
    val messages: ReceiveChannel<SyncMessage> = messageChannel

    /**
     * 开始扫描手表设备
     */
    fun startScan(onDeviceFound: (WatchDevice) -> Unit) {
        if (!checkPermissions()) {
            Log.w("BTManager", "Missing Bluetooth permissions")
            return
        }

        scanner = bluetoothAdapter.bluetoothLeScanner
        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                if (isWatchDevice(device)) {
                    val watchDevice = WatchDevice(
                        nodeId = device.address,
                        displayName = device.name ?: "Unknown Watch",
                        isConnected = false
                    )
                    handler.post { onDeviceFound(watchDevice) }
                    deviceListeners.forEach { it(watchDevice) }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e("BTManager", "Scan failed: $errorCode")
            }
        }

        val filters = ArrayList<ScanFilter>()
        // 可以添加服务 UUID 过滤
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .build()

        scanner?.startScan(filters, settings, scanCallback!!)
        Log.d("BTManager", "Started scanning for watches")
    }

    /**
     * 停止扫描
     */
    fun stopScan() {
        scanner?.stopScan(scanCallback!!)
        scanCallback = null
        Log.d("BTManager", "Stopped scanning")
    }

    /**
     * 连接到手表
     */
    fun connect(device: BluetoothDevice): Boolean {
        if (isConnecting || isConnected) return false
        if (!checkPermissions()) return false

        isConnecting = true
        currentDevice = device

        // 停止扫描
        stopScan()

        // 建立 GATT 连接
        bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }

        Log.d("BTManager", "Connecting to ${device.name} (${device.address})")
        return true
    }

    /**
     * 断开连接
     */
    fun disconnect() {
        isConnecting = false
        isConnected = false

        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        writeCharacteristic = null
        notifyCharacteristic = null
        currentDevice = null
        pendingWriteQueue.clear()

        notifyConnectionState(false)
        Log.d("BTManager", "Disconnected")
    }

    /**
     * 发送消息到手表
     */
    fun sendMessage(message: SyncMessage) {
        val json = com.google.gson.Gson().toJson(message)
        val data = json.toByteArray(Charsets.UTF_8)
        writeData(data)
    }

    /**
     * 发送原始数据
     */
    private fun writeData(data: ByteArray) {
        pendingWriteQueue.add(data)
        processWriteQueue()
    }

    private fun processWriteQueue() {
        if (isWriting || pendingWriteQueue.isEmpty() || writeCharacteristic == null) return

        isWriting = true
        val data = pendingWriteQueue.removeFirst()

        writeCharacteristic!!.value = data
        val success = bluetoothGatt?.writeCharacteristic(writeCharacteristic!!) ?: false

        if (!success) {
            Log.e("BTManager", "Write failed, requeueing")
            pendingWriteQueue.addFirst(data)
        }

        isWriting = false
        // 继续处理队列
        handler.postDelayed({ processWriteQueue() }, 50)
    }

    /**
     * GATT 回调
     */
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            handler.post {
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        Log.d("BTManager", "GATT connected, discovering services")
                        isConnecting = false
                        val success = gatt.discoverServices()
                        if (!success) {
                            Log.e("BTManager", "Failed to discover services")
                            disconnect()
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d("BTManager", "GATT disconnected: $status")
                        isConnecting = false
                        isConnected = false
                        notifyConnectionState(false)
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            handler.post {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    setupCharacteristics(gatt)
                } else {
                    Log.e("BTManager", "Service discovery failed: $status")
                    disconnect()
                }
            }
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            handler.post {
                isWriting = false
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    processWriteQueue()
                } else {
                    Log.e("BTManager", "Write failed: $status")
                    // 重试
                    processWriteQueue()
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            handler.post {
                val data = characteristic.value
                if (data != null && data.isNotEmpty()) {
                    handleIncomingData(data)
                }
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d("BTManager", "Notifications enabled")
            }
        }
    }

    private fun setupCharacteristics(gatt: BluetoothGatt) {
        val service = gatt.getService(UUID.fromString(SERVICE_UUID))
        if (service == null) {
            Log.e("BTManager", "Service not found")
            disconnect()
            return
        }

        writeCharacteristic = service.getCharacteristic(UUID.fromString(CHARACTERISTIC_WRITE_UUID))
        notifyCharacteristic = service.getCharacteristic(UUID.fromString(CHARACTERISTIC_NOTIFY_UUID))

        if (writeCharacteristic == null || notifyCharacteristic == null) {
            Log.e("BTManager", "Characteristics not found")
            disconnect()
            return
        }

        // 启用通知
        gatt.setCharacteristicNotification(notifyCharacteristic!!, true)
        val descriptor = notifyCharacteristic!!.getDescriptor(UUID.fromString(CLIENT_CHARACTERISTIC_CONFIG))
        descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        gatt.writeDescriptor(descriptor!!)

        isConnected = true
        isConnecting = false
        notifyConnectionState(true)
        Log.d("BTManager", "Connection established")
    }

    private fun handleIncomingData(data: ByteArray) {
        val json = String(data, Charsets.UTF_8)
        Log.d("BTManager", "Received: $json")

        val message = SyncMessage.fromJson(json)
        message?.let {
            messageChannel.trySend(it)
            messageListeners.forEach { it(it) }
        }
    }

    private fun isWatchDevice(device: BluetoothDevice?): Boolean {
        val name = device?.name ?: return false
        return WATCH_NAME_PREFIXES.any { name.startsWith(it, true) }
    }

    private fun checkPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED &&
                    context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun notifyConnectionState(connected: Boolean) {
        isConnected = connected
        connectionStateListeners.forEach { it(connected) }
    }

    // 监听器管理
    fun addConnectionListener(listener: (Boolean) -> Unit) {
        connectionStateListeners.add(listener)
    }

    fun removeConnectionListener(listener: (Boolean) -> Unit) {
        connectionStateListeners.remove(listener)
    }

    fun addMessageListener(listener: (SyncMessage) -> Unit) {
        messageListeners.add(listener)
    }

    fun removeMessageListener(listener: (SyncMessage) -> Unit) {
        messageListeners.remove(listener)
    }

    fun addDeviceListener(listener: (WatchDevice) -> Unit) {
        deviceListeners.add(listener)
    }

    fun removeDeviceListener(listener: (WatchDevice) -> Unit) {
        deviceListeners.remove(listener)
    }

    // 状态查询
    fun isConnected(): Boolean = isConnected
    fun isConnecting(): Boolean = isConnecting
    fun getConnectedDevice(): BluetoothDevice? = currentDevice

    /**
     * 关闭管理器
     */
    fun shutdown() {
        scope.cancel()
        disconnect()
        stopScan()
        messageChannel.close()
    }
}