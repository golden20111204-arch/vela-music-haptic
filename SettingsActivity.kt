package com.xiaomi.vela.hapticmusic.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Column
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.icons.Icons
import androidx.compose.material3.icons.filled.ArrowBack
import androidx.compose.material3.icons.filled.Vibration
import androidx.compose.material3.icons.filled.VolumeUp
import androidx.compose.material3.icons.filled.MusicNote
import androidx.compose.material3.icons.filled.CloudSync
import androidx.compose.material3.icons.filled.Info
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
import com.xiaomi.vela.hapticmusic.R

@OptIn(ExperimentalMaterial3Api::class)
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(
                        topBar = { SettingsTopAppBar(onBack = { finish() }) }
                    ) { padding ->
                        SettingsContent(modifier = Modifier.padding(padding))
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTopAppBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text("设置", fontWeight = FontWeight.Bold) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    )
}

@Composable
fun SettingsContent(modifier: Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        // 触觉设置
        SettingsSection(title = "触觉反馈", icon = Icons.Default.Vibration) {
            SettingRow(
                title = "启用触觉音乐",
                subtitle = "播放音乐时通过马达震动呈现节奏",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "默认触觉模式",
                subtitle = "节奏跟随 / 重音强调 / 旋律轮廓",
                trailing = { Text("节奏跟随", color = MaterialTheme.colorScheme.primary) }
            )
            Divider()
            SettingRow(
                title = "默认振动强度",
                subtitle = "70%",
                trailing = { Text("70%", color = MaterialTheme.colorScheme.primary) }
            )
            Divider()
            SettingRow(
                title = "系统按键震动",
                subtitle = "操作按钮、切换开关时的反馈",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
        }

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(24.dp))

        // 播放设置
        SettingsSection(title = "播放设置", icon = Icons.Default.MusicNote) {
            SettingRow(
                title = "音频输出",
                subtitle = "自动选择 / 手机扬声器 / 蓝牙耳机",
                trailing = { Text("自动选择", color = MaterialTheme.colorScheme.primary) }
            )
            Divider()
            SettingRow(
                title = "音量同步",
                subtitle = "与手表音量保持同步",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "后台播放",
                subtitle = "退出应用后继续播放音乐",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "自动播放下一首",
                subtitle = "曲目结束后自动播放列表下一首",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
        }

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(24.dp))

        // 同步设置
        SettingsSection(title = "同步设置", icon = Icons.Default.CloudSync) {
            SettingRow(
                title = "同步播放列表",
                subtitle = "从手机获取最新歌单和播放进度",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "同步触觉配置",
                subtitle = "同步振动模式、强度等偏好设置",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "自动同步",
                subtitle = "连接手表时自动同步最新数据",
                trailing = { Switch(checked = false, onCheckedChange = {}) }
            )
            Divider()
            SettingRow(
                title = "仅WiFi同步",
                subtitle = "仅在手机连WiFi时传输大文件",
                trailing = { Switch(checked = true, onCheckedChange = {}) }
            )
        }

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(24.dp))

        // 关于
        SettingsSection(title = "关于", icon = Icons.Default.Info) {
            SettingRow(
                title = "版本号",
                subtitle = "1.0.0",
                trailing = {}
            )
            Divider()
            SettingRow(
                title = "开源协议",
                subtitle = "MIT License",
                trailing = { Icon(Icons.Default.ArrowForwardIos, contentDescription = "") }
            )
            Divider()
            SettingRow(
                title = "开发文档",
                subtitle = "Xiaomi Vela 快应用开发指南",
                trailing = { Icon(Icons.Default.ArrowForwardIos, contentDescription = "") }
            )
            Divider()
            SettingRow(
                title = "意见反馈",
                subtitle = "feedback@example.com",
                trailing = { Icon(Icons.Default.ArrowForwardIos, contentDescription = "") }
            )
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = "", tint = MaterialTheme.colorScheme.primary)
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}